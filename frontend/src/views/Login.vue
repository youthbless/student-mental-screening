<template>
  <div class="login-page">
    <el-card class="login-card">
      <h2 class="title">学生心理状态辅助筛查与预警系统</h2>
      <p class="subtitle">基于大语言模型的心理健康辅助筛查平台</p>
      <el-form :model="form" @submit.prevent="onSubmit">
        <el-form-item>
          <el-input
            v-model="form.username"
            placeholder="用户名"
            :prefix-icon="User"
            size="large"
          />
        </el-form-item>
        <el-form-item>
          <el-input
            v-model="form.password"
            type="password"
            placeholder="密码"
            :prefix-icon="Lock"
            size="large"
            show-password
            @keyup.enter="onSubmit"
          />
        </el-form-item>
        <el-button
          type="primary"
          class="btn"
          size="large"
          :loading="loading"
          @click="onSubmit"
        >
          登录
        </el-button>
        <div v-if="registrationEnabled" class="tip">
          还没有账号？<router-link to="/register">立即注册</router-link>
        </div>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { getRegistrationStatus } from '@/api'
import { useUserStore } from '@/store/user'

const router = useRouter()
const userStore = useUserStore()
const loading = ref(false)
const registrationEnabled = ref(false)
const form = reactive({ username: '', password: '' })

onMounted(async () => {
  try {
    const status = await getRegistrationStatus()
    registrationEnabled.value = status?.enabled === true
  } catch {
    registrationEnabled.value = false
  }
})

async function onSubmit() {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入用户名和密码')
    return
  }
  loading.value = true
  try {
    const resp = await userStore.login({ username: form.username, password: form.password })
    ElMessage.success('登录成功')
    // 学生未签知情同意书时，强制跳转到同意书页面
    const role = userStore.role
    if ((role === 'STUDENT') && !resp?.consentAgreed) {
      router.push('/student/consent')
    } else if (role === 'ADMIN') {
      router.push('/admin/users')
    } else if (role === 'COUNSELOR') {
      router.push('/teacher/classes')
    } else {
      router.push('/student/tasks')
    }
  } catch (e) {
    // 错误提示已在请求拦截器中处理
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #4a90d9 0%, #6bb7f0 100%);
}
.login-card {
  width: 400px;
  padding: 12px 16px;
}
.title {
  text-align: center;
  color: #303133;
  margin-bottom: 6px;
}
.subtitle {
  text-align: center;
  color: #909399;
  font-size: 13px;
  margin-bottom: 24px;
}
.btn {
  width: 100%;
}
.tip {
  margin-top: 16px;
  text-align: center;
  color: #c0c4cc;
  font-size: 12px;
}
.tip a {
  color: #4a90d9;
  text-decoration: none;
}
.tip a:hover {
  text-decoration: underline;
}
</style>
