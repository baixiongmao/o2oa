<template>
  <div v-loading="loading">
    <div class="item_title">{{lp._logoConfig.all}}</div>
    <div class="item_info">{{lp._logoConfig.allInfo}}</div>
    <div class="logo_buttons logo_all">
      <button class="mainColor_bg" @click="choose('all')">{{lp._logoConfig.uploadAll}}</button>
      <button class="grayColor_bg" v-if="hasCustomized" @click="reset($event, 'all')">{{lp._logoConfig.resetAll}}</button>
    </div>

    <div v-for="logo in logos" :key="logo.name">
      <div class="item_title">{{lp._logoConfig[logo.name]}}</div>
      <div class="item_info">{{lp._logoConfig[logo.name+'Info']}}</div>
      <div class="logo_area">
        <div class="logo_preview" :class="{mainColor_bg: ['login', 'desktop'].includes(logo.name)}">
          <img v-if="logo.value" :src="`data:${logo.mime};base64,${logo.value}`" :alt="lp._logoConfig[logo.name]"/>
        </div>
        <div class="logo_state">{{logo.customized ? lp._logoConfig.customized : lp._logoConfig.default}}</div>
        <div class="logo_buttons">
          <button class="mainColor_bg" @click="choose(logo.name)">{{lp._logoConfig.upload}}</button>
          <button class="grayColor_bg" v-if="logo.customized" @click="reset($event, logo.name)">{{lp._logoConfig.reset}}</button>
        </div>
      </div>
    </div>

    <input type="file" ref="uploadNode" accept=".png,.jpg,.jpeg,.gif" @change="upload" style="display: none"/>
  </div>
</template>

<script setup>
import {ref, computed} from 'vue';
import {lp, component} from '@o2oa/component';
import {listWebLogo, uploadWebLogo, resetWebLogo} from '@/util/acrions';

const MAX_SIZE = 5 * 1024 * 1024;

const logos = ref([]);
const loading = ref(false);
const uploadNode = ref();
let currentName = '';

const hasCustomized = computed(()=>logos.value.some((logo)=>logo.customized));

const load = async ()=>{
  logos.value = await listWebLogo();
};

// 图片地址不变, 主动更新当前浏览器的缓存, 刷新页面后就能看到新的 logo
const refreshCache = (name)=>{
  const files = logos.value.filter((logo)=>name==='all' || logo.name===name).flatMap((logo)=>logo.fileList || []);
  return Promise.all(files.map((file)=>fetch(`../${file}?v=weblogo`, {cache: 'reload'}).catch(()=>{})));
};

const done = async (name, text)=>{
  try {
    await load();
    await refreshCache(name);
    component.notice(text, 'success');
  } finally {
    loading.value = false;
  }
};

// 不返回 true, 由平台统一显示服务端的错误信息
const failed = ()=>{
  loading.value = false;
};

const choose = (name)=>{
  currentName = name;
  uploadNode.value.click();
};

const upload = ()=>{
  const file = uploadNode.value.files[0];
  // 清空后才能再次选择同一个文件
  uploadNode.value.value = '';
  if (!file) return;
  if (file.size > MAX_SIZE) {
    component.notice(lp._logoConfig.tooLarge, 'error');
    return;
  }
  const name = currentName;
  loading.value = true;
  uploadWebLogo(name, file, ()=>done(name, lp._logoConfig.uploadSuccess), failed);
};

const reset = (e, name)=>{
  const text = lp._logoConfig.resetConfirm.replace('{name}', lp._logoConfig[name]);
  component.confirm('warn', e, lp._logoConfig.reset, text, 500, 170, (dlg)=>{
    dlg.close();
    loading.value = true;
    resetWebLogo(name, ()=>done(name, lp._logoConfig.resetSuccess), failed);
  }, (dlg)=>{
    dlg.close();
  }, null, component.content);
};

load();
</script>

<style scoped>
.logo_area{
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 20px;
  margin: 10px 20px 10px 30px;
  padding: 20px 30px;
  border-radius: 20px;
  background-color: #f2f6fe;
}
.logo_preview{
  display: flex;
  align-items: center;
  justify-content: center;
  width: 200px;
  height: 130px;
  border-radius: 10px;
  border: 1px solid #e6e6e6;
}
.logo_preview:not(.mainColor_bg){
  background-color: #ffffff;
}
.logo_preview img{
  max-width: 100%;
  max-height: 100%;
}
.logo_state{
  flex: 1;
  color: #999999;
  font-size: 14px;
}
.logo_buttons{
  display: flex;
  gap: 10px;
}
.logo_all{
  margin: 10px 30px;
}
.logo_buttons button{
  margin-left: 0;
}
</style>
