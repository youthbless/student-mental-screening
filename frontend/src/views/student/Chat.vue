<template>
  <div class="chat-page">
    <el-card class="chat-card">
      <div class="messages" ref="msgBox">
        <div v-if="!messages.length && !sending" class="welcome">
          👋 你好，我是你的心理陪伴助手。在这里，你可以放心地聊聊最近的感受。我会认真倾听。
        </div>
        <div v-if="hasMore && messages.length" class="load-more">
          <el-button link :loading="loadingMore" :disabled="sending || loadingHistory || clearing" @click="onLoadMore">加载更早的记录</el-button>
        </div>
        <div
          v-for="(m, i) in messages"
          :key="m._id || `${m.role}-${i}-${m.content?.length}`"
          :class="['msg', m.role === 'USER' ? 'user' : 'assistant']"
        >
          <div class="bubble">{{ m.content }}</div>
        </div>
        <div v-if="sending" class="msg assistant">
          <div class="bubble">正在思考…</div>
        </div>
      </div>
      <div v-if="uncertainMessage" class="send-notice">
        <el-alert type="warning" :closable="false" title="这条消息的送达状态未确认。请核对聊天记录后再决定是否重发。" :description="uncertainMessage" />
        <el-button link :loading="loadingHistory" @click="loadHistory">重新读取聊天记录</el-button>
      </div>
      <div class="input-bar">
        <el-button :loading="clearing" :disabled="sending || loadingHistory || loadingMore || clearing || !messages.length" @click="onClear">清空记录</el-button>
        <el-input
          v-model="input"
          :disabled="clearing"
          placeholder="和我说说你的感受吧…"
          @keyup.enter="onSend"
        />
        <el-button type="primary" :loading="sending" :disabled="loadingHistory || loadingMore || clearing" @click="onSend">发送</el-button>
      </div>
      <p class="disclaimer">* 本对话由 AI 提供共情陪伴，不构成诊断或治疗建议；如遇危机请前往「危机资源」页获取帮助。</p>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount, nextTick } from 'vue'
import { ElMessageBox } from 'element-plus'
import { sendChat, getChatHistory, clearChatHistory } from '@/api'

const PAGE_SIZE = 20
let msgIdCounter = 0
let chatGeneration = 0

const messages = ref([])
const input = ref('')
const sending = ref(false)
const clearing = ref(false)
const msgBox = ref(null)
const currentPage = ref(1)
const hasMore = ref(false)
const loadingMore = ref(false)
const loadingHistory = ref(true)
const oldestHistoryId = ref(null)
const uncertainMessage = ref('')

// 为每条消息添加唯一 ID，避免用数组索引作为 key
function withUniqueId(msg) {
  return { ...msg, _id: msg.id ? `server-${msg.id}` : `${msg.role}-${Date.now()}-${++msgIdCounter}` }
}

function scrollBottom() {
  nextTick(() => {
    if (msgBox.value) {
      msgBox.value.scrollTop = msgBox.value.scrollHeight
    }
  })
}

async function onSend() {
  const content = input.value.trim()
  if (!content || sending.value || clearing.value || loadingHistory.value || loadingMore.value) return
  const generation = chatGeneration
  uncertainMessage.value = ''
  const pending = withUniqueId({ role: 'USER', content })
  messages.value.push(pending)
  input.value = ''
  sending.value = true
  scrollBottom()
  try {
    const reply = await sendChat({ content })
    if (generation !== chatGeneration) return
    messages.value.push(withUniqueId({ role: 'ASSISTANT', content: reply }))
    scrollBottom()
  } catch (error) {
    if (generation !== chatGeneration) return
    const index = messages.value.findIndex((message) => message._id === pending._id)
    if (index !== -1) messages.value.splice(index, 1)
    if (error.businessCode === 1008) {
      uncertainMessage.value = ''
      await loadHistory()
    } else {
      const rejected = [400, 401, 403, 429].includes(error.response?.status)
        || [1001, 1005].includes(error.businessCode)
      if (rejected) {
        if (!input.value) input.value = content
      } else {
        uncertainMessage.value = content
        await loadHistory()
      }
    }
  } finally {
    if (generation === chatGeneration) sending.value = false
  }
}

async function onLoadMore() {
  if (loadingMore.value || loadingHistory.value || sending.value || clearing.value || !oldestHistoryId.value) return
  const generation = chatGeneration
  loadingMore.value = true
  try {
    const nextPage = currentPage.value + 1
    const olderMessages = await getChatHistory(nextPage, PAGE_SIZE, oldestHistoryId.value)
    if (generation !== chatGeneration) return
    if (olderMessages.length > 0) {
      const previousHeight = msgBox.value?.scrollHeight || 0
      const previousTop = msgBox.value?.scrollTop || 0
      const olderWithId = olderMessages.map(withUniqueId)
      messages.value = [...olderWithId, ...messages.value]
      oldestHistoryId.value = olderMessages[0].id
      currentPage.value = nextPage
      await nextTick()
      if (msgBox.value) msgBox.value.scrollTop = previousTop + msgBox.value.scrollHeight - previousHeight
    }
    hasMore.value = olderMessages.length >= PAGE_SIZE
  } catch (e) {
    // 拦截器已提示
  } finally {
    if (generation === chatGeneration) loadingMore.value = false
  }
}

async function onClear() {
  if (clearing.value) return
  const generation = chatGeneration
  clearing.value = true
  try {
    await ElMessageBox.confirm('确定要清空全部聊天记录吗？此操作不可恢复。', '提示', {
      type: 'warning',
      confirmButtonText: '清空',
      cancelButtonText: '取消'
    })
    if (generation !== chatGeneration) return
    await clearChatHistory()
    chatGeneration += 1
    messages.value = []
    currentPage.value = 1
    hasMore.value = false
    oldestHistoryId.value = null
    uncertainMessage.value = ''
    sending.value = false
    loadingMore.value = false
    loadingHistory.value = false
  } catch (e) {
    // 取消或拦截器已提示
  } finally {
    clearing.value = false
  }
}

async function loadHistory() {
  const generation = chatGeneration
  loadingHistory.value = true
  try {
    const list = await getChatHistory(1, PAGE_SIZE)
    if (generation !== chatGeneration) return
    messages.value = list.map(withUniqueId)
    oldestHistoryId.value = list.length ? list[0].id : null
    hasMore.value = list.length >= PAGE_SIZE
    currentPage.value = 1
    scrollBottom()
  } catch (e) {
    // 拦截器已提示
  } finally {
    if (generation === chatGeneration) loadingHistory.value = false
  }
}

onMounted(loadHistory)
onBeforeUnmount(() => {
  // 确认框挂在 body 下，切号或离开页面时一并关闭并作废旧确认。
  chatGeneration++
  if (clearing.value) ElMessageBox.close()
})
</script>

<style scoped>
.chat-page {
  max-width: 860px;
  margin: 0 auto;
  height: calc(100vh - 140px);
}
.chat-card {
  height: 100%;
  display: flex;
  flex-direction: column;
}
.messages {
  flex: 1;
  overflow-y: auto;
  padding: 16px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.welcome {
  text-align: center;
  color: #909399;
  padding: 40px 20px;
  font-size: 14px;
}
.load-more {
  text-align: center;
  padding: 8px 0;
}
.msg {
  display: flex;
}
.msg.user {
  justify-content: flex-end;
}
.msg.assistant {
  justify-content: flex-start;
}
.bubble {
  max-width: 70%;
  padding: 10px 14px;
  border-radius: 10px;
  line-height: 1.6;
  font-size: 14px;
  white-space: pre-wrap;
  word-break: break-word;
}
.user .bubble {
  background-color: #409eff;
  color: #fff;
}
.assistant .bubble {
  background-color: #f0f2f5;
  color: #303133;
}
.input-bar {
  display: flex;
  gap: 8px;
  padding: 12px;
  border-top: 1px solid #f0f0f0;
}
.send-notice {
  margin: 0 12px;
}
.disclaimer {
  font-size: 12px;
  color: #c0c4cc;
  text-align: center;
  padding-bottom: 8px;
}
</style>
