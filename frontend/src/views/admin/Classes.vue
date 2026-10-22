<template>
  <div class="classes-page">
    <div class="heading">
      <div><h2>班级与师生关系</h2><p>每班一名负责教师，每名学生最多归属一个班级。</p></div>
      <el-button type="primary" :disabled="busy" @click="openClass()">创建班级</el-button>
    </div>
    <el-card shadow="never">
      <el-form :inline="true" @submit.prevent="loadClasses(1)">
        <el-form-item label="搜索班级"><el-input v-model="keyword" clearable maxlength="80" placeholder="班级名称或负责教师" /></el-form-item>
        <el-form-item><el-button native-type="submit" :loading="loading">查询</el-button></el-form-item>
      </el-form>
      <el-alert v-if="loadError" type="error" title="班级列表加载失败，请重新查询。当前可能仍是上次加载的结果。" :closable="false" />
      <el-table v-loading="loading" :data="classes" row-key="id" empty-text="暂无班级，请先创建班级并分配负责教师">
        <el-table-column prop="className" label="班级名称" min-width="180" />
        <el-table-column label="负责教师" min-width="170"><template #default="{ row }">{{ row.teacherName || row.teacherUsername }}（{{ row.teacherUsername }}）<el-tag v-if="!row.teacherEnabled" type="danger" size="small">账号停用</el-tag></template></el-table-column>
        <el-table-column prop="studentCount" label="学生人数" width="100" />
        <el-table-column prop="updatedAt" label="更新时间" min-width="170" />
        <el-table-column label="操作" min-width="250" fixed="right"><template #default="{ row }">
          <el-button link type="primary" :disabled="busy" @click="openClass(row)">编辑班级</el-button>
          <el-button link type="primary" :disabled="busy" @click="openMembers(row)">管理学生</el-button>
          <el-button link type="danger" :disabled="busy || row.studentCount > 0" @click="removeClass(row)">删除空班</el-button>
        </template></el-table-column>
      </el-table>
      <el-pagination class="pagination" layout="total, prev, pager, next" :total="total" :page-size="10" :current-page="page" @current-change="loadClasses" />
    </el-card>

    <el-dialog v-model="classVisible" :title="editingId ? '编辑班级' : '创建班级'" width="480px" :close-on-click-modal="false" :show-close="!busy" :close-on-press-escape="!busy">
      <el-form ref="classRef" :model="classForm" :rules="classRules" label-position="top" @submit.prevent="saveClass">
        <el-form-item label="班级名称" prop="className"><el-input v-model.trim="classForm.className" maxlength="80" placeholder="例如：2026级计算机1班" /></el-form-item>
        <el-form-item label="负责教师" prop="teacherId">
          <el-select v-model="classForm.teacherId" filterable remote :remote-method="searchTeachers" :loading="teacherLoading" placeholder="输入教师姓名或用户名搜索" style="width:100%" no-data-text="没有可分配的教师账号">
            <el-option v-for="teacher in teachers" :key="teacher.id" :value="teacher.id" :label="teacherLabel(teacher)" />
          </el-select>
        </el-form-item>
      </el-form>
      <p class="hint">仅可选择启用的教师账号。如没有教师，请先在账号管理中创建并启用。</p>
      <template #footer><el-button :disabled="busy" @click="classVisible = false">取消</el-button><el-button type="primary" :loading="busy" @click="saveClass">保存</el-button></template>
    </el-dialog>

    <el-dialog v-model="membersVisible" :title="`${selectedClass?.className || ''} · 管理学生`" width="960px" :close-on-click-modal="false" :show-close="!busy" :close-on-press-escape="!busy">
      <div class="member-tools">
        <el-form :inline="true" @submit.prevent="loadMembers(1)"><el-form-item><el-input v-model="memberKeyword" aria-label="搜索本班学生" placeholder="姓名、用户名或学号" maxlength="80" clearable /></el-form-item><el-form-item><el-button native-type="submit" :loading="membersLoading">查询</el-button></el-form-item></el-form>
        <el-button type="primary" :disabled="busy" @click="openCandidates">添加或移入学生</el-button>
      </div>
      <el-alert v-if="membersError" type="error" title="学生名单加载失败，请重新查询。" :closable="false" />
      <el-table v-loading="membersLoading" :data="members" row-key="id" empty-text="本班暂无符合条件的学生">
        <el-table-column prop="realName" label="姓名" min-width="120" /><el-table-column prop="username" label="用户名" min-width="130" /><el-table-column prop="studentNo" label="学号" min-width="150" />
        <el-table-column label="账号状态" width="100"><template #default="{ row }"><el-tag :type="row.enabled ? 'success' : 'info'">{{ row.enabled ? '启用' : '停用' }}</el-tag></template></el-table-column>
        <el-table-column label="操作" width="100"><template #default="{ row }"><el-button link type="danger" :disabled="busy" @click="removeStudent(row)">移出班级</el-button></template></el-table-column>
      </el-table>
      <el-pagination class="pagination" layout="total, prev, pager, next" :total="memberTotal" :current-page="memberPage" :page-size="10" @current-change="loadMembers" />
      <p class="hint">停用学生仍保留归属。移出班级只解除当前关系，保留账号及历史数据。</p>
    </el-dialog>

    <el-dialog v-model="candidatesVisible" title="添加或移入学生" width="920px" append-to-body :close-on-click-modal="false" :show-close="!busy" :close-on-press-escape="!busy">
      <p class="hint">目标班级：{{ selectedClass?.className }}。仅显示启用的学生账号；已有班级的学生可确认后移入。</p>
      <el-form :inline="true" @submit.prevent="loadCandidates(1)"><el-form-item><el-input v-model="candidateKeyword" aria-label="搜索可分配学生" placeholder="姓名、用户名或学号" maxlength="80" clearable /></el-form-item><el-form-item><el-button native-type="submit" :loading="candidatesLoading">查询</el-button></el-form-item></el-form>
      <el-alert v-if="candidatesError" type="error" title="可分配学生加载失败，请重新查询。" :closable="false" />
      <el-table v-loading="candidatesLoading" :data="candidates" row-key="id" empty-text="暂无可分配的学生账号">
        <el-table-column prop="realName" label="姓名" min-width="120" /><el-table-column prop="username" label="用户名" min-width="130" /><el-table-column prop="studentNo" label="学号" min-width="140" />
        <el-table-column label="当前班级" min-width="150"><template #default="{ row }">{{ row.className || '未分班' }}</template></el-table-column>
        <el-table-column label="操作" width="120"><template #default="{ row }"><el-button link type="primary" :disabled="busy || row.classId === selectedClass?.id" @click="assignStudent(row)">{{ row.classId === selectedClass?.id ? '已在本班' : row.classId ? '移入本班' : '加入本班' }}</el-button></template></el-table-column>
      </el-table>
      <el-pagination class="pagination" layout="total, prev, pager, next" :total="candidateTotal" :current-page="candidatePage" :page-size="10" @current-change="loadCandidates" />
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getAdminClasses, createAdminClass, updateAdminClass, deleteAdminClass, getAdminUsers,
  getClassStudents, getClassCandidates, assignClassStudent, removeClassStudent } from '@/api'

const classes = ref([]), total = ref(0), page = ref(1), keyword = ref('')
const loading = ref(false), loadError = ref(false), busy = ref(false)
const classVisible = ref(false), classRef = ref(), editingId = ref(null)
const classForm = reactive({ className: '', teacherId: null })
const classRules = { className: [{ required: true, message: '请输入班级名称', trigger: 'blur' }], teacherId: [{ required: true, message: '请选择负责教师', trigger: 'change' }] }
const teachers = ref([]), teacherLoading = ref(false)
const teacherLabel = (teacher) => `${teacher.realName || teacher.username}（${teacher.username}）`
let selectedTeacher = null
const membersVisible = ref(false), selectedClass = ref(null), members = ref([])
const memberTotal = ref(0), memberPage = ref(1), memberKeyword = ref(''), membersLoading = ref(false), membersError = ref(false)
const candidatesVisible = ref(false), candidates = ref([]), candidateTotal = ref(0), candidatePage = ref(1)
const candidateKeyword = ref(''), candidatesLoading = ref(false), candidatesError = ref(false)
let classSequence = 0, teacherSequence = 0, memberSequence = 0, candidateSequence = 0

async function loadClasses(nextPage = 1) {
  const sequence = ++classSequence
  loading.value = true; loadError.value = false
  try {
    const data = await getAdminClasses({ page: nextPage, size: 10, keyword: keyword.value || undefined })
    if (sequence !== classSequence) return
    classes.value = data.records; total.value = data.total; page.value = data.current
  } catch { if (sequence === classSequence) loadError.value = true }
  finally { if (sequence === classSequence) loading.value = false }
}
async function searchTeachers(term = '') {
  const sequence = ++teacherSequence
  if (term.length > 50) {
    teacherLoading.value = false
    ElMessage.warning('教师搜索词最多 50 个字符，请缩短后重试')
    return
  }
  teacherLoading.value = true
  try {
    const data = await getAdminUsers({ page: 1, size: 20, role: 'COUNSELOR', enabled: true, keyword: term || undefined })
    if (sequence !== teacherSequence) return
    const options = data.records
    teachers.value = selectedTeacher && !options.some((item) => item.id === selectedTeacher.id) ? [selectedTeacher, ...options] : options
  } catch { /* 请求拦截器已提示，保留已显示的教师选项。 */ }
  finally { if (sequence === teacherSequence) teacherLoading.value = false }
}
function openClass(group) {
  editingId.value = group?.id ?? null
  Object.assign(classForm, { className: group?.className || '', teacherId: group?.teacherId ?? null })
  selectedTeacher = group ? { id: group.teacherId, realName: group.teacherName, username: group.teacherUsername } : null
  teachers.value = selectedTeacher ? [selectedTeacher] : []
  classRef.value?.clearValidate()
  classVisible.value = true
  return searchTeachers()
}
async function saveClass() {
  if (busy.value) return
  try { if (!await classRef.value?.validate() || busy.value) return } catch { return }
  busy.value = true
  try {
    if (editingId.value) await updateAdminClass(editingId.value, { ...classForm })
    else await createAdminClass({ ...classForm })
    classVisible.value = false
    ElMessage.success(editingId.value ? '班级已更新' : '班级已创建')
    await loadClasses(editingId.value ? page.value : 1)
  } catch { /* 保留表单和输入。 */ }
  finally { busy.value = false }
}
async function openMembers(group) {
  selectedClass.value = group; membersVisible.value = true
  members.value = []; memberTotal.value = 0; memberKeyword.value = ''
  await loadMembers(1)
}
async function loadMembers(nextPage = 1) {
  const sequence = ++memberSequence, classId = selectedClass.value?.id
  if (!classId) return
  membersLoading.value = true; membersError.value = false
  try {
    const data = await getClassStudents(classId, { page: nextPage, size: 10, keyword: memberKeyword.value || undefined })
    if (sequence !== memberSequence || classId !== selectedClass.value?.id) return
    members.value = data.records; memberTotal.value = data.total; memberPage.value = data.current
  } catch { if (sequence === memberSequence) membersError.value = true }
  finally { if (sequence === memberSequence) membersLoading.value = false }
}
async function openCandidates() {
  candidatesVisible.value = true; candidateKeyword.value = ''; candidates.value = []; candidateTotal.value = 0
  await loadCandidates(1)
}
async function loadCandidates(nextPage = 1) {
  const sequence = ++candidateSequence
  candidatesLoading.value = true; candidatesError.value = false
  try {
    const data = await getClassCandidates({ page: nextPage, size: 10, keyword: candidateKeyword.value || undefined })
    if (sequence !== candidateSequence) return
    candidates.value = data.records; candidateTotal.value = data.total; candidatePage.value = data.current
  } catch { if (sequence === candidateSequence) candidatesError.value = true }
  finally { if (sequence === candidateSequence) candidatesLoading.value = false }
}
async function refreshRelations() {
  await loadMembers(memberPage.value)
  if (!membersError.value && members.value.length === 0 && memberPage.value > 1) await loadMembers(memberPage.value - 1)
  await loadClasses(page.value)
}
async function assignStudent(student) {
  if (busy.value || student.classId === selectedClass.value?.id) return
  busy.value = true
  try {
    if (student.classId) await ElMessageBox.confirm(`将“${student.realName || student.username}”从“${student.className}”移入“${selectedClass.value.className}”？`, '确认学生移班', { type: 'warning', confirmButtonText: '确认移入', cancelButtonText: '取消' })
    await assignClassStudent(selectedClass.value.id, student.id, student.classId ?? null)
    ElMessage.success(student.classId ? '学生已移入本班' : '学生已加入本班')
    await refreshRelations(); await loadCandidates(candidatePage.value)
  } catch { /* 用户取消或归属冲突时保留当前列表，由拦截器提示刷新。 */ }
  finally { busy.value = false }
}
async function removeStudent(student) {
  if (busy.value) return
  busy.value = true
  try {
    await ElMessageBox.confirm(`将“${student.realName || student.username}”移出本班？账号及历史数据会保留。`, '确认移出班级', { type: 'warning', confirmButtonText: '确认移出', cancelButtonText: '取消' })
    await removeClassStudent(selectedClass.value.id, student.id)
    ElMessage.success('学生已移出班级'); await refreshRelations()
  } catch { /* 不提前改变本地归属或人数。 */ }
  finally { busy.value = false }
}
async function removeClass(group) {
  if (busy.value || group.studentCount > 0) return
  busy.value = true
  try {
    await ElMessageBox.confirm(`删除空班级“${group.className}”？该操作无法撤销。`, '确认删除空班级', { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' })
    await deleteAdminClass(group.id)
    ElMessage.success('空班级已删除'); await loadClasses(page.value)
    if (!loadError.value && classes.value.length === 0 && page.value > 1) await loadClasses(page.value - 1)
  } catch { /* 取消或服务端校验失败时保留班级。 */ }
  finally { busy.value = false }
}
onMounted(() => loadClasses(1))
</script>

<style scoped>
.classes-page { max-width: 1440px; margin: 0 auto; }
.heading, .member-tools { display: flex; align-items: center; justify-content: space-between; gap: 16px; margin-bottom: 20px; }
h2 { margin: 0 0 8px; font-size: 22px; color: #303133; }
p { margin: 0; color: #606266; line-height: 1.7; }
.hint { color: #606266; font-size: 13px; margin: 16px 0; line-height: 1.8; }
.pagination { margin-top: 20px; justify-content: flex-end; }
.member-tools :deep(.el-form-item) { margin-bottom: 0; }
</style>
