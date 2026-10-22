<template>
  <div class="classes-page">
    <div class="heading"><h2>负责班级与学生</h2><p>查看当前负责的班级及学生名单。</p></div>
    <el-card shadow="never">
      <el-form :inline="true" @submit.prevent="loadClasses(1)">
        <el-form-item label="搜索班级"><el-input v-model="keyword" clearable maxlength="80" placeholder="班级名称" /></el-form-item>
        <el-form-item><el-button native-type="submit" :loading="loading">查询</el-button></el-form-item>
      </el-form>
      <el-alert v-if="loadError" title="班级列表加载失败，请重新查询。" type="error" :closable="false" />
      <el-table v-loading="loading" :data="classes" row-key="id" empty-text="暂无负责的班级，或没有符合条件的班级">
        <el-table-column prop="className" label="班级名称" min-width="200" />
        <el-table-column prop="studentCount" label="学生人数" width="120" />
        <el-table-column label="操作" width="130"><template #default="{ row }"><el-button link type="primary" @click="openMembers(row)">查看学生</el-button></template></el-table-column>
      </el-table>
      <el-pagination class="pagination" layout="total, prev, pager, next" :total="total" :page-size="10" :current-page="page" @current-change="loadClasses" />
    </el-card>

    <el-dialog v-model="membersVisible" :title="`${selectedClass?.className || ''} · 学生名单`" width="min(900px, 94vw)" :close-on-click-modal="false">
      <el-form :inline="true" @submit.prevent="loadMembers(1)">
        <el-form-item label="搜索学生"><el-input v-model="memberKeyword" placeholder="姓名或学号" maxlength="80" clearable /></el-form-item>
        <el-form-item><el-button native-type="submit" :loading="membersLoading">查询</el-button></el-form-item>
      </el-form>
      <el-alert v-if="membersError" title="名单加载失败或负责关系已变化，请关闭窗口后重新查询班级。" type="error" :closable="false" />
      <el-table v-loading="membersLoading" :data="members" row-key="id" empty-text="暂无符合条件的学生">
        <el-table-column prop="realName" label="姓名" min-width="130" />
        <el-table-column prop="studentNo" label="学号" min-width="170" />
        <el-table-column prop="className" label="班级" min-width="180" />
        <el-table-column label="账号状态" width="100"><template #default="{ row }"><el-tag :type="row.enabled ? 'success' : 'info'">{{ row.enabled ? '启用' : '停用' }}</el-tag></template></el-table-column>
      </el-table>
      <el-pagination class="pagination" layout="total, prev, pager, next" :total="memberTotal" :page-size="10" :current-page="memberPage" @current-change="loadMembers" />
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { getTeacherClasses, getTeacherStudents } from '@/api'

const classes = ref([]), total = ref(0), page = ref(1), keyword = ref('')
const loading = ref(false), loadError = ref(false)
const membersVisible = ref(false), selectedClass = ref(null), members = ref([])
const memberTotal = ref(0), memberPage = ref(1), memberKeyword = ref('')
const membersLoading = ref(false), membersError = ref(false)
let classSequence = 0, memberSequence = 0

async function loadClasses(nextPage = 1) {
  const sequence = ++classSequence
  ++memberSequence
  // 重新查询负责关系时清除旧名单，避免改派后仍显示上次取得的数据。
  membersVisible.value = false; members.value = []; memberTotal.value = 0
  selectedClass.value = null; classes.value = []; total.value = 0
  loading.value = true; loadError.value = false
  try {
    const data = await getTeacherClasses({ page: nextPage, size: 10, keyword: keyword.value || undefined })
    if (sequence !== classSequence) return
    classes.value = data.records; total.value = data.total; page.value = data.current
  } catch { if (sequence === classSequence) loadError.value = true }
  finally { if (sequence === classSequence) loading.value = false }
}
async function openMembers(group) {
  selectedClass.value = group; membersVisible.value = true
  memberKeyword.value = ''; memberPage.value = 1
  await loadMembers(1)
}
async function loadMembers(nextPage = 1) {
  const sequence = ++memberSequence, classId = selectedClass.value?.id
  if (!classId) return
  members.value = []; memberTotal.value = 0
  membersLoading.value = true; membersError.value = false
  try {
    const data = await getTeacherStudents(classId, { page: nextPage, size: 10, keyword: memberKeyword.value || undefined })
    if (sequence !== memberSequence || classId !== selectedClass.value?.id) return
    members.value = data.records; memberTotal.value = data.total; memberPage.value = data.current
  } catch { if (sequence === memberSequence) membersError.value = true }
  finally { if (sequence === memberSequence) membersLoading.value = false }
}
onMounted(() => loadClasses(1))
</script>

<style scoped>
.classes-page { max-width: 1440px; margin: 0 auto; }
.heading { margin-bottom: 20px; }
h2 { margin: 0 0 8px; color: #303133; }
p { margin: 0; color: #606266; }
.pagination { margin-top: 20px; justify-content: flex-end; }
</style>
