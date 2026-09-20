<template>
  <div class="consent-page">
    <el-card class="card">
      <h3 class="title">心理状态筛查知情同意书</h3>
      <div class="content">
        <p>欢迎参加本次心理状态辅助筛查。在开始之前，请仔细阅读以下内容，了解相关权利与说明。</p>
        <ol>
          <li><strong>目的说明</strong>：本系统用于帮助您了解自身的情绪与心理状态，筛查结果仅作为自我了解与进一步求助的参考，不构成医学诊断。</li>
          <li><strong>数据使用</strong>：您填写的量表与对话内容将仅用于心理状态辅助评估，并以<strong>脱敏</strong>形式存储与展示。</li>
          <li><strong>隐私保护</strong>：您的个人信息将严格保密，未经您同意不会向无关第三方披露。系统管理员在必要时可查看脱敏后的数据用于预警处置。</li>
          <li><strong>AI 说明</strong>：系统接入了大语言模型用于共情交流与生成建议，AI <strong>仅用于交互辅助，不做风险判断</strong>；风险等级由客观量表规则计算。</li>
          <li><strong>危机处理</strong>：若系统检测到您可能存在较高风险，学校心理中心或相关老师可能会与您联系以提供支持，这是为了您的安全与健康。</li>
          <li><strong>自愿与退出</strong>：参与完全自愿，您可以在任何时候停止使用本系统，这不会影响您的任何权益。</li>
        </ol>
        <p class="warn">如果您当前正面临强烈的痛苦或有伤害自己的想法，请立即拨打心理援助热线或联系学校心理中心、辅导员寻求帮助。</p>
      </div>
      <div class="footer">
        <el-button type="primary" :loading="loading" @click="onAgree">
          我已阅读并同意
        </el-button>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { agreeConsent } from '@/api'

const router = useRouter()
const loading = ref(false)

async function onAgree() {
  loading.value = true
  try {
    await agreeConsent()
    ElMessage.success('已签署知情同意书')
    router.replace('/student/scale')
  } catch (e) {
    // 拦截器已提示
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.consent-page {
  max-width: 760px;
  margin: 0 auto;
}
.title {
  text-align: center;
  margin-bottom: 20px;
}
.content {
  line-height: 1.9;
  color: #333;
  font-size: 14px;
}
.content ol {
  padding-left: 22px;
  margin: 10px 0;
}
.content li {
  margin-bottom: 10px;
}
.warn {
  color: #e6a23c;
  margin-top: 16px;
}
.footer {
  text-align: center;
  margin-top: 24px;
}
</style>
