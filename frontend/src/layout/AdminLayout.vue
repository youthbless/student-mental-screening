<template>
  <el-container class="layout">
    <el-aside width="220px">
      <div class="logo">{{ userStore.role === 'ADMIN' ? '系统管理' : '教师工作台' }}</div>
      <el-menu
        router
        :default-active="$route.path"
        background-color="#2b3a4a"
        text-color="#cfd8e3"
        active-text-color="#ffffff"
      >
        <el-menu-item v-if="userStore.role === 'ADMIN'" index="/admin/users">
          <el-icon><User /></el-icon><span>账号管理</span>
        </el-menu-item>
        <el-menu-item v-if="userStore.role === 'COUNSELOR'" index="/teacher/classes">
          <el-icon><School /></el-icon><span>负责班级与学生</span>
        </el-menu-item>
        <el-menu-item v-if="userStore.role === 'COUNSELOR'" index="/teacher/dashboard">
          <el-icon><Odometer /></el-icon><span>历史记录统计</span>
        </el-menu-item>
        <el-menu-item v-if="userStore.role === 'COUNSELOR'" index="/teacher/statistics">
          <el-icon><Odometer /></el-icon><span>班级分类统计</span>
        </el-menu-item>
        <el-menu-item v-if="userStore.role === 'COUNSELOR'" index="/teacher/tasks">
          <el-icon><Edit /></el-icon><span>筛查任务</span>
        </el-menu-item>
        <el-menu-item v-if="userStore.role === 'ADMIN'" index="/admin/classes">
          <el-icon><School /></el-icon><span>班级与师生关系</span>
        </el-menu-item>
        <el-menu-item v-if="userStore.role === 'ADMIN'" index="/admin/knowledge">
          <el-icon><Reading /></el-icon><span>心理知识内容</span>
        </el-menu-item>
        <el-menu-item v-if="userStore.role === 'ADMIN'" index="/admin/resources">
          <el-icon><FirstAidKit /></el-icon><span>求助资源管理</span>
        </el-menu-item>
        <el-menu-item v-if="userStore.role === 'ADMIN'" index="/admin/audit-logs">
          <el-icon><Tickets /></el-icon><span>操作日志</span>
        </el-menu-item>
        <el-menu-item v-if="userStore.role === 'COUNSELOR'" index="/teacher/risks">
          <el-icon><Warning /></el-icon><span>负责学生预警</span>
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="header">
        <span class="title">学生心理状态辅助筛查与预警系统 · {{ userStore.role === 'ADMIN' ? '系统管理' : '教师端' }}</span>
        <el-dropdown @command="onCommand">
          <span class="user">
            {{ userStore.realName || userStore.user?.username }}
            <el-icon><ArrowDown /></el-icon>
          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="logout" :disabled="loggingOut">{{ loggingOut ? '正在退出…' : '退出登录' }}</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </el-header>
      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'

const router = useRouter()
const userStore = useUserStore()
const loggingOut = ref(false)

async function onCommand(cmd) {
  if (cmd === 'logout' && !loggingOut.value) {
    loggingOut.value = true
    try {
      await userStore.logout()
      await router.replace('/login')
    } catch {
      // 请求拦截器已提示。
    } finally {
      loggingOut.value = false
    }
  }
}
</script>

<style scoped>
.layout {
  height: 100%;
}
.logo {
  height: 60px;
  line-height: 60px;
  text-align: center;
  color: #fff;
  font-size: 17px;
  font-weight: 600;
  background-color: #243240;
}
.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: #fff;
  border-bottom: 1px solid #e6e6e6;
}
.title {
  font-size: 16px;
  color: #303133;
}
.user {
  cursor: pointer;
  color: #303133;
  display: flex;
  align-items: center;
  gap: 4px;
}
.main {
  background-color: #f5f7fa;
  overflow-y: auto;
}
</style>
