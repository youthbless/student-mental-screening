<template>
  <div class="audit-page">
    <div class="heading"><h2>操作日志</h2><p>只读查询账号、班级关系、知识和资源维护，以及登录、注册、退出记录。</p></div>
    <el-card shadow="never">
      <el-form :inline="true" label-position="top" @submit.prevent="loadLogs(1)">
        <el-form-item label="操作人姓名或用户名"><el-input v-model="filters.operatorKeyword" clearable maxlength="50" placeholder="按当前账号资料搜索" /></el-form-item>
        <el-form-item label="操作人账号 ID"><el-input v-model="filters.operatorId" clearable maxlength="19" placeholder="精确 ID，含已不存在账号" style="width:210px" /></el-form-item>
        <el-form-item label="操作类型"><el-select v-model="filters.action" clearable placeholder="全部类型" style="width:190px" :loading="actionsLoading"><el-option v-for="action in actions" :key="action" :label="action" :value="action" /></el-select></el-form-item>
        <el-form-item label="开始日期"><el-date-picker v-model="filters.startDate" type="date" value-format="YYYY-MM-DD" placeholder="不限" style="width:160px" /></el-form-item>
        <el-form-item label="结束日期"><el-date-picker v-model="filters.endDate" type="date" value-format="YYYY-MM-DD" placeholder="不限，含当天" style="width:160px" /></el-form-item>
        <el-form-item label=" "><el-button type="primary" native-type="submit" :loading="loading">查询</el-button><el-button @click="resetFilters">重置</el-button></el-form-item>
      </el-form>
      <el-alert v-if="actionsError" type="warning" title="操作类型加载失败，仍可查询全部记录。" :closable="false"><template #default><el-button link type="primary" @click="loadActions">重试类型</el-button></template></el-alert>
      <el-alert v-if="queryError" type="error" :title="queryError" :closable="false" />
      <p class="hint">姓名和用户名是当前账号资料，不是历史快照；未记录的身份不补认。日期按服务器所在时区的整天筛选，包含起止两天。旧详情与 IP 不在本页公开。</p>
      <el-table v-loading="loading" :data="logs" row-key="id" empty-text="没有符合条件的日志">
        <el-table-column prop="id" label="日志 ID" width="100" />
        <el-table-column label="操作人" min-width="220"><template #default="{row}"><span>{{ operatorText(row) }}</span><p v-if="row.userId!=null" class="secondary">账号 ID：{{ row.userId }}</p></template></el-table-column>
        <el-table-column prop="action" label="操作类型" min-width="160" />
        <el-table-column label="记录时间" min-width="175"><template #default="{row}">{{ row.createdAt || '时间未记录' }}</template></el-table-column>
        <el-table-column label="安全摘要" min-width="270"><template #default="{row}">{{ summaryText(row) }}</template></el-table-column>
      </el-table>
      <el-pagination v-if="!loading && !queryError" class="pagination" layout="total, prev, pager, next" :total="total" :current-page="page" :page-size="10" @current-change="loadLogs" />
      <p class="hint">仅展示已纳入范围的记录，不包含教师任务、预警或未知动作；旧认证日志不据此推断当时认证结果。新日志可能改变后续分页位置，重新查询从第一页开始。</p>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, onBeforeUnmount, reactive, ref } from 'vue'
import { getAdminAuditLogs, getAdminAuditActions } from '@/api'

const logs=ref([]),total=ref(0),page=ref(1),loading=ref(false),queryError=ref('')
const actions=ref([]),actionsLoading=ref(false),actionsError=ref(false)
const filters=reactive({operatorKeyword:'',operatorId:'',action:'',startDate:'',endDate:''})
let sequence=0,actionSequence=0,alive=true
function operatorText(row) {
  if(row.userId==null)return '操作者未记录'
  if(!row.operatorExists)return '账号已不存在'
  return row.operatorRealName ? `${row.operatorRealName}（${row.operatorUsername}）` : row.operatorUsername || '账号名称未记录'
}
function summaryText(row) {
  if(row.targetType==='AUTH')return '认证记录；不提供参数或认证结果详情'
  if(!row.targetId)return '目标信息未提供（旧格式或未记录）'
  const type={ACCOUNT:'账号',CLASS:'班级',KNOWLEDGE:'知识',RESOURCE:'资源'}[row.targetType]||'目标'
  const parts=[`${type} ID：${row.targetId}`]
  if(row.targetType==='KNOWLEDGE'&&row.contentVersion!=null)parts.push(`内容版本：${row.contentVersion}`)
  if(row.targetType==='RESOURCE'&&row.revision!=null)parts.push(`修订号：${row.revision}`)
  if(row.enabled!=null)parts.push(row.enabled?'启用':'停用')
  return parts.join('；')
}
async function loadActions() {
  const current=++actionSequence;actionsLoading.value=true;actionsError.value=false
  try{const data=await getAdminAuditActions();if(alive&&current===actionSequence)actions.value=data}
  catch{if(alive&&current===actionSequence){actions.value=[];actionsError.value=true}}
  finally{if(alive&&current===actionSequence)actionsLoading.value=false}
}
async function loadLogs(nextPage=1) {
  const current=++sequence;loading.value=true;logs.value=[];total.value=0;queryError.value=''
  const id=filters.operatorId.trim()
  if(id && (!/^[1-9]\d{0,18}$/.test(id) || BigInt(id)>9223372036854775807n)){queryError.value='操作人账号 ID 须为有效正整数';loading.value=false;return}
  if(filters.startDate&&filters.endDate&&filters.startDate>filters.endDate){queryError.value='开始日期不能晚于结束日期';loading.value=false;return}
  if(filters.operatorKeyword.length>50){queryError.value='操作人搜索词最多 50 字';loading.value=false;return}
  const params={page:nextPage,size:10,operatorId:id||undefined,operatorKeyword:filters.operatorKeyword.trim()||undefined,
    action:filters.action||undefined,startDate:filters.startDate||undefined,endDate:filters.endDate||undefined}
  try{const data=await getAdminAuditLogs(params);if(!alive||current!==sequence)return
    const lastPage=Math.max(1,Math.ceil(data.total/10))
    if(data.current>lastPage){await loadLogs(lastPage);return}
    logs.value=data.records;total.value=data.total;page.value=data.current
  }catch(error){if(alive&&current===sequence)queryError.value=error.message||'日志加载失败，请重新查询'}
  finally{if(alive&&current===sequence)loading.value=false}
}
async function resetFilters(){Object.keys(filters).forEach(key=>filters[key]='');await loadLogs(1)}
onMounted(()=>Promise.all([loadActions(),loadLogs(1)]))
onBeforeUnmount(()=>{alive=false;++sequence;++actionSequence})
</script>

<style scoped>
.audit-page{max-width:1500px;margin:0 auto}.heading{margin-bottom:22px}h2{margin:0 0 8px;font-size:22px}p{margin:4px 0;color:#606266;line-height:1.8}.hint{font-size:13px;margin:14px 0}.secondary{font-size:12px;color:#606266}.pagination{margin-top:20px;justify-content:flex-end}.el-alert{margin:12px 0}
</style>
