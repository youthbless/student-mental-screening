<template>
  <div class="chat-page">
    <el-card class="chat-card">
      <div class="messages" ref="msgBox">
        <div v-if="!messages.length && !sending" class="welcome">
          👋 你好，我是你的心理陪伴助手。在这里，你可以放心地聊聊最近的感受。我会认真倾听。
        </div>
        <div v-if="hasMore && messages.length" class="load-more">
          <el-button link :loading="loadingMore" @click="onLoadMore">加载更早的记录</el-button>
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
      <div class="input-bar">
        <el-button :disabled="sending || loadingHistory || loadingMore || !messages.length" @click="onClear">清空记录</el-button>
        <el-input
          v-model="input"
          placeholder="和我说说你的感受吧…"
          @keyup.enter="onSend"
        />
        <el-button type="primary" :loading="sending" :disabled="loadingHistory" @click="onSend">发送</el-button>
      </div>
      <p class="disclaimer">* 本对话由 AI 提供共情陪伴，不构成诊断或治疗建议；如遇危机请前往「危机资源」页获取帮助。</p>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick } from 'vue'
import { ElMessageBox } from 'element-plus'
import { sendChat, getChatHistory, clearChatHistory } from '@/api'

const PAGE_SIZE = 20
let msgIdCounter = 0
const messages = ref([])

// 为每条消息添加唯一 ID，避免用数组索引作为 key
function withUniqueId(msg) {
  return { ...msg, _id: msg.id ? `server-${msg.id}` : `${msg.role}-${Date.now()}-${++msgIdCounter}` }
}
const input = ref('')
const sending = ref(false)
const msgBox = ref(null)
const currentPage = ref(1)
const hasMore = ref(false)
const loadingMore = ref(false)
const loadingHistory = ref(true)
const oldestHistoryId = ref(null)

function scrollBottom() {
  nextTick(() => {
    if (msgBox.value) {
      msgBox.value.scrollTop = msgBox.value.scrollHeight
    }
  })
}

async function onSend() {
  const content = input.value.trim()
  if (!content || sending.value || loadingHistory.value) return
  messages.value.push(withUniqueId({ role: 'USER', content }))
  input.value = ''
  sending.value = true
  scrollBottom()
  try {
    const reply = await sendChat({ content })
    messages.value.push(withUniqueId({ role: 'ASSISTANT', content: reply }))
    scrollBottom()
  } catch (e) {
    // 拦截器已提示
  } finally {
    sending.value = false
  }
}

async function onLoadMore() {
  if (loadingMore.value || !oldestHistoryId.value) return
  loadingMore.value = true
  try {
    const nextPage = currentPage.value + 1
    const olderMessages = await getChatHistory(nextPage, PAGE_SIZE, oldestHistoryId.value)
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
    loadingMore.value = false
  }
}

async function onClear() {
  try {
    await ElMessageBox.confirm('确定要清空全部聊天记录吗？此操作不可恢复。', '提示', {
      type: 'warning',
      confirmButtonText: '清空',
      cancelButtonText: '取消'
    })
    await clearChatHistory()
    messages.value = []
    currentPage.value = 1
    hasMore.value = false
    oldestHistoryId.value = null
  } catch (e) {
    // 取消或拦截器已提示
  }
}

onMounted(async () => {
  try {
    const list = await getChatHistory(1, PAGE_SIZE)
    messages.value = list.map(withUniqueId)
    oldestHistoryId.value = list.length ? list[0].id : null
    hasMore.value = list.length >= PAGE_SIZE
    currentPage.value = 1
    scrollBottom()
  } catch (e) {
    // 拦截器已提示
  } finally {
    loadingHistory.value = false
  }
})
</script>

<style scoped>
.chat-page {
  max-width: 760px;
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
.disclaimer {
  font-size: 12px;
  color: #c0c4cc;
  text-align: center;
  padding-bottom: 8px;
}
</style>
