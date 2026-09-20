<template>
  <el-container class="layout">
    <el-aside width="220px">
      <div class="logo">心理筛查系统</div>
      <el-menu
        router
        :default-active="$route.path"
        background-color="#2b3a4a"
        text-color="#cfd8e3"
        active-text-color="#ffffff"
      >
        <el-menu-item index="/student/scale">
          <el-icon><Edit /></el-icon><span>量表筛查</span>
        </el-menu-item>
        <el-menu-item index="/student/report">
          <el-icon><Document /></el-icon><span>我的报告</span>
        </el-menu-item>
        <el-menu-item index="/student/chat">
          <el-icon><ChatDotRound /></el-icon><span>心理陪伴</span>
        </el-menu-item>
        <el-menu-item index="/student/crisis">
          <el-icon><FirstAidKit /></el-icon><span>危机资源</span>
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="header">
        <span class="title">学生心理状态辅助筛查与预警系统</span>
        <el-dropdown @command="onCommand">
          <span class="user">
            {{ userStore.realName || userStore.user?.username }}
            <el-icon><ArrowDown /></el-icon>
          </span>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="logout">退出登录</el-dropdown-item>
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
import { onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'
import { getConsent } from '@/api'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

onMounted(async () => {
  // 学生未签署知情同意时，引导到同意页
  if (userStore.role === 'STUDENT' && route.path !== '/student/consent') {
    try {
      const c = await getConsent()
      if (!c.agreed) {
        router.replace('/student/consent')
      }
    } catch (e) {
      // 忽略，避免影响正常使用
    }
  }
})

function onCommand(cmd) {
  if (cmd === 'logout') {
    userStore.logout()
    router.push('/login')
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
