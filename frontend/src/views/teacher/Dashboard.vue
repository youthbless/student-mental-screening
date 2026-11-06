<template>
  <div class="dashboard">
    <h2>历史记录统计</h2>
    <el-alert class="scope-note" title="统计当前负责学生的历史记录。颜色饼图只计数已有旧版报告，不是新的独立数据；新报告不计入旧颜色。报告次数和量表各自按记录计数，不能作为确诊人数或患病率。" type="info" :closable="false" />
    <el-alert v-if="loadError" class="scope-note" title="统计加载失败，请重试。" type="error" :closable="false" />
    <el-button v-if="loadError" class="scope-note" :loading="loading" @click="loadDashboard">重新加载</el-button>
    <el-row :gutter="16" class="stats">
      <el-col :span="8">
        <el-card class="stat-card">
          <div class="stat-value" style="color: #409eff">{{ loading || loadError ? '—' : data.studentCount }}</div>
          <div class="stat-label">学生人数</div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card class="stat-card">
          <div class="stat-value" style="color: #67c23a">{{ loading || loadError ? '—' : data.assessmentCount }}</div>
          <div class="stat-label">历史报告记录数</div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card class="stat-card">
          <div class="stat-value" style="color: #f56c6c">{{ loading || loadError ? '—' : data.pendingRiskCount }}</div>
          <div class="stat-label">待审核预警</div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="charts">
      <el-col :span="12">
        <el-card>
          <div ref="pieRef" class="chart"></div>
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card>
          <div ref="barRef" class="chart"></div>
        </el-card>
      </el-col>
    </el-row>

    <el-row class="charts">
      <el-col :span="24">
        <el-card>
          <div ref="lineRef" class="chart"></div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import * as echarts from 'echarts'
import { getDashboard } from '@/api'

const data = ref({
  riskDistribution: [],
  scaleStats: [],
  trend: [],
  pendingRiskCount: 0,
  studentCount: 0,
  assessmentCount: 0
})
const pieRef = ref(null)
const barRef = ref(null)
const lineRef = ref(null)
const loading = ref(true), loadError = ref(false)
let charts = []
let loadSequence = 0

function scaleName(t) {
  return t === 'GAD7' ? 'GAD-7' : 'PHQ-9'
}

function renderCharts() {
  const pie = echarts.init(pieRef.value)
  pie.setOption({
    title: { text: '旧版颜色分布\n（旧报告记录）', left: 'center' },
    tooltip: { trigger: 'item' },
    color: ['#67c23a', '#e6a23c', '#f56c6c'],
    series: [
      {
        type: 'pie',
        radius: '58%',
        center: ['50%', '58%'],
        minShowLabelAngle: 1,
        data: data.value.riskDistribution.map((d) => ({ name: d.name, value: d.value })),
        label: { formatter: '{b}: {c}', position: 'inside', color: '#303133' }
      }
    ]
  })
  charts.push(pie)

  const bar = echarts.init(barRef.value)
  bar.setOption({
    title: { text: '量表平均分', left: 'center' },
    tooltip: { trigger: 'axis' },
    grid: { left: 50, right: 20, bottom: 30, top: 50 },
    xAxis: { type: 'category', data: data.value.scaleStats.map((d) => scaleName(d.scaleType)) },
    yAxis: { type: 'value' },
    series: [
      {
        name: '平均分',
        type: 'bar',
        barWidth: '40%',
        itemStyle: { color: '#409eff' },
        data: data.value.scaleStats.map((d) => Number(d.avgScore).toFixed(1))
      }
    ]
  })
  charts.push(bar)

  const line = echarts.init(lineRef.value)
  line.setOption({
    title: { text: '近 7 日评估趋势', left: 'center' },
    tooltip: { trigger: 'axis' },
    grid: { left: 50, right: 20, bottom: 30, top: 50 },
    xAxis: { type: 'category', data: data.value.trend.map((d) => d.date) },
    yAxis: { type: 'value', minInterval: 1 },
    series: [
      {
        name: '评估次数',
        type: 'line',
        smooth: true,
        itemStyle: { color: '#409eff' },
        areaStyle: { color: 'rgba(64,158,255,0.15)' },
        data: data.value.trend.map((d) => d.count)
      }
    ]
  })
  charts.push(line)
}

function resize() {
  charts.forEach((c) => c.resize())
}

async function loadDashboard() {
  const sequence = ++loadSequence
  loading.value = true; loadError.value = false
  charts.forEach((c) => c.dispose()); charts = []
  try {
    const result = await getDashboard()
    if (sequence !== loadSequence) return
    data.value = result
    renderCharts()
  } catch (e) {
    if (sequence === loadSequence) loadError.value = true
  } finally {
    if (sequence === loadSequence) loading.value = false
  }
}

onMounted(async () => {
  window.addEventListener('resize', resize)
  await loadDashboard()
})

onBeforeUnmount(() => {
  ++loadSequence
  window.removeEventListener('resize', resize)
  charts.forEach((c) => c.dispose())
})
</script>

<style scoped>
.stats {
  margin-bottom: 16px;
}
.scope-note { margin-bottom: 16px; }
.stat-card {
  text-align: center;
}
.stat-value {
  font-size: 32px;
  font-weight: 700;
}
.stat-label {
  color: #909399;
  margin-top: 6px;
}
.charts {
  margin-bottom: 16px;
}
.chart {
  height: 320px;
}
</style>
