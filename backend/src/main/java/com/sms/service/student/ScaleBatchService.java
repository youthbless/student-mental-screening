package com.sms.service.student;

import com.sms.service.shared.ConsentService;
import com.sms.service.shared.ScreeningTaskService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sms.common.enums.ScaleType;
import com.sms.entity.Assessment;
import com.sms.entity.ScaleRecord;
import com.sms.mapper.AssessmentMapper;
import com.sms.mapper.ScaleRecordMapper;
import com.sms.utils.BatchIds;
import com.sms.vo.ScreeningBatchVO;
import org.springframework.stereotype.Service;

import java.util.List;

/** 学生查看本人某一轮次的作答进度；只读，不参与量表提交。 */
@Service
public class ScaleBatchService {

    private final ScaleRecordMapper scaleRecordMapper;
    private final AssessmentMapper assessmentMapper;
    private final ConsentService consentService;
    private final ScreeningTaskService taskService;

    public ScaleBatchService(ScaleRecordMapper scaleRecordMapper, AssessmentMapper assessmentMapper,
                             ConsentService consentService, ScreeningTaskService taskService) {
        this.scaleRecordMapper = scaleRecordMapper;
        this.assessmentMapper = assessmentMapper;
        this.consentService = consentService;
        this.taskService = taskService;
    }

    /** 返回本人已提交的量表、是否完成、最新报告，以及提交过 PHQ-9 时该报告的安全关注标记。 */
    public ScreeningBatchVO batch(Long userId, String batchId) {
        consentService.requireAgreed(userId);
        String normalized = BatchIds.normalize(batchId);
        taskService.requireAssigned(userId, normalized);
        List<ScaleRecord> records = batchRecords(userId, normalized);
        ScreeningBatchVO vo = new ScreeningBatchVO();
        vo.setBatchId(normalized);
        vo.setRecords(records.stream().map(AssessmentViewFactory::scaleResult).toList());
        vo.setComplete(records.stream().map(ScaleRecord::getScaleType).distinct().count() == 2);
        if (!records.isEmpty()) {
            Assessment latest = assessmentMapper.selectOne(new LambdaQueryWrapper<Assessment>()
                    .select(Assessment::getId, Assessment::getSafetyConcern)
                    .eq(Assessment::getUserId, userId)
                    .in(Assessment::getScaleRecordId, records.stream().map(ScaleRecord::getId).toList())
                    .orderByDesc(Assessment::getId)
                    .last("LIMIT 1"));
            if (latest != null) {
                vo.setAssessmentId(latest.getId());
                if (records.stream().anyMatch(record -> ScaleType.PHQ9.name().equals(record.getScaleType()))) {
                    vo.setSafetyConcern(latest.getSafetyConcern());
                }
            }
        }
        return vo;
    }

    private List<ScaleRecord> batchRecords(Long userId, String batchId) {
        return scaleRecordMapper.selectList(new LambdaQueryWrapper<ScaleRecord>()
                .eq(ScaleRecord::getUserId, userId)
                .eq(ScaleRecord::getBatchId, batchId)
                .orderByAsc(ScaleRecord::getId));
    }
}
