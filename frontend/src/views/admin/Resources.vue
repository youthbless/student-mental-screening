<template>
  <div class="resource-page">
    <div class="heading"><div><h2>求助资源管理</h2><p>维护学生可见的求助目录。新增及修订后保持停用，核对联系方式后再启用。</p></div><el-button type="primary" :disabled="busy" @click="openCreate">新增求助资源</el-button></div>
    <el-card shadow="never">
      <el-form :inline="true" @submit.prevent="loadList(1)">
        <el-form-item label="名称或联系方式"><el-input v-model="keyword" clearable maxlength="80" placeholder="输入名称或联系方式" /></el-form-item>
        <el-form-item label="启用状态"><el-select v-model="enabledFilter" clearable placeholder="全部" style="width:130px"><el-option label="启用" :value="true" /><el-option label="停用" :value="false" /></el-select></el-form-item>
        <el-form-item><el-button native-type="submit" :loading="loading">查询</el-button></el-form-item>
      </el-form>
      <el-alert v-if="listError" type="error" title="资源列表加载失败，请重新查询。" :closable="false" />
      <el-table v-loading="loading" :data="resources" row-key="id" empty-text="暂无求助资源，请核实信息后录入">
        <el-table-column prop="resourceName" label="资源名称" min-width="180" />
        <el-table-column prop="contact" label="联系方式" min-width="200" />
        <el-table-column label="启用状态" width="100"><template #default="{row}"><el-tag :type="row.enabled?'success':'info'">{{ row.enabled?'启用':'停用' }}</el-tag></template></el-table-column>
        <el-table-column label="最近核对日期" min-width="130"><template #default="{row}">{{ row.verifiedOn || '未记录' }}</template></el-table-column>
        <el-table-column prop="updatedAt" label="更新时间" min-width="170" />
        <el-table-column label="操作" width="120" fixed="right"><template #default="{row}"><el-button link type="primary" :disabled="busy" @click="openDetail(row.id)">查看与维护</el-button></template></el-table-column>
      </el-table>
      <el-pagination class="pagination" layout="total, prev, pager, next" :total="total" :page-size="10" :current-page="page" @current-change="loadList" />
    </el-card>

    <el-dialog v-model="detailVisible" title="求助资源详情" width="660px" :close-on-click-modal="false" :show-close="!busy" :close-on-press-escape="!busy" @closed="closeDetail">
      <div v-loading="detailLoading"><el-alert v-if="detailError" type="error" title="资源读取失败或已变化，请关闭后重新打开。" :closable="false" />
        <template v-if="detail"><h3>{{ detail.resourceName }}</h3><el-tag :type="detail.enabled?'success':'info'">{{ detail.enabled?'启用':'停用' }}</el-tag>
          <h4>联系方式</h4><p class="plain">{{ detail.contact }}</p><h4>求助说明</h4><p class="plain">{{ detail.description }}</p>
          <section class="verification"><h4>最近核对记录</h4><template v-if="detail.verifiedOn"><p>核对日期：{{ detail.verifiedOn }}</p><p class="plain">来源或校内确认依据：{{ detail.verificationBasis }}</p><p>登记管理员 ID：{{ detail.verifiedBy }} · {{ detail.verifiedAt }}</p></template><p v-else>尚未登记核对依据，启用时须填写。</p></section>
        </template>
      </div>
      <template #footer><el-button :disabled="busy" @click="detailVisible=false">关闭</el-button><template v-if="detail"><el-button :disabled="busy || detailLoading" @click="openEdit">修改资源</el-button><el-button :type="detail.enabled?'warning':'primary'" :disabled="busy || detailLoading" @click="detail.enabled ? disableResource() : openEnable()">{{ detail.enabled?'停用资源':'核对并启用' }}</el-button></template></template>
    </el-dialog>

    <el-dialog v-model="editorVisible" :title="editingId?'修改求助资源':'新增求助资源'" width="620px" :close-on-click-modal="false" :show-close="!busy" :close-on-press-escape="!busy">
      <el-alert v-if="editingId" type="warning" title="保存后自动停用并清除本条核对登记；重新核对联系方式后才能再次启用。" :closable="false" />
      <el-alert v-if="editorError" type="error" :title="editorError" :closable="false" />
      <el-form ref="editorRef" :model="form" :rules="contentRules" :disabled="busy" label-position="top" @submit.prevent="saveResource">
        <el-form-item label="资源名称" prop="resourceName"><el-input v-model="form.resourceName" maxlength="80" /></el-form-item>
        <el-form-item label="联系方式" prop="contact"><el-input v-model="form.contact" type="textarea" :rows="2" maxlength="200" show-word-limit placeholder="电话、线下地点或经确认的求助渠道" /></el-form-item>
        <el-form-item label="求助说明" prop="description"><el-input v-model="form.description" type="textarea" :rows="4" maxlength="1000" show-word-limit placeholder="适用对象、开放时间、联系方法等已核实信息" /></el-form-item>
      </el-form>
      <template #footer><el-button :disabled="busy" @click="editorVisible=false">取消</el-button><el-button type="primary" :loading="busy" @click="saveResource">保存为停用资源</el-button></template>
    </el-dialog>

    <el-dialog v-model="enableVisible" title="核对并启用求助资源" width="580px" :close-on-click-modal="false" :show-close="!busy" :close-on-press-escape="!busy">
      <p v-if="enableTarget" class="hint">{{ enableTarget.resourceName }}：{{ enableTarget.contact }}</p>
      <el-alert v-if="enableError" type="error" :title="enableError" :closable="false" />
      <el-form ref="enableRef" :model="enableForm" :rules="enableRules" :disabled="busy" label-position="top" @submit.prevent="enableResource">
        <el-form-item label="来源或校内确认依据" prop="verificationBasis"><el-input v-model="enableForm.verificationBasis" type="textarea" :rows="3" maxlength="500" show-word-limit placeholder="填写已核实的来源网址或校内确认记录，不填写学生个人信息" /></el-form-item>
        <el-form-item label="信息核对日期" prop="verifiedOn"><el-date-picker v-model="enableForm.verifiedOn" type="date" value-format="YYYY-MM-DD" :disabled-date="futureDate" style="width:100%" /></el-form-item>
      </el-form>
      <el-checkbox v-model="enableConfirmed" :disabled="busy">我已核对当前名称、联系方式和求助说明</el-checkbox>
      <p class="hint">依据仅用于管理留痕，不向学生公开；学生可见信息核对日期。</p>
      <template #footer><el-button :disabled="busy" @click="enableVisible=false">取消</el-button><el-button type="primary" :loading="busy" :disabled="!enableConfirmed" @click="enableResource">确认启用</el-button></template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, onBeforeUnmount, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getAdminResources, getAdminResource, createAdminResource, updateAdminResource, setResourceStatus } from '@/api'

const resources=ref([]),total=ref(0),page=ref(1),keyword=ref(''),enabledFilter=ref(null),loading=ref(false),listError=ref(false),busy=ref(false)
const detail=ref(null),detailVisible=ref(false),detailLoading=ref(false),detailError=ref(false)
const editingId=ref(null),editorRef=ref(),editorVisible=ref(false),editorError=ref(''),form=reactive({resourceName:'',contact:'',description:''})
const contentRules=Object.fromEntries(Object.keys(form).map(key=>[key,[{required:true,whitespace:true,message:'请填写此项',trigger:'blur'}]]))
const enableVisible=ref(false),enableRef=ref(),enableTarget=ref(null),enableError=ref(''),enableConfirmed=ref(false),enableForm=reactive({verificationBasis:'',verifiedOn:''})
const enableRules=Object.fromEntries(Object.keys(enableForm).map(key=>[key,[{required:true,message:'请填写此项',trigger:'blur'}]]))
const futureDate=date=>date.getTime()>new Date().setHours(23,59,59,999)
let revision=null,listSequence=0,detailSequence=0,alive=true
async function loadList(nextPage=1) {
  const sequence=++listSequence;loading.value=true;listError.value=false
  try{const data=await getAdminResources({page:nextPage,size:10,keyword:keyword.value||undefined,enabled:typeof enabledFilter.value==='boolean'?enabledFilter.value:undefined})
    if(!alive||sequence!==listSequence)return;resources.value=data.records;total.value=data.total;page.value=data.current
  }catch{if(alive&&sequence===listSequence){resources.value=[];total.value=0;listError.value=true}}
  finally{if(alive&&sequence===listSequence)loading.value=false}
}
async function openDetail(id) {
  const sequence=++detailSequence;detailVisible.value=true;detail.value=null;detailLoading.value=true;detailError.value=false
  try{const data=await getAdminResource(id);if(alive&&sequence===detailSequence)detail.value=data}
  catch{if(alive&&sequence===detailSequence)detailError.value=true}
  finally{if(alive&&sequence===detailSequence)detailLoading.value=false}
}
function closeDetail(){++detailSequence;detail.value=null;detailLoading.value=false}
function openCreate(){editingId.value=null;revision=null;Object.assign(form,{resourceName:'',contact:'',description:''});editorError.value='';editorRef.value?.clearValidate();editorVisible.value=true}
function openEdit(){if(!detail.value)return;editingId.value=detail.value.id;revision=detail.value.revision;Object.keys(form).forEach(key=>form[key]=detail.value[key]);editorError.value='';editorRef.value?.clearValidate();editorVisible.value=true}
async function saveResource() {
  if(busy.value)return
  try{if(!await editorRef.value?.validate()||busy.value)return}catch{return}
  busy.value=true;editorError.value=''
  try{const payload={...form};if(editingId.value)payload.expectedRevision=revision
    const data=editingId.value?await updateAdminResource(editingId.value,payload):await createAdminResource(payload)
    if(!alive)return;detail.value=data;detailVisible.value=true;detailError.value=false;editorVisible.value=false
    ElMessage.success('已保存为停用资源，请核对后再启用');await loadList(editingId.value?page.value:1)
  }catch(error){if(alive)editorError.value=error.message||'保存失败，草稿已保留，请重新读取核对'}finally{busy.value=false}
}
function openEnable(){if(!detail.value||detail.value.enabled)return;enableTarget.value={...detail.value};Object.assign(enableForm,{verificationBasis:'',verifiedOn:''});enableConfirmed.value=false;enableError.value='';enableRef.value?.clearValidate();enableVisible.value=true}
async function enableResource() {
  if(busy.value||!enableTarget.value||!enableConfirmed.value)return
  try{if(!await enableRef.value?.validate()||busy.value)return}catch{return}
  busy.value=true;enableError.value=''
  try{const data=await setResourceStatus(enableTarget.value.id,{...enableForm,enabled:true,expectedRevision:enableTarget.value.revision})
    if(!alive)return;detail.value=data;enableVisible.value=false;ElMessage.success('资源已启用');await loadList(page.value)
  }catch(error){if(alive)enableError.value=error.message||'启用失败，输入已保留，请重新读取核对'}finally{busy.value=false}
}
async function disableResource() {
  if(busy.value||!detail.value?.enabled)return
  const target={...detail.value};busy.value=true
  try{await ElMessageBox.confirm(`停用“${target.resourceName}”？学生的新查询将不再显示。`,'确认停用资源',{confirmButtonText:'停用',cancelButtonText:'取消'})
    const data=await setResourceStatus(target.id,{expectedRevision:target.revision,enabled:false})
    if(!alive)return;detail.value=data;ElMessage.success('资源已停用');await loadList(page.value)
  }catch(error){if(alive&&error!=='cancel'&&error!=='close'){detail.value=null;detailError.value=true}}
  finally{busy.value=false}
}
onMounted(()=>loadList(1))
onBeforeUnmount(()=>{alive=false;++listSequence;++detailSequence})
</script>

<style scoped>
.resource-page{max-width:1440px;margin:0 auto}.heading{display:flex;align-items:center;justify-content:space-between;gap:18px;margin-bottom:20px}h2{margin:0 0 8px;font-size:22px}h3{margin:0 0 12px}h4{margin:18px 0 8px}p{color:#606266;line-height:1.8;margin:6px 0}.plain{white-space:pre-wrap;overflow-wrap:anywhere}.hint{font-size:13px;margin:12px 0;overflow-wrap:anywhere}.verification{padding:12px 16px;background:#f4f7fb;margin-top:18px;border-radius:6px}.verification h4{margin-top:0}.pagination{margin-top:20px;justify-content:flex-end}.el-alert{margin-bottom:16px}
</style>
