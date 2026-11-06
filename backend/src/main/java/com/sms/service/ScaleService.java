package com.sms.service;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.sms.common.BizException;
import com.sms.common.ResultCode;
import com.sms.common.enums.Role;
import com.sms.common.ScaleCatalog;
import com.sms.entity.ScreeningIntake;
import com.sms.common.enums.ScaleType;
import com.sms.dto.Question;
import com.sms.dto.ScaleSubmitRequest;
import com.sms.entity.Assessment;
import com.sms.entity.RiskRecord;
import com.sms.entity.ScaleRecord;
import com.sms.entity.User;
import com.sms.mapper.AssessmentMapper;
import com.sms.mapper.RiskRecordMapper;
import com.sms.mapper.ScaleRecordMapper;
import com.sms.mapper.UserMapper;
import com.sms.utils.EncryptionKeys;
import com.sms.utils.EncryptionUtil;
import com.sms.service.llm.AnalysisResult;
import com.sms.service.llm.FallbackTemplates;
import com.sms.service.llm.LlmService;
import com.sms.vo.AssessmentVO;
import com.sms.vo.ScreeningBatchVO;
import com.sms.vo.ScreeningDecision;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
public class ScaleService {

    private final ScaleRecordMapper scaleRecordMapper;
    private final AssessmentMapper assessmentMapper;
    private final RiskRecordMapper riskRecordMapper;
    private final ConsentService consentService;
    private final RiskEngine riskEngine;
    private final LlmService llmService;
    private final UserMapper userMapper;
    private final ScreeningTaskService taskService;
    private final ScreeningIntakeService intakeService;
    /** 量表提交的落库事务（READ_COMMITTED，与拆分前的 @Transactional 口径一致）。 */
    private final TransactionTemplate submitTx;
    private final EncryptionKeys encryptionKeys;

    public ScaleService(ScaleRecordMapper scaleRecordMapper,
                        AssessmentMapper assessmentMapper,
                        RiskRecordMapper riskRecordMapper,
                        ConsentService consentService,
                        RiskEngine riskEngine,
                        LlmService llmService,
                        UserMapper userMapper, ScreeningTaskService taskService, ScreeningIntakeService intakeService,
                        TransactionTemplate transactionTemplate,
                        EncryptionKeys encryptionKeys) {
        this.scaleRecordMapper = scaleRecordMapper;
        this.assessmentMapper = assessmentMapper;
        this.riskRecordMapper = riskRecordMapper;
        this.consentService = consentService;
        this.riskEngine = riskEngine;
        this.llmService = llmService;
        this.userMapper = userMapper;
        this.taskService = taskService;
        this.intakeService = intakeService;
        this.submitTx = transactionTemplate;
        this.submitTx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        this.encryptionKeys = encryptionKeys;
    }

    public List<Question> questions(String scaleType) {
        return ScaleCatalog.questions(parseType(scaleType));
    }

    /**
     * 提交量表，分两段执行：
     * <ol>
     *   <li>事务 A（行锁内）：校验、规则判定、落库 scale_record / assessment / risk_record；
     *       AI 字段先写兜底模板，保证任何时点库里的报告都有完整可读的摘要建议。</li>
     *   <li>事务 A 提交后（锁已释放）：调用大模型生成摘要建议，单条 UPDATE 补写到报告。</li>
     * </ol>
     * 拆分原因：豆包超时 30s，此前 LLM 调用发生在 FOR UPDATE 行锁内，最坏情况一名学生的
     * 提交会占用该行锁与一个数据库连接 30 秒，阻塞其并发提交与教师复核。
     * 规则判定、风险记录、重复提交防护（行锁 + 唯一键）全部留在事务 A，口径不变；
     * AI 只是报告的附加说明（ADR-001：AI 不判风险），失败或超时的降级语义与
     * LlmService 内部失败相同——显示兜底模板，不回滚已提交的筛查数据。
     */
    public AssessmentVO submit(Long userId, ScaleSubmitRequest req) {
        CommittedSubmission committed = submitTx.execute(status ->
                persistSubmission(userId, req));

        AnalysisResult ai = generateAi(committed);
        applyAiText(userId, committed, ai);
        return AssessmentViewFactory.create(committed.assessment(), committed.record(), committed.otherRecord());
    }

    /**
     * AI 文本生成，在任何事务与行锁之外执行；出现安全关注线索时按规则走固定文案，不调用模型。
     */
    private AnalysisResult generateAi(CommittedSubmission committed) {
        if (committed.decision().safetyConcern()) {
            return FallbackTemplates.crisisAnalysis("PHQ-9 第 9 题非零，提示需进一步安全评估");
        }
        try {
            return llmService.analyze(committed.type().getName(), committed.totalScore(),
                    ScaleCatalog.buildAnswerText(committed.type(), committed.answers()));
        } catch (Exception e) {
            // 筛查数据与预警已提交，AI 阶段的意外异常不能让提交整体失败；降级口径与模型内部失败一致。
            log.warn("量表 AI 文本生成失败，assessmentId={}，使用兜底模板", committed.assessment().getId(), e);
            return FallbackTemplates.analyzeFallback(committed.type().getName(), committed.totalScore());
        }
    }

    /**
     * 把 AI 摘要与建议补写进已提交的报告；单条 UPDATE 按主键定位，自身原子，无需包事务。
     */
    private void applyAiText(Long userId, CommittedSubmission committed, AnalysisResult ai) {
        try {
            assessmentMapper.update(new LambdaUpdateWrapper<Assessment>()
                    .eq(Assessment::getId, committed.assessment().getId())
                    .eq(Assessment::getUserId, userId)
                    .set(Assessment::getAiSummary, encryptionKeys.encryptForUser(ai.getSummary(), userId))
                    .set(Assessment::getAiSuggestion, encryptionKeys.encryptForUser(ai.getSuggestion(), userId)));
        } catch (DataAccessException e) {
            log.warn("报告 AI 文本补写失败，assessmentId={}，返回已保存的兜底内容", committed.assessment().getId());
            return;
        }
        // 同步内存对象，保证返回给前端的 VO 与库中数据一致。
        committed.assessment().setAiSummary(ai.getSummary());
        committed.assessment().setAiSuggestion(ai.getSuggestion());
    }

    /**
     * 事务 A：校验 → 行锁串行化 → 规则判定 → 落库。返回后续 AI 阶段所需的提交上下文。
     */
    private CommittedSubmission persistSubmission(Long userId, ScaleSubmitRequest req) {
        consentService.requireAgreed(userId);
        String batchId = normalizeBatchId(req.getBatchId());
        ScaleType type = parseType(req.getScaleType());
        List<Integer> answers = req.getAnswers();
        validateAnswers(type, answers);

        // 同一用户的提交串行化，防止两份量表并发提交时都生成不完整的批次报告。
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getId, userId).last("FOR UPDATE"));
        if (user == null) throw new BizException(ResultCode.UNAUTHORIZED);
        if (!Role.STUDENT.matches(user.getRole()) || !Boolean.TRUE.equals(user.getEnabled()))
            throw new BizException(ResultCode.FORBIDDEN);
        // 等待前一笔提交期间用户可能已经撤回同意，获得锁后重新确认。
        consentService.requireAgreed(userId);
        taskService.requireOpen(userId, batchId);
        ScreeningIntake intake = intakeService.requireSaved(userId,batchId);
        List<ScaleRecord> batchRecords = batchRecords(userId, batchId);
        if (batchRecords.stream().anyMatch(r -> type.name().equals(r.getScaleType()))) {
            throw new BizException(ResultCode.BAD_REQUEST.getCode(), "本任务已提交该量表，请勿重复提交");
        }
        ScaleRecord otherRecord = batchRecords.stream().findFirst().orElse(null);

        int totalScore = answers.stream().mapToInt(Integer::intValue).sum();
        String severity = riskEngine.severity(type, totalScore);

        // 1. 保存作答记录
        ScaleRecord record = new ScaleRecord();
        record.setUserId(userId);
        record.setBatchId(batchId);
        record.setScaleType(type.name());
        record.setQuestionnaireVersion(ScaleCatalog.VERSION);
        String plainAnswers = JSONUtil.toJsonStr(answers);
        record.setAnswers(encryptionKeys.encryptForUser(plainAnswers, userId));
        record.setTotalScore(totalScore);
        record.setSeverity(severity);
        record.setCreatedAt(LocalDateTime.now());
        try {
            scaleRecordMapper.insert(record);
        } catch (DuplicateKeyException e) {
            throw new BizException(ResultCode.BAD_REQUEST.getCode(), "本轮已提交该量表，请勿重复提交");
        }
        record.setAnswers(plainAnswers);

        // 只使用当前轮次的完整作答；新报告使用已标明的新版本，旧报告本身不重算。
        List<ScaleRecord> sources = new ArrayList<>(); sources.add(record);
        if (otherRecord != null) {
            validateAnswers(parseType(otherRecord.getScaleType()),parseAnswers(otherRecord.getAnswers()));
            sources.add(otherRecord);
        }
        var decision = riskEngine.evaluate(sources,intake);
        // AI 仅作为当前单份量表的附加说明，完整本轮解释来自固定规则；安全提示不能由 AI 覆盖。
        // 落库阶段先写兜底模板（与模型失败时的降级口径一致），提交后再补写真实生成结果。
        AnalysisResult initialAi = decision.safetyConcern()
                ? FallbackTemplates.crisisAnalysis("PHQ-9 第 9 题非零，提示需进一步安全评估")
                : FallbackTemplates.analyzeFallback(type.getName(), totalScore);

        // 4. 保存评估报告
        Assessment assessment = new Assessment();
        assessment.setUserId(userId);
        assessment.setScaleRecordId(record.getId());
        assessment.setOtherScaleRecordId(otherRecord == null ? null : otherRecord.getId());
        assessment.setRiskReason(decision.explanation());
        assessment.setRuleVersion(RiskEngine.VERSION);
        assessment.setFocusDirection(decision.focusDirection());
        assessment.setSafetyConcern(decision.safetyConcern());
        assessment.setReviewRequired(decision.reviewRequired());
        assessment.setReviewReasons(JSONUtil.toJsonStr(decision.reviewReasons()));
        assessment.setIntakeSnapshot(JSONUtil.toJsonStr(java.util.Map.of("duration",intake.getDuration(),
                "impact",intake.getImpact(),"helpSeeking",intake.getHelpSeeking())));
        String summary = initialAi.getSummary();
        String suggestion = initialAi.getSuggestion();
        assessment.setAiSummary(encryptionKeys.encryptForUser(summary, userId));
        assessment.setAiSuggestion(encryptionKeys.encryptForUser(suggestion, userId));
        // 新报告不写旧颜色等级。历史饼图只计数已有旧行，不能把新报告说成另一套颜色数据。
        assessment.setCreatedAt(LocalDateTime.now());
        assessmentMapper.insert(assessment);
        assessment.setAiSummary(summary);
        assessment.setAiSuggestion(suggestion);

        if (decision.reviewRequired()) {
            RiskRecord pending = getPendingRisk(userId,batchId);
            if (pending == null) {
                pending = new RiskRecord(); pending.setUserId(userId); pending.setBatchId(batchId);
                pending.setTaskId(intake.getTaskId()); pending.setRuleVersion(RiskEngine.VERSION);
                pending.setStatus("PENDING"); pending.setCreatedAt(LocalDateTime.now());
            }
            boolean safety = decision.safetyConcern() || "SAFETY".equals(pending.getLevel());
            pending.setLevel(safety ? "SAFETY" : "REVIEW");
            // 教师当前列表不读取自述、持续时间、影响程度、求助选择或未授权摘要。
            pending.setReason(safety ? "本轮量表出现安全关注线索，需及时由专业人员进一步评估；不等同于当前即刻危险"
                    : "本轮需要人工复核，请联系学生核实；此列表不展示补充信息");
            pending.setAssessmentId(assessment.getId());
            if (pending.getId()==null) {
                pending.setReviewVersion(0L);
                riskRecordMapper.insert(pending);
            } else {
                // 账号锁串行化量表提交和教师复核；依据变化使已打开的复核表单失效。
                pending.setReviewVersion(pending.getReviewVersion()+1);
                riskRecordMapper.updateById(pending);
            }
        }

        return new CommittedSubmission(decision, type, answers, totalScore, assessment, record, otherRecord);
    }

    /**
     * 事务 A 提交后的上下文：AI 阶段需要的输入与要补写的报告。
     */
    private record CommittedSubmission(ScreeningDecision decision, ScaleType type,
                                       List<Integer> answers, int totalScore,
                                       Assessment assessment, ScaleRecord record, ScaleRecord otherRecord) {
    }

    private void validateAnswers(ScaleType type, List<Integer> answers) {
        if (answers == null || answers.size() != type.getQuestionCount()) {
            throw new BizException(ResultCode.BAD_REQUEST.getCode(), "作答题目数量不匹配，应为 " + type.getQuestionCount() + " 题");
        }
        for (Integer a : answers) {
            if (a == null || a < 0 || a > 3) {
                throw new BizException(ResultCode.BAD_REQUEST.getCode(), "作答分值须在 0-3 之间");
            }
        }
    }

    public ScreeningBatchVO batch(Long userId, String batchId) {
        consentService.requireAgreed(userId);
        String normalized = normalizeBatchId(batchId);
        taskService.requireAssigned(userId, normalized);
        List<ScaleRecord> records = batchRecords(userId, normalized);
        ScreeningBatchVO vo = new ScreeningBatchVO();
        vo.setBatchId(normalized);
        vo.setRecords(records.stream().map(AssessmentViewFactory::scaleResult).toList());
        vo.setComplete(records.stream().map(ScaleRecord::getScaleType).distinct().count() == 2);
        return vo;
    }

    private List<ScaleRecord> batchRecords(Long userId, String batchId) {
        List<ScaleRecord> rows = scaleRecordMapper.selectList(new LambdaQueryWrapper<ScaleRecord>()
                .eq(ScaleRecord::getUserId, userId)
                .eq(ScaleRecord::getBatchId, batchId)
                .orderByAsc(ScaleRecord::getId));
        for (ScaleRecord row : rows) {
            row.setAnswers(plainAnswers(row, userId));
        }
        return rows;
    }

    /** 旧明文作答原样使用；密文必须能用该学生的密钥解开，避免把损坏数据当成空作答。 */
    private String plainAnswers(ScaleRecord row, Long userId) {
        Long owner = row.getUserId() != null ? row.getUserId() : userId;
        try {
            return encryptionKeys.decryptForUser(row.getAnswers(), owner);
        } catch (EncryptionUtil.DecryptionException e) {
            log.warn("作答记录解密失败");
            throw new BizException(500, "作答记录无法解密，请联系管理员核对加密密钥");
        }
    }

    private String normalizeBatchId(String batchId) {
        if (batchId == null || !batchId.matches("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")) {
            throw new BizException(ResultCode.BAD_REQUEST.getCode(), "筛查批次格式不正确");
        }
        return UUID.fromString(batchId).toString();
    }

    private RiskRecord getPendingRisk(Long userId, String batchId) {
        return riskRecordMapper.selectOne(new LambdaQueryWrapper<RiskRecord>()
                .eq(RiskRecord::getUserId, userId)
                .eq(RiskRecord::getBatchId, batchId)
                .eq(RiskRecord::getStatus, "PENDING")
                .orderByDesc(RiskRecord::getId)
                .last("LIMIT 1"));
    }

    private List<Integer> parseAnswers(String json) {
        if (json == null || json.isEmpty()) {
            return new ArrayList<>();
        }
        return JSONUtil.parseArray(json).toList(Integer.class);
    }

    private ScaleType parseType(String s) {
        try {
            return ScaleType.valueOf(s.toUpperCase());
        } catch (Exception e) {
            throw new BizException(ResultCode.BAD_REQUEST.getCode(), "未知量表类型：" + s);
        }
    }

}
