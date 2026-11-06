<template>
  <div class="task-statistics">
    <h2>班级分类统计</h2>
    <el-alert title="按所选任务和学生本轮计数，仅统计发布名单中当前仍由您负责的学生。未完成者与依据未记录者单列；以下是症状筛查分布，不能作为确诊人数或患病率。" type="info" :closable="false" />
    <el-card class="picker">
      <div class="toolbar"><h3>选择筛查任务</h3><el-button :loading="tasksLoading" @click="loadTasks(taskPage)">刷新任务</el-button></div>
      <el-alert v-if="tasksError" title="任务加载失败，旧列表和统计已清除，请重试。" type="error" :closable="false" />
      <el-table :data="tasks" v-loading="tasksLoading" max-height="260" empty-text="暂无负责的筛查任务">
        <el-table-column prop="title" label="任务" min-width="180" />
        <el-table-column prop="className" label="发布班级" min-width="120" />
        <el-table-column prop="deadline" label="截止时间（北京时间）" min-width="185" />
        <el-table-column label="操作" width="120"><template #default="{row}"><el-button link type="primary" @click="openStatistics(row.id)">查看统计</el-button></template></el-table-column>
      </el-table>
      <el-pagination v-if="!tasksLoading" v-model:current-page="taskPage" :total="taskTotal" :page-size="10" layout="total, prev, pager, next" @current-change="loadTasks" />
    </el-card>
    <el-alert v-if="statisticsError" class="section" title="统计加载失败或负责范围已变化，旧数据已清除。请重试或选择其他任务。" type="error" :closable="false" />
    <div v-if="selectedId" class="toolbar section"><h3>所选任务统计</h3><el-button :loading="statisticsLoading" @click="openStatistics(selectedId)">刷新统计</el-button></div>
    <div v-loading="statisticsLoading" class="statistics-body">
      <template v-if="statistics">
        <el-card>
          <h3>{{ statistics.taskTitle }} · {{ statistics.className }}</h3>
          <p>截止：{{ timeText(statistics.deadline) }}（北京时间，{{ statistics.closed?'已截止':'进行中' }}）；统计读取时间：{{ timeText(statistics.generatedAt) }}</p>
          <p>发布名单 <strong>{{ statistics.publishedCount }}</strong> 人；当前可统计 <strong>{{ statistics.visibleCount }}</strong> 人。移班或改派会影响当前人数，同教师内移班仍计入原任务；新入班不补进旧任务。</p>
          <div class="number-grid">
            <div><strong>{{ statistics.notStartedCount }}</strong><span>未开始（人）</span></div>
            <div><strong>{{ statistics.inProgressCount }}</strong><span>仅完成一份（人）</span></div>
            <div><strong>{{ statistics.completedCount }}</strong><span>两份已完成（人）</span></div>
            <div><strong>{{ statistics.unknownCompletedCount }}</strong><span>已完成但分类依据未记录（人）</span></div>
          </div>
          <p v-if="statistics.visibleCount===0" class="hint">当前负责范围没有可统计的名单学生，以下为真实零值，不是加载失败。</p>
        </el-card>
        <el-card class="section">
          <h3>本任务待复核</h3>
          <p><strong>{{ statistics.pendingRecordCount }}</strong> 条记录，涉及 <strong>{{ statistics.pendingStudentCount }}</strong> 名学生。</p>
          <p class="hint">仅含本任务固定批次、当前可统计学生的已有 PENDING 预警，是这些记录的计数，不是另一次测量。“信息待核实”仍计入；不混入其他任务或无任务历史记录。条数与人数可能不同。</p>
        </el-card>
        <el-card class="section">
          <h3>独立安全关注（含未完成者）</h3>
          <div class="number-grid safety">
            <div><strong>{{ statistics.safetyCounts.FLAGGED }}</strong><span>有安全关注依据（人）</span></div>
            <div><strong>{{ statistics.safetyCounts.NOT_TRIGGERED }}</strong><span>已提交安全项未触发（人）</span></div>
            <div><strong>{{ statistics.safetyCounts.UNKNOWN }}</strong><span>安全项依据未记录（人）</span></div>
          </div>
          <p class="hint">单份 PHQ-9 的安全关注也计入；仅 GAD-7、旧版、未知版本或缺少有效依据保持未知。已复核不消除安全关注，未触发也不等于已确认安全。</p>
        </el-card>
        <p class="section hint">以下三个分布只统计两份已完成且来源与受支持规则版本匹配的 <strong>{{ statistics.classifiableCount }}</strong> 人。症状程度汇总的是已保存的量表程度，不是另一次测量，也不是新的预警记录。未完成者不进入分布；未知值不按当前参数补算。规则版本：{{ statistics.ruleVersion }}。</p>
        <el-card class="section"><h3>本轮关注方向（人）</h3><el-table :data="distribution(statistics.focusCounts,FOCUS_TEXT)"><el-table-column prop="label" label="关注方向" min-width="210" /><el-table-column label="人数" width="80"><template #default="{row}">{{ row.count }}</template></el-table-column><el-table-column label="分布"><template #default="{row}"><div class="bar"><span :style="{width:barWidth(row.count,statistics.classifiableCount)}"></span></div></template></el-table-column></el-table></el-card>
        <div class="severity-grid section">
          <el-card><h3>PHQ-9 症状程度（人）</h3><el-table :data="severityDistribution(statistics.phq9SeverityCounts)"><el-table-column prop="label" label="程度" /><el-table-column prop="count" label="人数" width="80" /></el-table></el-card>
          <el-card><h3>GAD-7 症状程度（人）</h3><el-table :data="severityDistribution(statistics.gad7SeverityCounts)"><el-table-column prop="label" label="程度" /><el-table-column prop="count" label="人数" width="80" /></el-table></el-card>
        </div>
        <el-card class="section"><h3>已完成但不可归类的依据（人）</h3><el-table :data="distribution(statistics.unclassifiedCounts,UNKNOWN_TEXT)"><el-table-column prop="label" label="原因" /><el-table-column prop="count" label="人数" width="80" /></el-table><p class="hint">旧版、未知版本、缺少匹配的双来源报告或数据异常均不算作“未达到界值”。发布人数和上述分布不能混作同一分母。</p></el-card>
      </template>
      <p v-else-if="!statisticsLoading && !statisticsError" class="hint section">请选择一个任务查看本次分类统计。</p>
    </div>
  </div>
</template>

<script setup>
import { ref,watch,onMounted,onBeforeUnmount } from 'vue'
import { useRoute,useRouter } from 'vue-router'
import { getTeacherTasks,getTeacherTaskStatistics } from '@/api'
import { FOCUS_TEXT,severityText } from '@/utils/screening'

const route=useRoute()
const router=useRouter()
const tasks=ref([]),taskPage=ref(1),taskTotal=ref(0),tasksLoading=ref(false),tasksError=ref(false)
const selectedId=ref(null),statistics=ref(null),statisticsLoading=ref(false),statisticsError=ref(false)
const UNKNOWN_TEXT={LEGACY:'旧版规则未记录',UNSUPPORTED:'尚不支持的规则版本',MISSING:'缺少匹配的双来源报告',INVALID:'分数、程度或分类标记异常'}
let taskSequence=0,statisticsSequence=0
function clearStatistics() { statisticsSequence++;statistics.value=null;selectedId.value=null;statisticsLoading.value=false;statisticsError.value=false }
async function loadTasks(target=1) {
  const sequence=++taskSequence
  clearStatistics();tasks.value=[];taskTotal.value=0;tasksLoading.value=true;tasksError.value=false
  try { const data=await getTeacherTasks({page:target,size:10});if(sequence!==taskSequence)return
    tasks.value=data.records;taskTotal.value=data.total;taskPage.value=data.current
  } catch {if(sequence===taskSequence)tasksError.value=true}
  finally {if(sequence===taskSequence)tasksLoading.value=false}
}
async function openStatistics(id) {
  const sequence=++statisticsSequence
  statistics.value=null;statisticsError.value=false;selectedId.value=id;statisticsLoading.value=true
  if (!Number.isSafeInteger(Number(id)) || Number(id)<1) {statisticsLoading.value=false;statisticsError.value=true;return}
  if(String(route.query?.taskId)!==String(id)) router.replace({path:'/teacher/statistics',query:{taskId:String(id)}})
  try {const data=await getTeacherTaskStatistics(id);if(sequence!==statisticsSequence)return;statistics.value=data}
  catch {if(sequence===statisticsSequence)statisticsError.value=true}
  finally {if(sequence===statisticsSequence)statisticsLoading.value=false}
}
function distribution(counts,labels) {return Object.entries(counts || {}).map(([key,count])=>({key,label:labels[key] || '未记录',count}))}
function severityDistribution(counts) {return Object.entries(counts || {}).map(([key,count])=>({label:severityText(key),count}))}
function barWidth(count,total) {return total>0?`${Math.min(100,count*100/total)}%`:'0%'}
function timeText(value) {return value?value.replace('T',' ').replace(/\.\d+$/,''):'未记录'}
onMounted(()=>{ const list=loadTasks(1);if(route.query?.taskId!=null)openStatistics(route.query.taskId);return list })
watch(()=>route.query?.taskId,id=>{
  if(id==null)clearStatistics()
  else if(String(id)!==String(selectedId.value))openStatistics(id)
})
onBeforeUnmount(()=>{taskSequence++;clearStatistics()})
</script>

<style scoped>
.picker,.section { margin-top:18px; }
.toolbar { display:flex;align-items:center;justify-content:space-between;gap:16px; }
h3 { margin:0 0 12px; }
p { line-height:1.8; }
.hint { color:#606266;font-size:13px;line-height:1.8; }
.number-grid { display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:16px;margin:18px 0; }
.number-grid div { padding:16px;background:#f5f7fa;text-align:center;border-radius:6px; }
.number-grid strong { display:block;font-size:28px;color:#303133; }
.number-grid span { display:block;font-size:13px;margin-top:8px; }
.safety { grid-template-columns:repeat(3,minmax(0,1fr)); }
.severity-grid { display:grid;grid-template-columns:1fr 1fr;gap:18px; }
.bar { height:14px;background:#f2f4f7;border-radius:4px;overflow:hidden; }
.bar span { display:block;height:100%;background:#409eff; }
.el-pagination { margin-top:16px; }
.statistics-body { min-height:70px; }
@media(max-width:900px) { .number-grid,.safety,.severity-grid {grid-template-columns:1fr 1fr;} }
@media(max-width:620px) { .number-grid,.safety,.severity-grid {grid-template-columns:1fr;} }
</style>
