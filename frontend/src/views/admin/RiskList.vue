<template>
  <div>
    <el-card>
      <div class="head">
        <el-radio-group v-model="status" @change="load">
          <el-radio-button value="">全部</el-radio-button>
          <el-radio-button value="PENDING">待审核</el-radio-button>
          <el-radio-button value="REVIEWED">已审核</el-radio-button>
        </el-radio-group>
        <el-button :icon="Refresh" circle @click="load" />
      </div>

      <el-table :data="list" v-loading="loading" stripe>
        <el-table-column prop="realName" label="学生(脱敏)" width="120" />
        <el-table-column prop="studentNo" label="学号" width="130" />
        <el-table-column label="风险等级" width="110">
          <template #default="{ row }">
            <el-tag :type="row.level === 'RED' ? 'danger' : 'warning'" effect="dark">
              {{ row.level === 'RED' ? '高风险' : '中风险' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="reason" label="触发原因" min-width="240" show-overflow-tooltip />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 'PENDING' ? 'danger' : 'success'">
              {{ row.status === 'PENDING' ? '待审核' : '已审核' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="触发时间" width="170" />
        <el-table-column prop="reviewRemark" label="审核备注" min-width="140" show-overflow-tooltip />
        <el-table-column label="操作" width="110" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 'PENDING'"
              type="primary"
              size="small"
              @click="openReview(row)"
            >
              人工审核
            </el-button>
            <span v-else class="reviewed">已处理</span>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="dialogVisible" title="人工审核" width="440px">
      <p class="dialog-tip">确认已对该学生的预警进行人工跟进与处置。</p>
      <el-input
        v-model="reviewRemark"
        type="textarea"
        :rows="3"
        placeholder="填写审核 / 跟进备注（可选）"
      />
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="onConfirm">确认审核</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import { getRiskList, reviewRisk } from '@/api'

const list = ref([])
const status = ref('')
const loading = ref(false)
const dialogVisible = ref(false)
const reviewRemark = ref('')
const submitting = ref(false)
let currentId = null

async function load() {
  loading.value = true
  try {
    list.value = await getRiskList(status.value)
  } catch (e) {
    // 拦截器已提示
  } finally {
    loading.value = false
  }
}

function openReview(row) {
  currentId = row.id
  reviewRemark.value = ''
  dialogVisible.value = true
}

async function onConfirm() {
  submitting.value = true
  try {
    await reviewRisk(currentId, { reviewRemark: reviewRemark.value })
    ElMessage.success('已标记为已审核')
    dialogVisible.value = false
    load()
  } catch (e) {
    // 拦截器已提示
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}
.reviewed {
  color: #c0c4cc;
  font-size: 13px;
}
.dialog-tip {
  margin-bottom: 12px;
  color: #606266;
}
</style>
