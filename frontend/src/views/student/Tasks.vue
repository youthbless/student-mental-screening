<template>
  <el-card>
    <div class="toolbar"><h2>我的筛查任务</h2><el-button :loading="loading" @click="loadTasks(page)">刷新</el-button></div>
    <el-alert title="筛查由教师发布，请在截止前完成两份量表。已提交的量表不能重做，任务截止后仍可查看已有报告。" type="info" :closable="false" />
    <el-alert v-if="loadError" title="任务加载失败，请刷新重试。" type="error" :closable="false" />
    <el-table :data="tasks" v-loading="loading" :empty-text="loadError ? '任务暂时不可用' : '暂无分配给你的任务，请等待教师发布'">
      <el-table-column prop="title" label="任务名称" min-width="160" />
      <el-table-column prop="className" label="发布班级" min-width="120" />
      <el-table-column prop="deadline" label="截止时间（北京时间）" width="190" />
      <el-table-column label="完成状态" width="140"><template #default="{row}">{{ row.submittedCount === 2 ? '已完成' : `已完成 ${row.submittedCount} / 2 份` }}</template></el-table-column>
      <el-table-column label="任务状态" width="100"><template #default="{row}"><el-tag :type="row.closed?'info':'success'">{{ row.closed?'已截止':'进行中' }}</el-tag></template></el-table-column>
      <el-table-column label="操作" width="250">
        <template #default="{row}">
          <el-button v-if="!row.closed && row.submittedCount < 2" type="primary" link @click="startTask(row)">{{ row.submittedCount ? '继续作答' : '开始作答' }}</el-button>
          <el-button v-if="row.submittedCount" type="primary" link @click="router.push(`/student/report?batchId=${row.batchId}`)">查看我的报告</el-button>
          <span v-if="row.closed && !row.submittedCount" class="closed">未作答，已截止</span>
          <el-button type="primary" link @click="router.push(`/student/tasks/${row.id}/scale`)">补充信息与授权</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-pagination v-if="!loading && !loadError" v-model:current-page="page" :page-size="10" :total="total" layout="total, prev, pager, next" @current-change="loadTasks" />
  </el-card>
</template>

<script setup>
import { ref, onMounted, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { getStudentTasks } from '@/api'
const router=useRouter()
const tasks=ref([]), page=ref(1), total=ref(0), loading=ref(false), loadError=ref(false)
let seq=0
async function loadTasks(target=1) {
  const current=++seq; loading.value=true; tasks.value=[]; total.value=0; loadError.value=false
  try {
    const result=await getStudentTasks({page:target,size:10})
    if (current!==seq) return
    tasks.value=result.records; page.value=result.current; total.value=result.total
  } catch { if (current===seq) loadError.value=true }
  finally { if (current===seq) loading.value=false }
}
function startTask(task) {
  if (!task.closed && task.submittedCount<2) router.push(`/student/tasks/${task.id}/scale`)
}
onMounted(()=>loadTasks(1))
onBeforeUnmount(()=>{ seq++ })
</script>

<style scoped>
.toolbar { display:flex; align-items:center; justify-content:space-between; }
h2 { margin:0 0 16px; font-size:20px; }
.el-table { margin-top:16px; }
.el-pagination { margin-top:20px; }
</style>
