<template>
  <div>
    <div class="item_title">{{t.webUrl}}</div>
    <div class="item_info">{{t.webUrlInfo}}</div>
    <div class="push_form"><el-input v-model="config.webUrl" placeholder="https://oa.example.com"/></div>

    <div class="item_title">{{t.proxy}}</div>
    <div class="item_info">{{t.proxyInfo}}</div>
    <div class="push_form">
      <el-select v-model="config.proxy.type" popper-class="systemconfig">
        <el-option value="none" :label="t.proxyNone"/>
        <el-option value="http" label="HTTP"/>
        <el-option value="socks" label="SOCKS5"/>
      </el-select>
      <template v-if="config.proxy.type!=='none'">
        <el-input v-model="config.proxy.host" :placeholder="t.proxyHost"/>
        <el-input-number v-model="config.proxy.port" :min="0" :max="65535" :controls="false"/>
      </template>
      <template v-if="config.proxy.type==='http'">
        <el-input v-model="config.proxy.username" :placeholder="t.proxyUser" autocomplete="off"/>
        <el-input v-model="config.proxy.password" type="password" autocomplete="new-password"
                  :placeholder="state.proxyPasswordExists ? t.secretKeep : t.proxyPassword"/>
      </template>
    </div>

    <div class="item_title">Telegram</div>
    <div class="item_info">{{t.telegramInfo}}</div>
    <div class="push_form">
      <el-switch v-model="config.telegram.enable" :active-text="t.enable"/>
      <el-input v-model="config.telegram.botToken" type="password" autocomplete="new-password"
                :placeholder="state.botTokenExists ? t.secretKeep : '123456789:AA...'"/>
      <el-input v-model="config.telegram.apiUrl" placeholder="https://api.telegram.org"/>
      <button class="grayColor_bg" @click="connect('telegram')" :disabled="busy">{{t.connectTest}}</button>
    </div>
    <div class="item_info" v-if="state.config.telegram.enable">
      <span v-if="state.telegramError" class="push_error">{{t.disconnected}}{{state.telegramError}}</span>
      <span v-else-if="state.botUsername">{{t.connected}}@{{state.botUsername}}</span>
      <span v-else>{{t.connecting}}</span>
      · {{t.telegramCount}}{{state.telegramCount}}
    </div>
    <div class="push_form push_column">
      <div v-for="key in ['bindReply', 'unbindReply', 'helpReply']" :key="key">
        <div class="push_label">{{t[key]}}</div>
        <el-input v-model="config.telegram[key]" type="textarea" autosize :placeholder="t[key+'Default']"/>
      </div>
    </div>

    <div class="item_title">FCM</div>
    <div class="item_info">{{t.fcmInfo}}</div>
    <div class="push_form">
      <el-switch v-model="config.fcm.enable" :active-text="t.enable"/>
      <button class="grayColor_bg" @click="fileNode.click()">{{t.selectAccount}}</button>
      <button class="grayColor_bg" @click="connect('fcm')" :disabled="busy">{{t.connectTest}}</button>
      <input type="file" ref="fileNode" accept=".json" style="display: none" @change="readAccount"/>
    </div>
    <div class="item_info">
      <span v-if="newProject">{{t.accountSelected}}{{newProject}}</span>
      <span v-else-if="state.serviceAccountExists">{{t.accountExists}}{{state.projectId}}</span>
      <span v-else>{{t.accountNone}}</span>
      · {{t.fcmCount}}{{state.fcmCount}}
    </div>

    <div class="push_form"><button class="mainColor_bg" @click="save" :disabled="busy">{{t.save}}</button></div>
  </div>
</template>

<script setup>
import {ref, watch} from 'vue';
import {lp, component} from '@o2oa/component';
import {pushChannelAction} from '@/util/acrions';

const t = lp._pushChannel;
const props = defineProps({state: Object});
const emit = defineEmits(['reload']);

const copy = ()=>{
  const o = JSON.parse(JSON.stringify(props.state.config));
  o.proxy = Object.assign({type: 'none', host: '', port: 0, username: '', password: ''}, o.proxy);
  o.telegram = Object.assign({enable: false, botToken: '', apiUrl: '', bindReply: '', unbindReply: '', helpReply: ''}, o.telegram);
  o.fcm = Object.assign({enable: false, serviceAccount: ''}, o.fcm);
  return o;
};
const config = ref(copy());
const busy = ref(false);
const fileNode = ref();
const newProject = ref('');

watch(()=>props.state, ()=>{
  config.value = copy();
  newProject.value = '';
});

const readAccount = async ()=>{
  const file = fileNode.value.files[0];
  fileNode.value.value = '';
  if (!file) return;
  try {
    const text = await file.text();
    const account = JSON.parse(text);
    if (!account.project_id || !account.private_key || !account.client_email) throw new Error();
    config.value.fcm.serviceAccount = text;
    newProject.value = account.project_id;
  } catch (e) {
    component.notice(t.accountError, 'error');
  }
};

// 模板在其他页签中单独保存, 这里只提交连接相关的设置
const post = async ()=>{
  const data = JSON.parse(JSON.stringify(props.state.config));
  const {webUrl, proxy, telegram, fcm} = config.value;
  data.webUrl = webUrl;
  data.proxy = proxy;
  ['enable', 'botToken', 'apiUrl', 'bindReply', 'unbindReply', 'helpReply'].forEach((k)=>data.telegram[k] = telegram[k]);
  ['enable', 'serviceAccount'].forEach((k)=>data.fcm[k] = fcm[k]);
  await pushChannelAction('saveConfig', data);
};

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

const save = ()=>run(async ()=>{
  await post();
  component.notice(t.saved, 'success');
  emit('reload');
  // 机器人在后台连接, 稍后再取一次状态
  setTimeout(()=>emit('reload'), 6000);
});

const connect = (channel)=>run(async ()=>{
  await post();
  const data = await pushChannelAction('connect', channel);
  component.notice(t.connectOk + data.value, 'success');
  emit('reload');
});
</script>

<style scoped>
.push_form{
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  padding: 5px 30px;
}
.push_form .el-input{
  width: 300px;
}
.push_form .el-input-number{
  width: 100px;
}
.push_form button{
  margin-left: 0;
}
.push_column{
  flex-direction: column;
  align-items: stretch;
  max-width: 720px;
}
.push_label{
  margin-bottom: 4px;
  font-size: 14px;
  color: #666666;
}
.push_error{
  color: #e34141;
}
</style>
