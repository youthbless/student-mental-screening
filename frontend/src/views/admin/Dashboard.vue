<template>
  <div class="dashboard">
    <el-row :gutter="16" class="stats">
      <el-col :span="8">
        <el-card class="stat-card">
          <div class="stat-value" style="color: #409eff">{{ data.studentCount }}</div>
          <div class="stat-label">学生人数</div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card class="stat-card">
          <div class="stat-value" style="color: #67c23a">{{ data.assessmentCount }}</div>
          <div class="stat-label">评估次数</div>
        </el-card>
      </el-col>
      <el-col :span="8">
        <el-card class="stat-card">
          <div class="stat-value" style="color: #f56c6c">{{ data.pendingRiskCount }}</div>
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
let charts = []

function scaleName(t) {
  return t === 'GAD7' ? 'GAD-7' : 'PHQ-9'
}

function renderCharts() {
  const pie = echarts.init(pieRef.value)
  pie.setOption({
    title: { text: '风险等级分布', left: 'center' },
    tooltip: { trigger: 'item' },
    color: ['#67c23a', '#e6a23c', '#f56c6c'],
    series: [
      {
        type: 'pie',
        radius: '62%',
        data: data.value.riskDistribution.map((d) => ({ name: d.name, value: d.value })),
        label: { formatter: '{b}: {c}' }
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

onMounted(async () => {
  try {
    data.value = await getDashboard()
    renderCharts()
  } catch (e) {
    // 拦截器已提示
  }
  window.addEventListener('resize', resize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', resize)
  charts.forEach((c) => c.dispose())
})
</script>

<style scoped>
.stats {
  margin-bottom: 16px;
}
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
