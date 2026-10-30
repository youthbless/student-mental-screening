<template>
  <div class="crisis-page">
    <el-card shadow="never">
      <h3 class="title">危机求助资源</h3>
      <p class="intro">如果你或身边的人正处于心理危机之中，请立即寻求帮助。你并不孤单，有人愿意倾听和支持你。</p>

      <el-alert
        class="urgent"
        type="error"
        :closable="false"
        show-icon
        title="紧急情况"
        description="如果你正处于危险之中，或担心自己/他人可能立即受到伤害，请立刻拨打 110（报警）或 120（急救），或立即联系身边的家人、老师、辅导员。"
      />
      <div class="directory-heading"><h4>学校维护的求助目录</h4><el-button :loading="loading" @click="loadResources(page)">刷新资源</el-button></div>
      <el-alert v-if="loadError" type="error" title="求助目录暂时无法加载，请重试；紧急求助提示仍可使用。" :closable="false" />
      <div v-loading="loading" class="resource-area">
        <div v-if="resources.length" class="resources">
          <el-card v-for="resource in resources" :key="resource.id" class="resource" shadow="never">
            <h4>{{ resource.resourceName }}</h4><p class="contact">{{ resource.contact }}</p>
            <p class="description">{{ resource.description }}</p><p class="verified">信息核对日期：{{ resource.verifiedOn }}</p>
          </el-card>
        </div>
        <el-empty v-else-if="!loading && !loadError" description="暂无已启用的求助资源，可向学校辅导员核实求助渠道。" />
      </div>
      <el-pagination v-if="!loadError && total>10" class="pagination" layout="total, prev, pager, next" :total="total" :page-size="10" :current-page="page" @current-change="loadResources" />
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, onBeforeUnmount, ref } from 'vue'
import { getStudentResources } from '@/api'

const resources=ref([]),total=ref(0),page=ref(1),loading=ref(false),loadError=ref(false)
let sequence=0,alive=true
async function loadResources(nextPage=1) {
  const requestSequence=++sequence
  resources.value=[];total.value=0;loading.value=true;loadError.value=false
  try {
    const data=await getStudentResources({page:nextPage,size:10})
    if(!alive || requestSequence!==sequence)return
    const lastPage=Math.max(1,Math.ceil(data.total/10))
    if(data.current>lastPage){await loadResources(lastPage);return}
    resources.value=data.records;total.value=data.total;page.value=data.current
  } catch {if(alive && requestSequence===sequence)loadError.value=true}
  finally{if(alive && requestSequence===sequence)loading.value=false}
}
onMounted(()=>loadResources(1))
onBeforeUnmount(()=>{alive=false;++sequence})
</script>

<style scoped>
.crisis-page {
  max-width: 1000px;
  margin: 0 auto;
}
.title {
  text-align: center;
  margin-bottom: 8px;
}
.intro {
  text-align: center;
  color: #606266;
  margin-bottom: 24px;
}
.resources {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(280px, 1fr));
  gap: 16px;
}
.resource h4 {
  margin-bottom: 8px;
}
.contact {
  color: #409eff;
  font-size: 18px;
  font-weight: 600;
  margin-bottom: 8px;
}
.description {
  color: #909399;
  font-size: 13px;
  line-height: 1.6;
}
.urgent {
  margin-bottom: 24px;
}
.directory-heading{display:flex;justify-content:space-between;align-items:center;gap:16px;margin-bottom:18px}.directory-heading h4{margin:0;font-size:17px}.resource-area{min-height:120px}.contact,.description{white-space:pre-wrap;overflow-wrap:anywhere}.verified{font-size:12px;color:#606266;margin-top:18px}.pagination{margin-top:24px;justify-content:flex-end}
</style>
