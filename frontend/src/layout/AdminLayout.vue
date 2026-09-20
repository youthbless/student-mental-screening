<template>
  <el-container class="layout">
    <el-aside width="220px">
      <div class="logo">管理后台</div>
      <el-menu
        router
        :default-active="$route.path"
        background-color="#2b3a4a"
        text-color="#cfd8e3"
        active-text-color="#ffffff"
      >
        <el-menu-item index="/admin/dashboard">
          <el-icon><Odometer /></el-icon><span>数据看板</span>
        </el-menu-item>
        <el-menu-item index="/admin/risks">
          <el-icon><Warning /></el-icon><span>风险预警</span>
        </el-menu-item>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="header">
        <span class="title">学生心理状态辅助筛查与预警系统 · 管理端</span>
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
import { useRouter } from 'vue-router'
import { useUserStore } from '@/store/user'

const router = useRouter()
const userStore = useUserStore()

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
