<template>
  <div class="consent-page">
    <el-card class="card" v-loading="checking">
      <h3 class="title">心理状态筛查知情同意书（2.0）</h3>
      <div class="content">
        <p>欢迎参加本次心理状态辅助筛查。在开始之前，请仔细阅读以下内容，了解相关权利与说明。</p>
        <ol>
          <li><strong>目的说明</strong>：本系统用于帮助您了解自身的情绪与心理状态，筛查结果仅作为自我了解与进一步求助的参考，不构成医学诊断。</li>
          <li><strong>数据使用</strong>：本版适用于自我确认已年满 18 周岁的高校学生。量表作答、持续时间、生活影响和求助意愿用于本轮规则解释与人工复核。自述可留空，补充选项可不愿回答。量表和结构化信息按账号权限保存，自述和聊天内容加密存储；不声称原始作答已匿名化。</li>
          <li><strong>隐私保护</strong>：应用内完整报告、自述与聊天仅开放学生本人。教师可查看当前负责学生的预警与任务完成情况；持续时间／生活影响摘要须每任务另行授权，默认不共享，拒绝共享不影响筛查，求助选择和自述不在共享摘要内。系统管理员没有教师筛查数据入口。</li>
          <li><strong>AI 说明</strong>：系统接入了大语言模型用于共情交流与生成建议，AI <strong>仅用于交互辅助，不做风险判断</strong>；分数、关注方向、安全提示与复核需求由固定规则计算。使用外部模型时，会发送当前量表题目及得分用于补充说明，聊天会发送本次内容和近期对话；不发送姓名、学号、困扰自述及本轮结构化补充信息。</li>
          <li><strong>危机处理</strong>：安全关注与总分分别判断。显示待复核不代表已联系到教师或已完成真实处置；不等待另一份量表完成，也不能替代专业人员的安全评估。</li>
          <li><strong>自愿与退出</strong>：参与完全自愿，您可以停止使用或撤回同意，也可单独撤回每项任务的摘要共享。撤回总同意后停止新的筛查与 AI 交流并关闭已有任务共享；历史数据不自动删除。重新同意不会恢复先前共享选择。</li>
        </ol>
        <p class="warn">如果您当前正面临强烈的痛苦或有伤害自己的想法，请立即拨打心理援助热线或联系学校心理中心、辅导员寻求帮助。</p>
      </div>
      <div class="footer">
        <template v-if="agreed">
          <p>你已同意参与本次辅助筛查。</p>
          <el-button type="primary" @click="router.push('/student/tasks')">继续筛查</el-button>
          <el-button type="danger" plain :loading="loading" @click="onWithdraw">撤回同意</el-button>
        </template>
        <el-button v-else type="primary" :loading="loading" :disabled="checking || !loaded" @click="onAgree">
          我已阅读并同意
        </el-button>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { agreeConsent, getConsent, withdrawConsent } from '@/api'

const router = useRouter()
const loading = ref(false)
const checking = ref(true)
const loaded = ref(false)
const agreed = ref(false)

onMounted(async () => {
  try {
    const consent = await getConsent()
    agreed.value = consent.agreed
    loaded.value = true
  } catch {
    // 查询失败时不假定用户尚未同意。
  } finally {
    checking.value = false
  }
})

async function onWithdraw() {
  try {
    await ElMessageBox.confirm('撤回后将停止新的量表作答和 AI 对话。已有记录不会自动删除，可在重新同意后继续使用。', '撤回知情同意', {
      confirmButtonText: '确认撤回', cancelButtonText: '取消', type: 'warning'
    })
  } catch {
    return
  }
  loading.value = true
  try {
    await withdrawConsent()
    agreed.value = false
    ElMessage.success('已撤回同意，新的筛查和对话已停止')
  } catch {
    // 拦截器已提示。
  } finally {
    loading.value = false
  }
}

async function onAgree() {
  loading.value = true
  try {
    await agreeConsent()
    ElMessage.success('已签署知情同意书')
    router.replace('/student/tasks')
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
