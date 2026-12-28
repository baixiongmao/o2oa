<template>
  <div>
    <div class="item_title">{{t.title}}</div>
    <div class="item_info">{{t.info}}</div>
    <div class="policy_form">
      <label>{{t.type}}</label>
      <el-radio-group v-model="type">
        <el-radio v-for="o in types" :key="o" :label="o">{{t[o]}}</el-radio>
      </el-radio-group>

      <label>{{t.language}}</label>
      <el-radio-group v-model="language">
        <el-radio v-for="o in languages" :key="o.key" :label="o.key">{{o.name}}<span v-if="filled(o.key)" class="policy_filled"> ✓</span></el-radio>
      </el-radio-group>

      <label>{{t.address}}</label>
      <div class="policy_address">
        <a :href="url" target="_blank" rel="noopener">{{url}}</a>
        <div class="policy_tip">{{t.addressInfo}}</div>
      </div>

      <label>{{t.name}}</label>
      <el-input v-model="current.title" maxlength="100" :placeholder="t[type]"/>

      <label>{{t.content}}</label>
      <div>
        <el-input v-model="current.content" type="textarea" :rows="20" maxlength="100000" :placeholder="t.example"/>
        <div class="policy_tip">{{t.contentInfo}}</div>
      </div>
    </div>
    <div class="policy_buttons">
      <button class="mainColor_bg" @click="save" :disabled="busy || !loaded">{{t.save}}</button>
      <button class="grayColor_bg" @click="preview" :disabled="busy || !current.content.trim()">{{t.preview}}</button>
    </div>
    <!-- 由服务器转换, 原文中的 html 已经转义 -->
    <div v-if="html" class="policy_preview" v-html="html"></div>

    <div class="item_title">{{t.api}}</div>
    <div class="item_info">{{t.apiInfo}}</div>
    <pre class="policy_api">GET {{origin}}/x_program_center/jaxrs/apppolicy/get/{{type}}/language/{{language}}</pre>
  </div>
</template>

<script setup>
import {ref, computed, watch} from 'vue';
import {lp, layout, component} from '@o2oa/component';
import {appPolicyAction} from '@/util/acrions';

const t = lp._appPolicy;
const origin = window.location.origin;
const types = ['privacy', 'permission'];

const names = Object.assign({}, layout.config.supportedLanguages);
const documents = ref({privacy: {}, permission: {}});
const type = ref('privacy');
const language = ref(Object.keys(names)[0] || 'zh-CN');
const html = ref('');
const busy = ref(false);
// 没有读取到原来的内容时不能保存, 否则会清空
const loaded = ref(false);

// 系统后来停用的语言, 已经填写的内容仍然显示, 避免保存时丢失
const languages = computed(()=>{
  const keys = new Set([...Object.keys(names), language.value, ...types.flatMap((o)=>Object.keys(documents.value[o]))]);
  return [...keys].map((key)=>({key, name: names[key] || key}));
});
const url = computed(()=>`${origin}/appPolicy/${type.value}`);
const filled = (key)=>{
  const o = documents.value[type.value][key];
  return !!(o && o.content.trim());
};

const current = ref({title: '', content: ''});
const select = ()=>{
  const map = documents.value[type.value];
  if (!map[language.value]) map[language.value] = {title: '', content: ''};
  current.value = map[language.value];
  html.value = '';
};
watch([type, language], select);

const run = async (action)=>{
  busy.value = true;
  try {
    await action();
  } catch (e) {
    // 错误信息由平台统一显示
  } finally {
    busy.value = false;
  }
};

const load = ()=>run(async ()=>{
  const data = await appPolicyAction('config');
  const o = {};
  types.forEach((name)=>{
    o[name] = {};
    Object.entries((data.documents || {})[name] || {}).forEach(([key, value])=>{
      o[name][key] = {title: value.title || '', content: value.content || ''};
    });
  });
  documents.value = o;
  loaded.value = true;
  select();
});

// 各个类型和语言的修改一起保存
const save = ()=>run(async ()=>{
  await appPolicyAction('save', {documents: documents.value});
  component.notice(t.saved, 'success');
});

const preview = ()=>run(async ()=>{
  html.value = (await appPolicyAction('preview', {content: current.value.content})).html;
});

select();
load();
</script>

<style scoped>
.policy_form{
  display: grid;
  grid-template-columns: max-content minmax(0, 720px);
  align-items: center;
  gap: 12px 16px;
  padding: 10px 30px;
  font-size: 14px;
  color: #666666;
}
.policy_address{
  word-break: break-all;
}
.policy_address a{
  color: #4a90e2;
}
.policy_filled{
  color: #5fbf78;
}
.policy_tip{
  font-size: 12px;
  color: #999999;
  white-space: pre-line;
}
.policy_buttons{
  padding: 5px 30px;
}
.policy_buttons button:first-child{
  margin-left: 0;
}
.policy_preview{
  max-width: 720px;
  margin: 10px 30px;
  padding: 12px 24px;
  border: 1px solid #dddddd;
  border-radius: 6px;
  font-size: 14px;
  line-height: 1.75;
  color: #333333;
  overflow-x: auto;
}
.policy_preview :deep(table){
  border-collapse: collapse;
}
.policy_preview :deep(th), .policy_preview :deep(td){
  border: 1px solid #dddddd;
  padding: 6px 10px;
  text-align: left;
}
.policy_api{
  margin: 5px 30px;
  padding: 12px;
  border-radius: 6px;
  background-color: #f2f6fe;
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
