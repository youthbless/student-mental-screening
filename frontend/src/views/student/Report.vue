<template>
  <div class="report-page" v-loading="loading">
    <el-alert v-if="detailError" title="报告加载失败，请重新选择或刷新页面。" type="error" :closable="false" />
    <el-empty v-if="!loading && !detailError && !latest" description="暂无报告，请从教师发布的任务完成量表" />
    <el-card v-if="latest" class="latest">
      <div class="head">
        <h3>{{ viewingLatest ? '最新筛查报告' : '筛查报告' }}</h3>
        <el-button v-if="!viewingLatest" link type="primary" @click="loadLatest">查看最新报告</el-button>
      </div>
      <template v-if="latest.ruleVersion">
        <h2 class="focus">{{ FOCUS_TEXT[latest.focusDirection] || '本轮结果待核对' }}</h2>
        <p>筛查反映本轮两项症状关注方向，不是疾病诊断；低于提示界值不能排除其他困扰。</p>
        <el-alert v-if="latest.safetyConcern" type="error" show-icon :closable="false" class="section"
          title="存在安全关注线索，需及时由专业人员进一步安全评估；不等待另一份量表，也不等同于当前即刻危险。" />
        <p v-else-if="latest.safetyConcern == null">安全关注尚未评估。</p>
        <el-alert v-if="latest.reviewRequired" :type="latest.safetyConcern?'error':'warning'" :closable="false" class="section"
          title="本轮建议人工复核。系统显示待复核不代表已经联系到教师或完成处置，请通过学校渠道主动求助。" />
        <p v-if="latest.reviewReasons?.length">复核依据：{{ latest.reviewReasons.map(code=>REVIEW_TEXT[code] || '需进一步核实').join('；') }}</p>
        <el-alert v-if="!latest.batchComplete" type="info" :closable="false" class="section" title="本轮未完成，不输出全轮类别；已提交的单份分数和安全提示仍然有效。" />
      </template>
      <el-alert v-else type="info" :closable="false" title="旧版报告：沿用生成时保存的等级与文字，不按新版规则重算，也不能据此确认健康或已解除风险。" />
      <p v-if="!latest.ruleVersion">旧版等级：{{ levelText(latest.riskLevel) }}；生成时间：{{ latest.createdAt }}</p>
      <div class="section">
        <h4>本报告使用的量表</h4>
        <el-table :data="latest.sources || []" size="small">
          <el-table-column label="量表" width="100"><template #default="{row}">{{ scaleName(row.scaleType) }}</template></el-table-column>
          <el-table-column label="得分" width="90"><template #default="{row}">{{ row.totalScore }} / {{ row.scaleType==='PHQ9'?27:21 }}</template></el-table-column>
          <el-table-column label="症状程度" min-width="100"><template #default="{row}">{{ severityText(row.severity) }}</template></el-table-column>
          <el-table-column prop="createdAt" label="提交时间" min-width="170" />
        </el-table>
      </div>
      <p v-if="!latest.batchComplete" class="hint">若教师任务尚未截止，可返回任务继续另一份；历史无任务轮次不能补交。</p>
      <section v-if="latest.intakeSnapshot" class="section">
        <h4>本报告使用的补充信息</h4>
        <p>持续时间：{{ contextText('duration',latest.intakeSnapshot.duration) }}</p>
        <p>生活影响：{{ contextText('impact',latest.intakeSnapshot.impact) }}</p>
        <p>求助意愿：{{ contextText('helpSeeking',latest.intakeSnapshot.helpSeeking) }}</p>
        <p class="hint">未提供的信息保持未知，不计为没有影响或不需要帮助。自述不参与评分，也不发送给 AI。</p>
      </section>
      <div v-if="latest.riskReason" class="section"><h4>规则解释</h4><p class="text">{{ latest.riskReason }}</p></div>
      <div class="actions"><el-button type="primary" @click="router.push('/student/tasks')">返回筛查任务</el-button><el-button :type="latest.safetyConcern?'danger':'primary'" plain @click="router.push('/student/crisis')">查看求助资源</el-button></div>
      <el-collapse class="section">
        <el-collapse-item :title="latest.ruleVersion?'AI 补充说明（只解释最后提交的单份量表）':'旧版摘要与建议'" name="ai">
          <p class="hint" v-if="latest.ruleVersion">当前补充说明对应 {{ scaleName(latest.scaleType) }}，不能替代上方完整本轮规则结果与安全提示。安全项命中时使用固定求助文字。</p>
          <p class="text">{{ latest.aiSummary }}</p><p class="text">{{ latest.aiSuggestion }}</p>
        </el-collapse-item>
        <el-collapse-item title="规则版本、适用范围与来源" name="rules">
          <p>报告规则版本：{{ latest.ruleVersion || '旧版未记录' }}</p>
          <p v-for="source in latest.sources || []" :key="source.id">{{ scaleName(source.scaleType) }} 题目版本：{{ source.questionnaireVersion || '旧版未记录' }}</p>
          <p>成人课程演示规则，中文题目尚待专业审核；软件测试不构成医学有效性证明。</p>
          <p>新版两项分别按 10 分提示界值判定关注方向；PHQ-9 第 9 题非零单列安全关注，明显生活影响或主动求助也可触发复核。旧版报告不套用这套规则。</p>
          <a href="https://pmc.ncbi.nlm.nih.gov/articles/PMC1495268/" target="_blank" rel="noopener noreferrer">PHQ-9 原研究</a> ·
          <a href="https://jamanetwork.com/journals/jamainternalmedicine/fullarticle/410326" target="_blank" rel="noopener noreferrer">GAD-7 原研究</a> ·
          <a href="https://pmc.ncbi.nlm.nih.gov/articles/PMC9489622/" target="_blank" rel="noopener noreferrer">成人安全评估路径</a>
        </el-collapse-item>
      </el-collapse>
    </el-card>
    <el-card v-if="total>0" class="history">
      <h4>报告历史</h4>
      <el-table :data="list" stripe v-loading="loadingHistory">
        <el-table-column label="关注方向／记录版本" min-width="180"><template #default="{row}">{{ row.ruleVersion?(FOCUS_TEXT[row.focusDirection] || '待核对'):'旧版记录' }}</template></el-table-column>
        <el-table-column label="安全关注" width="100"><template #default="{row}">{{ safetyText(row) }}</template></el-table-column>
        <el-table-column prop="createdAt" label="生成时间" min-width="170" />
        <el-table-column label="操作" width="100"><template #default="{row}"><el-button link type="primary" @click="showReport(row.id)">查看详情</el-button></template></el-table-column>
      </el-table>
      <el-pagination class="pagination" :current-page="page" :page-size="10" :total="total" layout="total, prev, pager, next" @current-change="loadHistory" />
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { FOCUS_TEXT, REVIEW_TEXT, contextText, severityText } from '@/utils/screening'
import { getAssessments, getLatestAssessment, getAssessment, getScreeningBatch } from '@/api'

const router = useRouter()
const route = useRoute()
const list = ref([])
const latest = ref(null)
const loading = ref(true)
const loadingHistory = ref(false)
const page = ref(1)
const total = ref(0)
const viewingLatest = ref(true)
let historyRequest = 0, detailRequest = 0
const detailError = ref(false)

const LEVEL_TEXT = { GREEN: '低风险', YELLOW: '中风险', RED: '高风险' }
function levelText(l) {
  return LEVEL_TEXT[l] || l
}
function scaleName(t) {
  return t === 'GAD7' ? 'GAD-7' : 'PHQ-9'
}

function safetyText(report) {
  if (!report.ruleVersion) return '旧版未单列'
  if (report.safetyConcern == null) return '尚未评估'
  return report.safetyConcern ? '需及时评估' : '本轮未触发'
}

async function loadHistory(nextPage = 1) {
  const requestId = ++historyRequest
  loadingHistory.value = true
  try {
    const result = await getAssessments(nextPage, 10)
    if (requestId !== historyRequest) return
    list.value = result.records
    total.value = result.total
    page.value = result.current
  } catch {
    // 拦截器已提示。
  } finally {
    if (requestId === historyRequest) loadingHistory.value = false
  }
}

async function loadDetail(fetchReport, isLatest) {
  const requestId=++detailRequest
  loading.value=true; detailError.value=false; latest.value=null
  try {
    const report=await fetchReport()
    if (requestId!==detailRequest) return
    latest.value=report; viewingLatest.value=isLatest
  } catch { if (requestId===detailRequest) detailError.value=true }
  finally { if (requestId===detailRequest) loading.value=false }
}
function loadLatest() {
  return router.replace({ path: '/student/report' })
}
function showReport(id) {
  return router.push({ path: '/student/report', query: { assessmentId: String(id) } })
}

async function loadRouteReport(batchId, assessmentId) {
  if (assessmentId != null) {
    return loadDetail(() => {
      if (!/^[1-9]\d*$/.test(assessmentId)) throw new Error('报告编号无效')
      return getAssessment(assessmentId)
    }, false)
  }
  if (!batchId) return loadDetail(getLatestAssessment, true)
  return loadDetail(async () => {
    const batch = await getScreeningBatch(batchId)
    return batch.assessmentId ? getAssessment(batch.assessmentId) : null
  }, false)
}

watch(() => route.query, (query) => loadRouteReport(query?.batchId, query?.assessmentId), { immediate: true })
onMounted(loadHistory)
onBeforeUnmount(()=>{ detailRequest++; historyRequest++ })
</script>

<style scoped>
.report-page {
  max-width: 860px;
  margin: 0 auto;
}
.latest {
  margin-bottom: 16px;
}
.head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}
.desc {
  margin-bottom: 16px;
}
.section {
  margin-top: 16px;
}
.section-title {
  font-weight: 600;
  color: #303133;
  margin-bottom: 8px;
}
.text {
  line-height: 1.8;
  color: #555;
}
.history h4 {
  margin-bottom: 12px;
}
.focus { font-size:23px; color:#303133; }
.hint { color:#606266; font-size:13px; line-height:1.7; }
.actions { margin-top:20px; display:flex; gap:8px; flex-wrap:wrap; }
.pagination { margin-top: 16px; }
</style>
