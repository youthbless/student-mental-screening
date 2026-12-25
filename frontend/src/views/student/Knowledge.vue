<template>
  <div class="knowledge-page">
    <el-card v-if="consentAgreed" class="section">
      <h2>知识问答</h2>
      <div class="messages" ref="knowledgeBox">
        <div v-if="!knowledgeMessages.length && !knowledgeSending" class="welcome">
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
    </el-card>
    <el-alert v-else-if="consentAgreed === false" class="section" type="info" :closable="false">
      <router-link to="/student/consent">签署知情同意</router-link>后可以提问；以下已审核知识可直接浏览。
    </el-alert>

    <el-card class="section">
      <h2>已审核知识</h2>
      <el-form class="search" @submit.prevent="loadEntries">
        <el-input v-model="keyword" aria-label="知识关键词" placeholder="输入关键词" maxlength="80" clearable />
        <el-button type="primary" native-type="submit" :loading="loading">搜索</el-button>
      </el-form>
      <div v-loading="loading">
        <el-alert v-if="failed" type="error" :closable="false" title="知识条目加载失败，请重新搜索。" />
        <el-empty v-else-if="!loading && !entries.length" description="未找到已审核知识" />
        <el-collapse v-else>
          <el-collapse-item v-for="entry in entries" :key="entry.articleId" :name="entry.articleId" :title="entry.title">
            <p>常见表现：{{ entry.manifestations }}</p>
            <p>专业评估说明：{{ entry.assessmentGuide }}</p>
            <p>适用范围：{{ entry.applicability }}</p>
            <p class="source-meta">
              来源：<a v-if="safeSource(entry.sourceUrl)" :href="safeSource(entry.sourceUrl)" target="_blank" rel="noopener noreferrer">{{ entry.sourceName }}</a><span v-else>{{ entry.sourceName }}</span>
              · 审核：{{ entry.reviewerName }}（{{ entry.reviewedOn }}）
            </p>
          </el-collapse-item>
        </el-collapse>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, ref, nextTick } from 'vue'
import { useRouter } from 'vue-router'
import { searchKnowledge, askKnowledge, getConsent } from '@/api'
import { safeSource } from '@/utils/sourceUrl'

const router = useRouter()

const keyword = ref('')
const entries = ref([])
const loading = ref(false)
const failed = ref(false)
let request = 0
async function loadEntries() {
  // 以最后一次搜索为准：较早关键词的结果迟到时不覆盖当前输入对应的结果。
  const current = ++request
  loading.value = true
  failed.value = false
  entries.value = []
  try {
    const result = await searchKnowledge(keyword.value.trim(), 50)
    if (current === request) entries.value = result
  } catch {
    if (current === request) failed.value = true
  } finally {
    if (current === request) loading.value = false
  }
}

// 提问会调用模型，须先签署知情同意；条目浏览不受此限制。读取不到同意状态时不显示提问区。
const consentAgreed = ref(null)
async function loadConsent() {
  try {
    consentAgreed.value = !!(await getConsent()).agreed
  } catch {
    // 拦截器已提示；保持不显示提问区。
  }
}

const knowledgeMessages = ref([])
const knowledgeInput = ref('')
const knowledgeSending = ref(false)
const knowledgeBox = ref(null)
let msgIdCounter = 0
const suggestions = [
  '焦虑和普通紧张有什么区别？',
  '专业人员怎样评估抑郁？',
  '常见的心理困扰有哪些表现？'
]

function withKnowledgeId(msg) {
  return { ...msg, _id: `knowledge-${Date.now()}-${++msgIdCounter}` }
}

function scrollKnowledgeBottom() {
  nextTick(() => {
    if (knowledgeBox.value) {
      knowledgeBox.value.scrollTop = knowledgeBox.value.scrollHeight
    }
  })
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
    if (e.businessCode === 1001) {
      consentAgreed.value = false
      clearKnowledge()
      return
    }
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

onMounted(() => {
  loadEntries()
  loadConsent()
})
</script>

<style scoped>
.knowledge-page {
  max-width: 860px;
  margin: 0 auto;
}
.section {
  margin-bottom: 16px;
}
h2 {
  margin: 0 0 16px;
  font-size: 20px;
}
.search {
  display: flex;
  gap: 8px;
  max-width: 440px;
  margin-bottom: 16px;
}
p {
  white-space: pre-wrap;
}
.messages {
  max-height: 360px;
  overflow-y: auto;
  padding: 12px 16px;
  margin-bottom: 12px;
  background: #fafafa;
  border-radius: 8px;
}
.welcome {
  text-align: center;
  color: #909399;
  padding: 24px 12px;
  font-size: 14px;
}
.welcome p {
  margin-bottom: 16px;
  line-height: 1.7;
}
.suggestions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 8px;
}
.msg {
  display: flex;
  margin-bottom: 12px;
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
}
.disclaimer {
  font-size: 12px;
  color: #c0c4cc;
  text-align: center;
  margin-top: 12px;
}
</style>
