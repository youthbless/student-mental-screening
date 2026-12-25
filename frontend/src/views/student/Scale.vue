<template>
  <div class="scale-page">
    <el-card>
      <div class="batch-head">
        <strong>{{ task?.title || '教师筛查任务' }}</strong>
        <span>本轮已完成 {{ completedTypes.length }} / 2 份量表</span>
        <el-button link type="primary" @click="router.push('/student/tasks')">返回任务列表</el-button>
        <el-button v-if="completedTypes.length" link type="primary" @click="openReport">查看报告</el-button>
      </div>
      <el-alert v-if="safetyConcern" type="error" :closable="false" class="notice"
        title="本轮结果需要优先人工跟进，请查看本轮报告与求助提示。" />
      <el-alert v-if="batchComplete" type="success" :closable="false" class="notice"
        title="本任务的两份量表已完成，请查看报告。再次筛查需等待教师发布新任务。" />
      <p v-if="task">截止时间：{{ task.deadline }}（北京时间，以服务器校验为准）</p>
      <el-alert v-if="loadError" title="任务加载失败或无权访问，请返回任务列表刷新。" type="error" :closable="false" class="notice" />
      <el-alert v-if="task?.closed" title="任务已截止，不能继续提交；已有报告仍可查看。" type="warning" :closable="false" class="notice" />
      <section v-if="task && !loadError" class="intake">
        <h3>初筛补充信息</h3>
        <p>以下信息不改变量表得分。自述可留空，其余选项允许不愿回答；未提供的信息保持未知。</p>
        <el-alert v-if="completedTypes.length && !intakeSaved" title="这是升级前开始的轮次，请先补录本轮信息。旧报告保持原样，后续报告会标明新版规则。" type="info" :closable="false" />
        <el-form label-position="top" :disabled="savingIntake || sharing || submitting || (intakeSaved && intakeLocked) || task.closed">
          <el-form-item label="困扰自述（选填，仅本人可见，不发送给 AI）"><el-input v-model="intake.narrative" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="可简短描述，也可留空；无需填写身份或联系方式" /></el-form-item>
          <el-form-item label="这些困扰大约持续多久？"><el-select v-model="intake.duration"><el-option v-for="[value,label] in DURATION_OPTIONS" :key="value" :value="value" :label="label" /></el-select></el-form-item>
          <el-form-item label="对学习和日常生活的影响"><el-select v-model="intake.impact"><el-option v-for="[value,label] in IMPACT_OPTIONS" :key="value" :value="value" :label="label" /></el-select></el-form-item>
          <el-form-item label="是否希望得到人工帮助？"><el-select v-model="intake.helpSeeking"><el-option v-for="[value,label] in HELP_OPTIONS" :key="value" :value="value" :label="label" /></el-select></el-form-item>
          <el-checkbox v-model="intake.adultConfirmed">我确认已年满 18 周岁（自我声明，本版不收集生日）</el-checkbox>
          <p class="hint">未满 18 周岁请联系学校专业人员，仍可查看求助资源。本表不是紧急呼救或已联系教师的确认。</p>
          <el-checkbox v-if="!intakeLocked || !intakeSaved" v-model="intake.shareSummary">允许当前负责教师查看本任务的持续时间／生活影响摘要</el-checkbox>
          <div v-if="!intakeLocked || !intakeSaved" class="intake-actions"><el-button type="primary" :loading="savingIntake" :disabled="!intake.adultConfirmed || task.closed" @click="saveIntake">{{ intakeSaved ? '保存补充信息' : '保存并进入量表' }}</el-button></div>
        </el-form>
        <div v-if="intakeSaved" class="intake-actions">
          <p class="saved-summary">授权后，教师看到的是已保存的摘要。{{ savedSummaryText }}
            <strong v-if="intake.duration !== storedIntake.duration || intake.impact !== storedIntake.impact">当前修改尚未保存。若要共享新内容，请先保存补充信息。</strong>
          </p>
          <span>{{ savedShareSummary ? '本任务已授权共享持续时间／生活影响摘要' : '本任务未授权共享摘要' }}</span>
          <span v-if="intake.shareSummary !== savedShareSummary">共享设置待保存</span>
          <el-button :loading="sharing" :disabled="savingIntake || submitting" @click="toggleSharing">{{ savedShareSummary ? '撤回本任务共享' : '授权共享本任务摘要' }}</el-button>
        </div>
        <p class="hint">共享默认关闭，拒绝共享仍可筛查。首次量表提交后补充信息固定，共享授权仍可单独改变；自述和求助选择不在共享摘要中。</p>
        <el-button link type="primary" @click="router.push('/student/crisis')">查看求助资源</el-button>
      </section>
      <div v-if="canAnswer" class="head">
        <span class="label">选择量表：</span>
        <el-radio-group v-model="type" :disabled="submitting || loading || initializing" @change="loadQuestions">
          <el-radio-button value="PHQ9" :disabled="completedTypes.includes('PHQ9')">PHQ-9 抑郁筛查</el-radio-button>
          <el-radio-button value="GAD7" :disabled="completedTypes.includes('GAD7')">GAD-7 焦虑筛查</el-radio-button>
        </el-radio-group>
      </div>

      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="请根据过去两周内的实际情况作答，答案没有对错之分。"
        class="notice"
      />

      <div v-if="canAnswer" v-loading="loading || initializing" class="questions">
        <div v-for="(q, i) in questions" :key="i" class="question">
          <div class="q-text">{{ q.index }}. {{ q.text }}</div>
          <el-radio-group v-model="answers[i]" :disabled="submitting" class="options">
            <el-radio v-for="(opt, j) in q.options" :key="j" :value="j" class="option">
              <span class="score">{{ j }}</span>{{ opt }}
            </el-radio>
          </el-radio-group>
        </div>
      </div>

      <div v-if="canAnswer" class="footer">
        <el-button
          type="primary"
          size="large"
          :loading="submitting"
          :disabled="!answeredAll || initializing || loading || completedTypes.includes(type)"
          @click="onSubmit"
        >
          提交并生成报告
        </el-button>
        <span class="progress">已作答 {{ answeredCount }} / {{ questions.length }} 题</span>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onBeforeUnmount, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getScaleQuestions, submitScale, getScreeningBatch, getStudentTask, getScreeningIntake, saveScreeningIntake, setScreeningSharing } from '@/api'

import { DURATION_OPTIONS, IMPACT_OPTIONS, HELP_OPTIONS, contextText } from '@/utils/screening'

const router=useRouter(), route=useRoute()
const type=ref('PHQ9'), questions=ref([]), answers=ref([])
const loading=ref(false), submitting=ref(false), initializing=ref(true), loadError=ref(false)
const batchId=ref(''), completedTypes=ref([]), task=ref(null)
const safetyConcern = ref(false)
const intake=reactive({narrative:'',duration:'NOT_PROVIDED',impact:'NOT_PROVIDED',helpSeeking:'NOT_PROVIDED',adultConfirmed:false,shareSummary:false})
const intakeSaved=ref(false), intakeLocked=ref(false), savingIntake=ref(false), sharing=ref(false)
const intakeFields = Object.keys(intake)
const storedIntake = ref(null)
const savedShareSummary = computed(() => storedIntake.value?.shareSummary ?? false)
const savedSummaryText = computed(() =>
  `持续时间为${contextText('duration', storedIntake.value.duration)}，生活影响为${contextText('impact', storedIntake.value.impact)}。`)
const intakeDirty = computed(() => intakeSaved.value && intakeFields.some(key => intake[key] !== storedIntake.value[key]))
const batchComplete=computed(()=>completedTypes.value.length===2)
const canAnswer=computed(()=>!!task.value && intakeSaved.value && !intakeDirty.value && !task.value.closed && !batchComplete.value && !loadError.value)
const answeredCount=computed(()=>answers.value.filter(a=>a!==null && a!==undefined).length)
const answeredAll=computed(()=>questions.value.length>0 && answeredCount.value===questions.value.length)
let generation=0, questionSeq=0

function openReport() {
  return router.push(`/student/report?batchId=${batchId.value}`)
}

async function loadQuestions() {
  if (!canAnswer.value || loading.value) return
  const current=++questionSeq, gen=generation, requestedType=type.value
  loading.value=true; questions.value=[]; answers.value=[]
  try {
    const result=await getScaleQuestions(requestedType)
    if (current!==questionSeq || gen!==generation) return
    questions.value=result; answers.value=new Array(result.length).fill(null)
  } catch { /* 请求拦截器已提示。 */ }
  finally { if (current===questionSeq && gen===generation) loading.value=false }
}

async function initialize() {
  const gen=++generation; questionSeq++
  task.value=null; batchId.value=''; completedTypes.value=[]; questions.value=[]; answers.value=[]
  safetyConcern.value = false
  initializing.value=true; loadError.value=false; loading.value=false; intakeSaved.value=false; intakeLocked.value=false
  try {
    const detail=await getStudentTask(route.params.taskId)
    if (gen!==generation) return
    const [batch, saved]=await Promise.all([getScreeningBatch(detail.batchId),getScreeningIntake(detail.id)])
    if (gen!==generation) return
    task.value=detail; batchId.value=detail.batchId
    Object.assign(intake,saved); intakeSaved.value=saved.saved; intakeLocked.value=saved.locked; storedIntake.value=saved
    completedTypes.value=batch.records.map(r=>r.scaleType)
    safetyConcern.value = batch.safetyConcern === true
    type.value=completedTypes.value.includes('PHQ9')?'GAD7':'PHQ9'
    await loadQuestions()
  } catch { if (gen===generation) { loadError.value=true; task.value=null; batchId.value='' } }
  finally { if (gen===generation) initializing.value=false }
}

async function onSubmit() {
  if (submitting.value || savingIntake.value || sharing.value || initializing.value || loading.value || !canAnswer.value || !batchId.value || completedTypes.value.includes(type.value)) return
  if (!answeredAll.value) { ElMessage.warning('请完成所有题目后再提交'); return }
  const gen=generation, taskId=task.value.id
  submitting.value=true
  try {
    const report=await submitScale({batchId:batchId.value,scaleType:type.value,answers:[...answers.value]})
    if (gen!==generation) return
    completedTypes.value=report.sources.map(source=>source.scaleType); intakeLocked.value=true; answers.value=[]
    safetyConcern.value = report.safetyConcern === true
    if (report.batchComplete || report.safetyConcern) {
      if (report.safetyConcern) ElMessage.warning('本次结果需要优先人工跟进，请查看报告与求助提示')
      else ElMessage.success('本任务两份量表已完成，综合报告已生成')
      openReport()
    } else {
      ElMessage.success('本次报告已生成，请继续完成本任务另一份量表')
      type.value=type.value==='PHQ9'?'GAD7':'PHQ9'; await loadQuestions()
    }
  } catch {
    // 截止或授权变化时停止作答；网络失败时保留答案，恢复前重新核对任务。
    if (gen===generation) {
      let detail
      try { detail=await getStudentTask(taskId) }
      catch { if (gen===generation) loadError.value=true; return }
      if (gen!==generation) return
      task.value=detail
      try {
        // 成功响应可能在途中丢失，以服务器批次为准恢复已保存的进度。
        const batch=await getScreeningBatch(detail.batchId); if (gen!==generation) return
        const saved=batch.records.map(r=>r.scaleType)
        if (!saved.includes(type.value) || completedTypes.value.includes(type.value)) return
        completedTypes.value=saved; intakeLocked.value=true; answers.value=[]
        safetyConcern.value = batch.safetyConcern === true
        if (batch.safetyConcern || batchComplete.value) {
          if (batch.safetyConcern) ElMessage.warning('本次结果需要优先人工跟进，请查看报告与求助提示')
          else ElMessage.success('本次作答已保存，请查看报告')
          openReport()
        } else {
          ElMessage.success('本次作答已保存，请继续完成本任务另一份量表')
          type.value=type.value==='PHQ9'?'GAD7':'PHQ9'; await loadQuestions()
        }
      } catch { /* 批次暂时读不到时保留页面现状，学生可以稍后再次提交，由服务端拦截重复作答。 */ }
    }
  } finally { submitting.value=false }
}
async function saveIntake() {
  if (savingIntake.value || sharing.value || submitting.value || !task.value || task.value.closed || !intake.adultConfirmed) return
  const gen=generation
  savingIntake.value=true
  try {
    const saved=await saveScreeningIntake(task.value.id,{...intake})
    if (gen!==generation) return
    Object.assign(intake,saved); intakeSaved.value=saved.saved; intakeLocked.value=saved.locked; storedIntake.value=saved
    ElMessage.success('补充信息已保存')
    if (!questions.value.length) await loadQuestions()
  } catch { /* 保留填写内容；错误由请求拦截器提示。 */ }
  finally { savingIntake.value=false }
}
async function toggleSharing() {
  if (sharing.value || submitting.value || savingIntake.value || !task.value) return
  // 共享是独立操作，按服务端已保存状态切换；其他补充信息草稿和任务截止不阻塞授权。
  const gen=generation, next=!savedShareSummary.value
  sharing.value=true
  try {
    await setScreeningSharing(task.value.id,next)
    if (gen!==generation) return
    intake.shareSummary=next
    // 授权请求只保存共享字段，不能把其他未保存草稿误标为已保存。
    storedIntake.value.shareSummary = next
    ElMessage.success(next?'已授权本任务摘要共享':'已撤回本任务摘要共享')
  } catch { /* 未确认成功时保留原状态。 */ }
  finally { sharing.value=false }
}
watch(()=>route.params.taskId,initialize)
onMounted(initialize)
onBeforeUnmount(()=>{ generation++; questionSeq++ })
</script>

<style scoped>
.intake { margin:20px 0; padding:16px; background:#f7f9fc; border-radius:8px; }
.intake .el-select { width:100%; }
.intake-actions { display:flex; align-items:center; gap:12px; margin-top:16px; flex-wrap:wrap; }
.saved-summary { width:100%; margin:0; line-height:1.6; }
.hint { color:#606266; font-size:13px; line-height:1.7; }
.batch-head { display: flex; align-items: center; gap: 12px; margin-bottom: 16px; flex-wrap: wrap; }
.head {
  display: flex;
  align-items: center;
  margin-bottom: 16px;
}
.label {
  font-weight: 600;
  margin-right: 8px;
}
.notice {
  margin-bottom: 20px;
}
.question {
  padding: 16px 0;
  border-bottom: 1px solid #f0f0f0;
}
.q-text {
  font-size: 15px;
  color: #303133;
  margin-bottom: 10px;
  line-height: 1.6;
}
.options {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.option {
  height: auto;
  padding: 4px 0;
  margin-right: 0;
}
.score {
  display: inline-block;
  min-width: 20px;
  color: #909399;
  margin-right: 6px;
}
.footer {
  margin-top: 24px;
  display: flex;
  align-items: center;
  gap: 16px;
}
.progress {
  color: #909399;
  font-size: 13px;
}
</style>
