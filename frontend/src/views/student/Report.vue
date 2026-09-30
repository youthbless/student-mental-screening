<template>
  <div class="report-page" v-loading="loading">
    <el-empty
      v-if="!loading && !latest"
      description="暂无评估报告，请先完成量表筛查"
    />

    <el-card v-if="latest" class="latest">
      <div class="head">
        <h3>最新评估报告</h3>
        <el-tag :type="levelType(latest.riskLevel)" size="large" effect="dark">
          {{ levelText(latest.riskLevel) }}
        </el-tag>
      </div>
      <el-descriptions :column="2" border class="desc">
        <el-descriptions-item label="量表类型">{{ scaleName(latest.scaleType) }}</el-descriptions-item>
        <el-descriptions-item label="总分">{{ latest.totalScore }}</el-descriptions-item>
        <el-descriptions-item label="严重程度">{{ severityText(latest.severity) }}</el-descriptions-item>
        <el-descriptions-item label="评估时间">{{ latest.createdAt }}</el-descriptions-item>
      </el-descriptions>

      <div class="section">
        <div class="section-title">AI 摘要</div>
        <p class="text">{{ latest.aiSummary }}</p>
      </div>
      <div class="section">
        <div class="section-title">建议</div>
        <p class="text">{{ latest.aiSuggestion }}</p>
      </div>
    </el-card>

    <el-card v-if="list.length" class="history">
      <h4>历史记录</h4>
      <el-table :data="list" stripe>
        <el-table-column prop="scaleType" label="量表" width="120">
          <template #default="{ row }">{{ scaleName(row.scaleType) }}</template>
        </el-table-column>
        <el-table-column prop="totalScore" label="总分" width="90" />
        <el-table-column label="风险等级" width="130">
          <template #default="{ row }">
            <el-tag :type="levelType(row.riskLevel)">{{ levelText(row.riskLevel) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="时间" />
      </el-table>
    </el-card>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getAssessments, getLatestAssessment } from '@/api'

const list = ref([])
const latest = ref(null)
const loading = ref(true)

const LEVEL_TEXT = { GREEN: '低风险', YELLOW: '中风险', RED: '高风险' }
const LEVEL_TYPE = { GREEN: 'success', YELLOW: 'warning', RED: 'danger' }
const SEVERITY_TEXT = {
  NONE: '无', MILD: '轻度', MODERATE: '中度', MODERATELY_SEVERE: '中重度', SEVERE: '重度'
}

function levelText(l) {
  return LEVEL_TEXT[l] || l
}
function levelType(l) {
  return LEVEL_TYPE[l] || 'info'
}
function severityText(s) {
  return SEVERITY_TEXT[s] || s
}
function scaleName(t) {
  return t === 'GAD7' ? 'GAD-7' : 'PHQ-9'
}

onMounted(async () => {
  loading.value = true
  // 使用 Promise.allSettled 避免串联请求单点失败
  const [listRes, latestRes] = await Promise.allSettled([
    getAssessments(),
    getLatestAssessment()
  ])
  if (listRes.status === 'fulfilled') list.value = listRes.value
  if (latestRes.status === 'fulfilled') latest.value = latestRes.value
  loading.value = false
})
</script>

<style scoped>
.report-page {
  max-width: 860px;
  margin: 0 auto;
}
.latest {
  margin-bottom: 16px;
}
.head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}
.desc {
  margin-bottom: 16px;
}
.section {
  margin-top: 16px;
}
.section-title {
  font-weight: 600;
  color: #303133;
  margin-bottom: 8px;
}
.text {
  line-height: 1.8;
  color: #555;
}
.history h4 {
  margin-bottom: 12px;
}
</style>
