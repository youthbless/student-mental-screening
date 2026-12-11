<template>
  <el-card>
    <div class="toolbar"><h2>筛查任务</h2><el-button type="primary" @click="openPublish">发布任务</el-button></div>
    <el-alert title="每次面向一个负责班级立即发布，固定包含 PHQ-9 和 GAD-7。发布时保存名单，每名学生只对应一轮作答。截止后不能继续提交。" type="info" :closable="false" />
    <el-alert v-if="loadError" title="任务加载失败，请重试。" type="error" :closable="false" />
    <el-button class="refresh" :loading="loading" @click="loadTasks(page)">刷新状态</el-button>
    <el-table :data="tasks" v-loading="loading" empty-text="暂无筛查任务">
      <el-table-column prop="title" label="任务名称" min-width="160" />
      <el-table-column prop="className" label="班级" min-width="110" />
      <el-table-column prop="deadline" label="截止时间（北京时间）" width="190" />
      <el-table-column label="状态" width="90"><template #default="{ row }"><el-tag :type="row.closed ? 'info' : 'success'">{{ row.closed ? '已截止' : '进行中' }}</el-tag></template></el-table-column>
      <el-table-column prop="totalCount" label="发布人数" width="90" />
      <el-table-column prop="completedCount" label="已完成" width="80" />
      <el-table-column prop="inProgressCount" label="完成一份" width="90" />
      <el-table-column prop="notStartedCount" label="未开始" width="80" />
      <el-table-column label="操作" width="230" fixed="right"><template #default="{ row }"><el-button link type="primary" @click="openResults(row)">查看本次结果</el-button><el-button link type="primary" @click="openStatistics(row)">查看分类统计</el-button></template></el-table-column>
    </el-table>
    <el-pagination v-if="!loading" v-model:current-page="page" :page-size="10" :total="total" layout="total, prev, pager, next" @current-change="loadTasks" />
    <el-dialog v-model="resultsVisible" :title="`本次筛查结果 · ${selectedTask?.title || ''}`" width="94%" @close="closeResults">
      <el-alert title="仅显示本任务名单中、当前仍由您负责的学生。两份量表分别计分；安全关注独立显示，单份结果不能代表全轮分类。" type="info" :closable="false" />
      <p class="hint">发布名单 {{ selectedTask?.totalCount }} 人；当前搜索范围可见 {{ resultsTotal }} 人。移班或改派可能使人数不同。授权按每次查询核对，请刷新获取最新状态。</p>
      <div class="result-search"><el-input v-model="resultKeyword" maxlength="80" clearable placeholder="搜索姓名或学号" @keyup.enter="loadResults(1)" /><el-button :loading="resultsLoading" @click="loadResults(1)">查询／刷新</el-button></div>
      <el-alert v-if="resultsError" title="本次结果加载失败或负责范围已变更，旧数据已清除。请重新查询。" type="error" :closable="false" />
      <el-table :data="results" v-loading="resultsLoading" empty-text="当前范围没有可显示的结果" max-height="460" row-key="studentId">
        <el-table-column type="expand"><template #default="{ row }"><div class="result-detail">
          <p>PHQ-9 提交时间：{{ row.phq9SubmittedAt || '—' }}；GAD-7 提交时间：{{ row.gad7SubmittedAt || '—' }}</p>
          <p>全轮完成时间：{{ row.completedAt || '—' }}；规则版本：{{ row.ruleVersion || '未记录' }}</p>
          <template v-if="row.summaryShared"><p>持续时间：{{ contextText('duration', row.duration) }}；生活影响：{{ contextText('impact', row.impact) }}</p></template>
          <p v-else>持续时间／生活影响：未授权共享</p>
        </div></template></el-table-column>
        <el-table-column label="学生" min-width="140"><template #default="{ row }">{{ row.realName }}<div class="hint">{{ row.studentNo }}{{ row.enabled ? '' : '（已停用）' }}</div></template></el-table-column>
        <el-table-column prop="className" label="当前班级" min-width="110" />
        <el-table-column label="完成状态" width="90"><template #default="{ row }">{{ STATUS_TEXT[row.completionStatus] || '未记录' }}</template></el-table-column>
        <el-table-column label="PHQ-9" width="110"><template #default="{ row }">{{ scoreText(row.phq9Score, row.phq9Severity) }}</template></el-table-column>
        <el-table-column label="GAD-7" width="110"><template #default="{ row }">{{ scoreText(row.gad7Score, row.gad7Severity) }}</template></el-table-column>
        <el-table-column label="关注方向" min-width="150"><template #default="{ row }">{{ focusText(row) }}</template></el-table-column>
        <el-table-column label="安全关注" min-width="145"><template #default="{ row }"><el-tag v-if="row.safetyConcern === true" type="danger">需进一步安全评估</el-tag><span v-else>{{ flagText(row, row.safetyConcern) }}</span></template></el-table-column>
        <el-table-column label="人工复核" min-width="100"><template #default="{ row }">{{ row.reviewRequired === true ? '需要复核' : flagText(row, row.reviewRequired) }}</template></el-table-column>
      </el-table>
      <p class="hint">展开行查看提交时间与授权摘要。“未触发”仅指已提交信息未触发本版规则，不表示已确认安全。旧版未单列的标记保持未知。</p>
      <el-pagination v-if="!resultsLoading" v-model:current-page="resultsPage" :page-size="10" :total="resultsTotal" layout="total, prev, pager, next" @current-change="loadResults" />
    </el-dialog>
    <el-dialog v-model="publishVisible" title="发布一次性筛查任务" width="520px" :close-on-click-modal="false" :before-close="closePublish">
      <el-form label-width="90px" :disabled="publishing">
        <el-form-item label="任务名称"><el-input v-model="form.title" maxlength="80" show-word-limit /></el-form-item>
        <el-form-item label="负责班级">
          <el-select v-model="form.classId" remote filterable :remote-method="searchClasses" :loading="classLoading" placeholder="输入班级名搜索" style="width:100%">
            <el-option v-for="c in classes" :key="c.id" :value="c.id" :label="`${c.className}（${c.studentCount} 人）`" />
          </el-select>
        </el-form-item>
        <el-form-item label="截止时间"><el-date-picker v-model="form.deadline" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" placeholder="按所在时区选择，以北京时间保存" style="width:100%" /></el-form-item>
      </el-form>
      <p class="hint">发布即开始，名单和截止时间固定。新入班学生不会补入旧任务；移班学生保留已分配任务。空班级不能发布。</p>
      <template #footer><el-button :disabled="publishing" @click="publishVisible=false">取消</el-button><el-button type="primary" :loading="publishing" @click="onPublish">立即发布</el-button></template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, reactive, onMounted, onBeforeUnmount } from 'vue'
import { ElMessage } from 'element-plus'
import { useRouter } from 'vue-router'
import { getTeacherTasks, getTeacherTaskResults, publishScreeningTask, getTeacherClasses } from '@/api'
import { contextText, severityText, FOCUS_TEXT } from '@/utils/screening'
const tasks=ref([]), page=ref(1), total=ref(0), loading=ref(false), loadError=ref(false)
const router=useRouter()
function openStatistics(task) {router.push({path:'/teacher/statistics',query:{taskId:String(task.id)}})}
const publishVisible=ref(false), publishing=ref(false), classes=ref([]), classLoading=ref(false)
const form=reactive({ title:'', classId:null, deadline:'' })
const resultsVisible=ref(false), selectedTask=ref(null), results=ref([]), resultsTotal=ref(0), resultsPage=ref(1)
const resultKeyword=ref(''), resultsLoading=ref(false), resultsError=ref(false)
const STATUS_TEXT={NOT_STARTED:'未开始',IN_PROGRESS:'进行中',COMPLETED:'已完成'}
let listSeq=0, classSeq=0, resultsSeq=0
function closeResults() {
  resultsSeq++; resultsVisible.value=false; selectedTask.value=null; results.value=[]; resultsTotal.value=0
  resultsLoading.value=false; resultsError.value=false
}
async function openResults(task) {
  closeResults(); selectedTask.value=task; resultKeyword.value=''; resultsPage.value=1; resultsVisible.value=true
  await loadResults(1)
}
async function loadResults(target=1) {
  if (!resultsVisible.value || !selectedTask.value) return
  const seq=++resultsSeq, id=selectedTask.value.id
  results.value=[]; resultsTotal.value=0; resultsError.value=false; resultsLoading.value=true
  try {
    const data=await getTeacherTaskResults(id,{page:target,size:10,keyword:resultKeyword.value})
    if (seq!==resultsSeq) return
    results.value=data.records; resultsTotal.value=data.total; resultsPage.value=data.current
  } catch { if (seq===resultsSeq) resultsError.value=true }
  finally { if (seq===resultsSeq) resultsLoading.value=false }
}
function scoreText(score,severity) { return score==null ? '—' : `${score} 分 · ${severityText(severity)}` }
function focusText(row) {
  if (row.completionStatus==='NOT_STARTED') return '—'
  if (row.completionStatus==='IN_PROGRESS') return '本轮未完成'
  return FOCUS_TEXT[row.focusDirection] || '未记录全轮分类'
}
function flagText(row,flag) {
  if (row.completionStatus==='NOT_STARTED') return '—'
  return flag===false ? '已提交信息未触发' : '未记录'
}
async function loadTasks(target=1) {
  closeResults()
  const seq=++listSeq; loading.value=true; loadError.value=false; tasks.value=[]; total.value=0
  try {
    const result=await getTeacherTasks({page:target,size:10})
    if (seq!==listSeq) return
    tasks.value=result.records; total.value=result.total; page.value=result.current
  } catch { if (seq===listSeq) loadError.value=true }
  finally { if (seq===listSeq) loading.value=false }
}
async function searchClasses(keyword) {
  const seq=++classSeq; classes.value=[]
  if (keyword.length>80) { classLoading.value=false; return }
  classLoading.value=true
  try { const result=await getTeacherClasses({page:1,size:50,keyword}); if (seq===classSeq) classes.value=result.records }
  catch { /* 请求拦截器已提示，禁止沿用旧班级选项。 */ }
  finally { if (seq===classSeq) classLoading.value=false }
}
function openPublish() {
  if (publishing.value) return
  Object.assign(form,{title:'',classId:null,deadline:''}); publishVisible.value=true; searchClasses('')
}
function closePublish(done) { if (!publishing.value) done() }
// 选择器按浏览器所在时区取值，服务器按北京时间保存；提交前换算，避免非东八区教师发布的截止时间偏移。
function toBeijingTime(value) {
  const [y,mo,d]=value.split(' ')[0].split('-').map(Number)
  const [h,mi,s]=value.split(' ')[1].split(':').map(Number)
  const parts=new Intl.DateTimeFormat('en-CA',{timeZone:'Asia/Shanghai',year:'numeric',month:'2-digit',day:'2-digit',hour:'2-digit',minute:'2-digit',second:'2-digit',hourCycle:'h23'}).formatToParts(new Date(y,mo-1,d,h,mi,s))
  const get=(type)=>parts.find((part)=>part.type===type).value
  return `${get('year')}-${get('month')}-${get('day')} ${get('hour')}:${get('minute')}:${get('second')}`
}
async function onPublish() {
  if (publishing.value) return
  if (!form.title.trim() || !form.classId || !form.deadline) { ElMessage.warning('请填写任务名称、班级和截止时间'); return }
  publishing.value=true
  try {
    await publishScreeningTask({...form,title:form.title.trim(),deadline:toBeijingTime(form.deadline)})
    publishVisible.value=false; ElMessage.success('任务已发布'); await loadTasks(1)
  } catch { /* 保留表单供核对；失败原因由请求拦截器提示。 */ }
  finally { publishing.value=false }
}
onMounted(()=>loadTasks(1))
onBeforeUnmount(()=>{ listSeq++; classSeq++; closeResults() })
</script>

<style scoped>
.toolbar { display:flex; align-items:center; justify-content:space-between; gap:16px; }
h2 { margin:0 0 16px; font-size:20px; }
.refresh { margin:16px 0; }
.el-pagination { margin-top:20px; }
.hint { color:#606266; font-size:13px; line-height:1.8; }
.result-search { display:flex; gap:12px; margin:16px 0; max-width:480px; }
.result-detail { padding:0 24px; color:#606266; font-size:13px; }
</style>
