<template>
  <div class="scale-page">
    <el-card>
      <div class="head">
        <span class="label">选择量表：</span>
        <el-radio-group v-model="type" @change="loadQuestions">
          <el-radio-button value="PHQ9">PHQ-9 抑郁筛查</el-radio-button>
          <el-radio-button value="GAD7">GAD-7 焦虑筛查</el-radio-button>
        </el-radio-group>
      </div>

      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="请根据过去两周内的实际情况作答，答案没有对错之分。"
        class="notice"
      />

      <div v-loading="loading" class="questions">
        <div v-for="(q, i) in questions" :key="i" class="question">
          <div class="q-text">{{ q.index }}. {{ q.text }}</div>
          <el-radio-group v-model="answers[i]" class="options">
            <el-radio v-for="(opt, j) in q.options" :key="j" :value="j" class="option">
              <span class="score">{{ j }}</span>{{ opt }}
            </el-radio>
          </el-radio-group>
        </div>
      </div>

      <div class="footer">
        <el-button
          type="primary"
          size="large"
          :loading="submitting"
          :disabled="!answeredAll"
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
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getScaleQuestions, submitScale } from '@/api'

const router = useRouter()
const type = ref('PHQ9')
const questions = ref([])
const answers = ref([])
const loading = ref(false)
const submitting = ref(false)

const answeredCount = computed(
  () => answers.value.filter((a) => a !== null && a !== undefined).length
)
const answeredAll = computed(
  () => questions.value.length > 0 && answeredCount.value === questions.value.length
)

async function loadQuestions() {
  loading.value = true
  try {
    questions.value = await getScaleQuestions(type.value)
    answers.value = new Array(questions.value.length).fill(null)
  } catch (e) {
    // 拦截器已提示
  } finally {
    loading.value = false
  }
}

async function onSubmit() {
  if (!answeredAll.value) {
    ElMessage.warning('请完成所有题目后再提交')
    return
  }
  submitting.value = true
  try {
    await submitScale({ scaleType: type.value, answers: answers.value })
    ElMessage.success('评估完成')
    router.push('/student/report')
  } catch (e) {
    // 拦截器已提示
  } finally {
    submitting.value = false
  }
}

onMounted(loadQuestions)
</script>

<style scoped>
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
