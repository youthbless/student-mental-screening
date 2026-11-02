<template>
  <div>
    <h2>负责学生预警与触发依据</h2>
    <p class="scope-tip">按学生当前负责关系查看和交接预警。症状程度与处理提示分别展示，已复核不代表确诊或风险解除。</p>
    <el-card>
      <div class="head">
        <el-radio-group v-model="status" :disabled="submitting" @change="load(1)">
          <el-radio-button value="">全部</el-radio-button>
          <el-radio-button value="PENDING">待复核</el-radio-button>
          <el-radio-button value="REVIEWED">已复核</el-radio-button>
        </el-radio-group>
        <el-button :icon="Refresh" circle aria-label="刷新预警" :disabled="submitting" @click="load(page)" />
      </div>
      <div class="search">
        <el-input v-model="keyword" maxlength="80" clearable placeholder="搜索姓名或学号" :disabled="submitting" @keyup.enter="load(1)" />
        <el-button :disabled="submitting" @click="load(1)">查询</el-button>
      </div>
      <el-alert v-if="loadError" title="预警加载失败，旧数据已清除，请刷新重试。" type="error" :closable="false" />
      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column label="学生（脱敏）" min-width="135"><template #default="{ row }">{{ row.realName }}<div class="muted">{{ row.studentNo }}</div></template></el-table-column>
        <el-table-column prop="className" label="当前班级" min-width="110" />
        <el-table-column label="任务" min-width="140"><template #default="{ row }">{{ row.taskTitle || '旧版／任务未记录' }}</template></el-table-column>
        <el-table-column label="症状程度（当时）" min-width="170"><template #default="{ row }"><div>PHQ-9：{{ scoreText(row.phq9Score,row.phq9Severity) }}</div><div>GAD-7：{{ scoreText(row.gad7Score,row.gad7Severity) }}</div></template></el-table-column>
        <el-table-column label="处理提示" min-width="135"><template #default="{ row }"><el-tag :type="row.level==='SAFETY'?'danger':'warning'">{{ levelText(row.level) }}</el-tag></template></el-table-column>
        <el-table-column label="状态" width="85"><template #default="{ row }">{{ row.status==='PENDING'?'待复核':'已复核' }}</template></el-table-column>
        <el-table-column prop="createdAt" label="首次触发时间" width="170" />
        <el-table-column label="操作" width="180" fixed="right"><template #default="{ row }">
          <el-button link type="primary" :disabled="submitting" @click="openEvidence(row)">查看依据</el-button>
          <el-button v-if="row.status==='PENDING'" link type="primary" :disabled="submitting" @click="openReview(row)">人工复核</el-button>
        </template></el-table-column>
      </el-table>
      <el-pagination v-if="!loading" v-model:current-page="page" :page-size="10" :total="total" layout="total, prev, pager, next" @current-change="load" />
    </el-card>
    <el-dialog v-model="evidenceVisible" title="本条预警的触发依据" width="min(920px, 94vw)" @close="closeEvidence">
      <div v-loading="evidenceLoading" class="evidence-body">
        <el-alert v-if="evidenceError" title="依据加载失败或负责范围已变更，旧依据已清除。请关闭后重新查询。" type="error" :closable="false" />
        <template v-if="evidence">
          <p><strong>{{ evidence.realName }}</strong> · {{ evidence.studentNo }} · 当前班级：{{ evidence.className }}</p>
          <p>任务：{{ evidence.taskTitle || '旧版／任务未记录' }}；处理提示：{{ levelText(evidence.level) }}</p>
          <p>首次触发：{{ evidence.createdAt }}；本条依据生成：{{ timeText(evidence.evidenceCreatedAt) }}</p>
          <el-alert :title="evidence.reason" :type="evidence.level==='SAFETY'?'warning':'info'" :closable="false" />
          <template v-if="evidence.evidenceStatus==='AVAILABLE'">
            <p class="scope-tip">以下是这条预警保存的依据。后来提交另一份量表，不会补写已复核记录；仍待复核的记录可能随同轮提交更新依据。</p>
            <el-table :data="evidenceSources(evidence)">
              <el-table-column prop="name" label="量表" width="90" />
              <el-table-column prop="score" label="得分／程度" min-width="150" />
              <el-table-column prop="cutoff" label="提示界值命中" min-width="160" />
              <el-table-column prop="submittedAt" label="当时提交时间" min-width="170" />
            </el-table>
            <p><strong>独立安全关注：</strong>{{ safetyText(evidence) }}</p>
            <p class="muted">未达到界值或未触发已提交安全项，不表示已确认安全。一般复核提示可能存在教师不可见的私人依据，请联系学生核实。</p>
            <p class="muted">规则版本：{{ evidence.ruleVersion }}<br>PHQ-9 文本版本：{{ evidence.phq9QuestionnaireVersion || '未记录／无来源' }}<br>GAD-7 文本版本：{{ evidence.gad7QuestionnaireVersion || '未记录／无来源' }}</p>
          </template>
          <p v-else class="scope-tip">{{ evidenceStatusText(evidence.evidenceStatus) }}；保留原处理提示，不能据此认定没有风险。规则版本：{{ evidence.ruleVersion || '旧版未记录' }}</p>
          <p>复核状态：{{ evidence.status==='PENDING'?'待复核':'已复核' }}；完成复核时间：{{ evidence.reviewedAt || '未完成' }}</p>
          <p>处理建议：{{ suggestionText(evidence.reviewSuggestion) }}；最近记录人：{{ evidence.reviewerName || '未记录' }}；记录时间：{{ evidence.reviewUpdatedAt || evidence.reviewedAt || '未记录' }}</p>
          <el-alert v-if="evidence.reviewEvidenceChanged" title="以下说明保存后，量表依据已更新；旧说明不能代表已核实新依据。" type="warning" :closable="false" />
          <p class="remark">已有核实说明：{{ evidence.reviewRemark || '未填写' }}</p>
        </template>
      </div>
    </el-dialog>
    <el-dialog v-model="dialogVisible" title="复核结果与处理建议" width="min(860px, 94vw)" :close-on-click-modal="false" :show-close="!submitting" :close-on-press-escape="!submitting" @close="closeReview">
      <div v-loading="reviewLoading">
        <p class="dialog-tip">信息尚未核实时保存待核实记录；其他建议提交后完成复核并锁定。每条待办保留最近一次说明，已复核不代表确诊、确认健康或风险解除。</p>
        <el-alert v-if="reviewError" :title="reviewError" type="warning" :closable="false" />
        <template v-if="reviewContext">
          <p><strong>{{ reviewContext.realName }} · {{ reviewContext.studentNo }}</strong> · {{ reviewContext.className }}<br>任务：{{ reviewContext.taskTitle || '旧版／任务未记录' }}</p>
          <el-alert :title="reviewContext.reason" :type="reviewContext.level==='SAFETY'?'warning':'info'" :closable="false" />
          <template v-if="reviewContext.evidenceStatus==='AVAILABLE'">
            <p>PHQ-9：{{ scoreText(reviewContext.phq9Score,reviewContext.phq9Severity) }}；GAD-7：{{ scoreText(reviewContext.gad7Score,reviewContext.gad7Severity) }}</p>
            <p>安全关注：{{ safetyText(reviewContext) }}；本条依据生成：{{ timeText(reviewContext.evidenceCreatedAt) }}</p>
          </template>
          <p v-else>{{ evidenceStatusText(reviewContext.evidenceStatus) }}，请人工核实，不按现行界值补算。</p>
          <p class="muted">持续时间／生活影响仅可在获授权且有访问权限的任务结果页核对；未提供或未授权的信息不能推断为没有影响。</p>
          <p v-if="reviewContext.reviewUpdatedAt" class="muted">最近记录：{{ reviewContext.reviewerName }} · {{ reviewContext.reviewUpdatedAt }}</p>
          <p v-if="reviewContext.reviewRemark" class="remark">最近保存的说明：{{ reviewContext.reviewRemark }}</p>
          <el-alert v-if="reviewContext.reviewEvidenceChanged" title="量表依据在上次说明保存后已更新，请重新核对；旧说明仅供参考。" type="warning" :closable="false" />
        </template>
        <el-button v-if="reviewError" :disabled="submitting || reviewLoading" @click="readReviewContext(true)">重新读取依据（保留输入）</el-button>
        <el-form label-position="top" class="review-form">
          <el-form-item label="处理建议（必选一项）">
            <el-radio-group v-model="reviewSuggestion" :disabled="submitting || reviewLoading">
              <el-radio value="NEEDS_VERIFICATION">信息待核实</el-radio>
              <el-radio value="CAMPUS_ASSESSMENT">建议校内专业评估</el-radio>
              <el-radio value="MEDICAL_ASSESSMENT">建议医疗专业评估</el-radio>
              <el-radio value="SUPPORT_PROVIDED">已提供支持与求助信息</el-radio>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="核实说明（必填）">
            <el-input v-model="reviewRemark" :disabled="submitting || reviewLoading" type="textarea" :rows="3" maxlength="500" show-word-limit aria-label="核实说明" placeholder="记录核实情况和处理说明；尚未核实请说明待核实事项。请勿填写不必要的私人信息。" />
          </el-form-item>
          <el-checkbox v-model="reviewAcknowledged" :disabled="submitting || reviewLoading || !reviewContext">我已查看当前可见依据，以下内容为本次人工记录</el-checkbox>
        </el-form>
        <p class="muted">建议转介不表示转介已完成；如有安全关注，应及时由具备相应训练的专业人员评估，不能用“已复核”消除该提示。</p>
      </div>
      <template #footer><el-button :disabled="submitting" @click="closeReview">取消</el-button><el-button type="primary" :loading="submitting" :disabled="!canSubmitReview()" @click="onConfirm">{{ reviewSuggestion==='NEEDS_VERIFICATION'?'保存待核实记录':'提交并完成复核' }}</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { getRiskPage, getRiskEvidence, reviewRisk } from '@/api'
import { severityText } from '@/utils/screening'

const list=ref([]), status=ref(''), page=ref(1), total=ref(0), keyword=ref('')
const loading=ref(false), loadError=ref(false), dialogVisible=ref(false), reviewRemark=ref(''), submitting=ref(false)
const evidenceVisible=ref(false), evidence=ref(null), evidenceLoading=ref(false), evidenceError=ref(false)
const reviewContext=ref(null),reviewLoading=ref(false),reviewError=ref(''),reviewSuggestion=ref(''),reviewAcknowledged=ref(false)
let currentId=null, loadSequence=0, evidenceSequence=0,reviewSequence=0
let alive=true

function closeEvidence() {
  evidenceSequence++; evidenceVisible.value=false; evidence.value=null; evidenceLoading.value=false; evidenceError.value=false
}
async function load(target=1) {
  const sequence=++loadSequence
  closeEvidence()
  if (!submitting.value) closeReview()
  loading.value=true; loadError.value=false; list.value=[]; total.value=0
  try {
    const data=await getRiskPage({page:target,size:10,status:status.value,keyword:keyword.value})
    if (sequence!==loadSequence) return
    list.value=data.records; total.value=data.total; page.value=data.current
  } catch { if (sequence===loadSequence) loadError.value=true }
  finally { if (sequence===loadSequence) loading.value=false }
}
async function openEvidence(row) {
  closeEvidence(); evidenceVisible.value=true; evidenceLoading.value=true
  const sequence=++evidenceSequence
  try { const data=await getRiskEvidence(row.id); if (sequence===evidenceSequence) evidence.value=data }
  catch { if (sequence===evidenceSequence) evidenceError.value=true }
  finally { if (sequence===evidenceSequence) evidenceLoading.value=false }
}
function closeReview() {
  reviewSequence++; dialogVisible.value=false; reviewContext.value=null;reviewLoading.value=false;reviewError.value=''
  reviewSuggestion.value='';reviewRemark.value='';reviewAcknowledged.value=false;currentId=null
}
async function openReview(row) {
  if (submitting.value) return
  closeReview(); closeEvidence(); currentId=row.id;dialogVisible.value=true
  await readReviewContext(false)
}
async function readReviewContext(preserveInput=false) {
  if (!currentId || submitting.value) return
  const sequence=++reviewSequence
  reviewContext.value=null;reviewLoading.value=true;reviewError.value='';reviewAcknowledged.value=false
  try {
    const data=await getRiskEvidence(currentId)
    if (sequence!==reviewSequence) return
    if (data.status!=='PENDING') { reviewError.value='本条预警已复核，不能覆盖。请关闭窗口并刷新列表。';return }
    reviewContext.value=data
    if (!preserveInput) { reviewRemark.value=data.reviewRemark || '';reviewSuggestion.value=data.reviewSuggestion || '' }
  } catch { if(sequence===reviewSequence) reviewError.value='依据读取失败或负责范围已变更，请重新读取。' }
  finally { if(sequence===reviewSequence) reviewLoading.value=false }
}
function canSubmitReview() {
  return !!(reviewContext.value && !reviewLoading.value && !reviewError.value && !submitting.value
    && reviewContext.value.reviewVersion!=null && reviewAcknowledged.value
    && ['NEEDS_VERIFICATION','CAMPUS_ASSESSMENT','MEDICAL_ASSESSMENT','SUPPORT_PROVIDED'].includes(reviewSuggestion.value)
    && reviewRemark.value.trim() && reviewRemark.value.length<=500)
}
async function onConfirm() {
  if (!canSubmitReview() || !currentId) return
  submitting.value=true
  try {
    const waiting=reviewSuggestion.value==='NEEDS_VERIFICATION'
    await reviewRisk(currentId,{reviewRemark:reviewRemark.value,reviewSuggestion:reviewSuggestion.value,expectedVersion:reviewContext.value.reviewVersion})
    if (!alive) return
    ElMessage.success(waiting?'待核实记录已保存，仍待复核':'复核已完成，安全关注提示保留')
    closeReview(); await load(page.value)
    if (page.value>1 && !list.value.length && total.value>0) await load(Math.max(1,Math.ceil(total.value/10)))
  } catch {
    if (!alive) return
    reviewContext.value=null;reviewAcknowledged.value=false
    reviewError.value='保存未完成，可能是依据、处理记录或负责范围已变化。输入已保留，请重新读取依据后再提交。'
  }
  finally { submitting.value=false }
}
function suggestionText(value) { return ({NEEDS_VERIFICATION:'信息待核实',CAMPUS_ASSESSMENT:'建议校内专业评估',MEDICAL_ASSESSMENT:'建议医疗专业评估',SUPPORT_PROVIDED:'已提供支持与求助信息'})[value] || '未记录（旧记录不补造建议）' }
function levelText(level) { return ({SAFETY:'安全关注，及时核实',REVIEW:'需人工复核',RED:'旧版红色预警',YELLOW:'旧版黄色预警'})[level] || '待核实' }
function scoreText(score,severity) { return score==null?'未记录':`${score} 分 · ${severityText(severity)}` }
function timeText(value) { return value?value.replace('T',' '):'未记录' }
function safetyText(row) {
  if (row.evidenceStatus!=='AVAILABLE') return '依据未记录'
  if (row.phq9Score==null) return '尚无 PHQ-9 安全项依据'
  return row.safetyConcern===true?'PHQ-9 第 9 题非零，需进一步安全评估':row.safetyConcern===false?'已提交的 PHQ-9 安全项未触发':'依据未记录'
}
function evidenceStatusText(status) { return ({LEGACY:'旧版参数未完整记录',UNSUPPORTED_VERSION:'该版本尚不支持解释',UNAVAILABLE:'来源或版本依据不完整'})[status] || '依据未记录' }
function evidenceSources(row) {
  return [['PHQ-9','phq9'],['GAD-7','gad7']].map(([name,key])=>({name,
    score:row[key+'Score']==null?'当时未提交':scoreText(row[key+'Score'],row[key+'Severity']),
    cutoff:row[key+'CutoffHit']==null?'—':`${row[key+'CutoffHit']?'达到':'未达到'}本版界值 ${row.reviewCutoff}`,
    submittedAt:timeText(row[key+'SubmittedAt'])}))
}
onMounted(()=>load(1))
onBeforeUnmount(()=>{ alive=false;loadSequence++; closeEvidence();closeReview() })
</script>

<style scoped>
.head { display:flex; align-items:center; justify-content:space-between; gap:12px; margin-bottom:16px; }
.search { display:flex; gap:12px; max-width:440px; margin-bottom:16px; }
.scope-tip,.dialog-tip { margin:12px 0; color:#606266; line-height:1.7; }
.muted { color:#606266; font-size:13px; line-height:1.7; }
.evidence-body { min-height:80px; line-height:1.7; }
.remark { white-space:pre-wrap; overflow-wrap:anywhere; }
.review-form { margin-top:16px; }
.review-form .el-radio-group { display:flex; flex-wrap:wrap; gap:4px 16px; }
.el-pagination { margin-top:20px; }
</style>
