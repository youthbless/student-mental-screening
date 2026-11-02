<template>
  <div class="login-page">
    <el-card class="login-card">
      <h2 class="title">学生心理状态辅助筛查与预警系统</h2>
      <p class="subtitle">学生注册</p>
      <el-form :model="form" :rules="rules" ref="formRef" @submit.prevent="onSubmit" label-position="top">
        <el-form-item label="用户名" prop="username">
          <el-input
            v-model="form.username"
            placeholder="请输入用户名"
            :prefix-icon="User"
            size="large"
          />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            placeholder="请输入密码"
            :prefix-icon="Lock"
            size="large"
            show-password
          />
        </el-form-item>
        <el-form-item label="真实姓名" prop="realName">
          <el-input
            v-model="form.realName"
            placeholder="请输入真实姓名"
            :prefix-icon="UserFilled"
            size="large"
          />
        </el-form-item>
        <el-form-item label="学号" prop="studentNo">
          <el-input
            v-model="form.studentNo"
            placeholder="请输入学号"
            :prefix-icon="Postcard"
            size="large"
          />
        </el-form-item>
        <p v-if="registrationChecked && !registrationEnabled" class="closed">当前环境未开放学生自助注册，请使用已有账号登录。</p>
        <el-button
          type="primary"
          class="btn"
          size="large"
          :loading="loading"
          :disabled="!registrationEnabled"
          @click="onSubmit"
        >
          注册并登录
        </el-button>
        <div class="tip">
          已有账号？<router-link to="/login">返回登录</router-link>
        </div>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock, UserFilled, Postcard } from '@element-plus/icons-vue'
import { getRegistrationStatus } from '@/api'
import { useUserStore } from '@/store/user'

const router = useRouter()
const userStore = useUserStore()
const formRef = ref(null)
const loading = ref(false)
const registrationEnabled = ref(false)
const registrationChecked = ref(false)

onMounted(async () => {
  try {
    const status = await getRegistrationStatus()
    registrationEnabled.value = status?.enabled === true
  } catch {
    registrationEnabled.value = false
  } finally {
    registrationChecked.value = true
  }
})

const form = reactive({
  username: '',
  password: '',
  realName: '',
  studentNo: ''
})

const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
  realName: [{ required: true, message: '请输入真实姓名', trigger: 'blur' }],
  studentNo: [{ required: true, message: '请输入学号', trigger: 'blur' }]
}

async function onSubmit() {
  if (!registrationEnabled.value) {
    ElMessage.warning('当前环境未开放学生自助注册')
    return
  }
  if (!formRef.value) return
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    loading.value = true
    try {
      const resp = await userStore.register({
        username: form.username,
        password: form.password,
        realName: form.realName,
        studentNo: form.studentNo
      })
      ElMessage.success('注册成功')
      // 注册后自动登录，学生需先签署知情同意书
      if (resp?.consentAgreed) {
        router.push('/student/tasks')
      } else {
        router.push('/student/consent')
      }
    } catch (e) {
      // 错误提示已在请求拦截器中处理
    } finally {
      loading.value = false
    }
  })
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
.closed {
  text-align: center;
  color: #909399;
  font-size: 13px;
  margin: 0 0 12px;
}
</style>
