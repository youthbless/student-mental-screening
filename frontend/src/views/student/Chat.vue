<template>
  <div class="chat-page">
    <el-card class="chat-card">
      <div class="mode-bar">
        <el-radio-group v-model="mode" size="small">
          <el-radio-button value="CHAT">陪伴聊天</el-radio-button>
          <el-radio-button value="KNOWLEDGE">知识问答</el-radio-button>
        </el-radio-group>
        <span class="mode-hint">
          {{ mode === 'CHAT' ? '支持性对话，历史记录自动保存' : '仅依据已审核资料回答，并展示来源' }}
        </span>
      </div>

      <template v-if="mode === 'CHAT'">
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
      </template>

      <template v-else>
        <div class="messages knowledge-messages" ref="knowledgeBox">
          <div v-if="!knowledgeMessages.length && !knowledgeSending" class="welcome knowledge-welcome">
            <p>你可以问我一般心理知识。回答只来自管理员录入并经专业审核的资料，并附上来源。</p>
            <div class="suggestions">
              <el-button v-for="q in suggestions" :key="q" size="small" plain @click="askSuggestion(q)">
                {{ q }}
              </el-button>
            </div>
          </div>
          <div
            v-for="m in knowledgeMessages"
            :key="m._id"
            :class="['msg', m.role === 'USER' ? 'user' : 'assistant']"
          >
            <div v-if="m.role === 'USER'" class="bubble">{{ m.content }}</div>
            <div v-else class="bubble knowledge-answer">
              <div class="answer-text">{{ m.answer }}</div>
              <div v-if="m.degraded || m.insufficient || m.crisis" class="answer-flags">
                <el-tag v-if="m.degraded" size="small" type="info">模型暂不可用，展示已审核资料原文</el-tag>
                <el-tag v-if="m.insufficient" size="small" type="warning">资料不足</el-tag>
                <el-tag v-if="m.crisis" size="small" type="danger">安全提示</el-tag>
              </div>
              <el-button v-if="m.crisis" link type="danger" @click="goCrisis">查看危机求助资源</el-button>
              <div v-if="m.sources && m.sources.length" class="sources">
                <div class="sources-title">参考来源</div>
                <div v-for="s in m.sources" :key="`${m._id}-${s.articleId}`" class="source-card">
                  <div class="source-head">
                    <strong>{{ s.title }}</strong>
                    <el-tag size="small">{{ s.category }}</el-tag>
                    <el-tag size="small" type="info">v{{ s.version }}</el-tag>
                  </div>
                  <p><span class="source-label">常见表现：</span>{{ s.manifestations }}</p>
                  <p><span class="source-label">专业评估说明：</span>{{ s.assessmentGuide }}</p>
                  <p><span class="source-label">适用范围：</span>{{ s.applicability }}</p>
                  <p class="source-meta">
                    <a v-if="safeSource(s.sourceUrl)" :href="safeSource(s.sourceUrl)" target="_blank" rel="noopener noreferrer">{{ s.sourceName }}</a>
                    <span v-else>{{ s.sourceName }}</span>
                    · 审核：{{ s.reviewerName }}（{{ s.reviewedOn }}）
                  </p>
                </div>
              </div>
            </div>
          </div>
          <div v-if="knowledgeSending" class="msg assistant">
            <div class="bubble">正在查找已审核资料…</div>
          </div>
        </div>
        <div class="input-bar">
          <el-button :disabled="knowledgeSending || !knowledgeMessages.length" @click="clearKnowledge">清空问答</el-button>
          <el-input
            v-model="knowledgeInput"
            placeholder="例如：焦虑和普通紧张有什么区别？"
            @keyup.enter="onAsk"
          />
          <el-button type="primary" :loading="knowledgeSending" @click="onAsk">查询</el-button>
        </div>
        <p class="disclaimer">* 知识回答仅基于已审核资料，不构成诊断或治疗建议；如遇危机请前往「危机资源」页获取帮助。</p>
      </template>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { sendChat, getChatHistory, clearChatHistory, askKnowledge } from '@/api'

const router = useRouter()
const PAGE_SIZE = 20
let msgIdCounter = 0

const mode = ref('CHAT')
const messages = ref([])
const input = ref('')
const sending = ref(false)
const msgBox = ref(null)
const currentPage = ref(1)
const hasMore = ref(false)
const loadingMore = ref(false)
const loadingHistory = ref(true)
const oldestHistoryId = ref(null)

const knowledgeMessages = ref([])
const knowledgeInput = ref('')
const knowledgeSending = ref(false)
const knowledgeBox = ref(null)
const suggestions = [
  '焦虑和普通紧张有什么区别？',
  '专业人员怎样评估抑郁？',
  '常见的心理困扰有哪些表现？'
]

// 为每条消息添加唯一 ID，避免用数组索引作为 key
function withUniqueId(msg) {
  return { ...msg, _id: msg.id ? `server-${msg.id}` : `${msg.role}-${Date.now()}-${++msgIdCounter}` }
}

function withKnowledgeId(msg) {
  return { ...msg, _id: `knowledge-${Date.now()}-${++msgIdCounter}` }
}

function scrollBottom() {
  nextTick(() => {
    if (msgBox.value) {
      msgBox.value.scrollTop = msgBox.value.scrollHeight
    }
  })
}

function scrollKnowledgeBottom() {
  nextTick(() => {
    if (knowledgeBox.value) {
      knowledgeBox.value.scrollTop = knowledgeBox.value.scrollHeight
    }
  })
}

async function onSend() {
  const content = input.value.trim()
  if (!content || sending.value || loadingHistory.value) return
  const pending = withUniqueId({ role: 'USER', content })
  messages.value.push(pending)
  input.value = ''
  sending.value = true
  scrollBottom()
  try {
    const reply = await sendChat({ content })
    messages.value.push(withUniqueId({ role: 'ASSISTANT', content: reply }))
    scrollBottom()
  } catch (e) {
    // 发送失败时服务端没有保存这条消息：撤回乐观气泡并把内容放回输入框，避免页面显示未送达的内容。
    const index = messages.value.findIndex((message) => message._id === pending._id)
    if (index !== -1) messages.value.splice(index, 1)
    if (!input.value) input.value = content
  } finally {
    sending.value = false
  }
}

// 来源网址由管理员录入，只允许 http/https，避免 javascript: 链接在学生端执行脚本。
function safeSource(value) {
  try {
    const url = new URL(value)
    return ['http:', 'https:'].includes(url.protocol) && !url.username && !url.password ? url.href : null
  } catch {
    return null
  }
}

async function onAsk() {
  const content = knowledgeInput.value.trim()
  if (!content || knowledgeSending.value) return
  knowledgeMessages.value.push(withKnowledgeId({ role: 'USER', content }))
  knowledgeInput.value = ''
  knowledgeSending.value = true
  scrollKnowledgeBottom()
  try {
    const result = await askKnowledge(content)
    knowledgeMessages.value.push(withKnowledgeId({ role: 'ASSISTANT', ...result }))
    scrollKnowledgeBottom()
  } catch (e) {
    knowledgeMessages.value.push(withKnowledgeId({
      role: 'ASSISTANT',
      answer: '请求失败，请稍后重试；如遇紧急情况，请前往「危机资源」页获取帮助。',
      sources: [],
      crisis: false,
      insufficient: false,
      degraded: false
    }))
  } finally {
    knowledgeSending.value = false
  }
}

function askSuggestion(question) {
  knowledgeInput.value = question
  onAsk()
}

function clearKnowledge() {
  knowledgeMessages.value = []
  knowledgeInput.value = ''
}

function goCrisis() {
  router.push('/student/crisis')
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
  max-width: 860px;
  margin: 0 auto;
  height: calc(100vh - 140px);
}
.chat-card {
  height: 100%;
  display: flex;
  flex-direction: column;
}
.mode-bar {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 16px 0;
}
.mode-hint {
  color: #909399;
  font-size: 12px;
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
.knowledge-welcome p {
  margin-bottom: 16px;
  line-height: 1.7;
}
.suggestions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 8px;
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
.knowledge-answer {
  width: 100%;
  max-width: 100%;
}
.answer-text {
  white-space: pre-wrap;
}
.answer-flags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 10px;
}
.sources {
  margin-top: 14px;
}
.sources-title {
  font-size: 13px;
  font-weight: 600;
  color: #606266;
  margin-bottom: 8px;
}
.source-card {
  background: #fff;
  border: 1px solid #e4e7ed;
  border-radius: 8px;
  padding: 12px;
  margin-bottom: 10px;
}
.source-head {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 8px;
}
.source-card p {
  margin: 6px 0;
  font-size: 13px;
  line-height: 1.65;
  color: #606266;
  white-space: pre-wrap;
}
.source-label {
  color: #303133;
  font-weight: 500;
}
.source-meta {
  color: #909399 !important;
  font-size: 12px !important;
}
.source-meta a {
  color: #409eff;
  text-decoration: none;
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
