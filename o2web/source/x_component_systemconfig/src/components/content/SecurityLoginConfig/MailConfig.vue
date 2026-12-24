<template>
  <div v-if="config">
    <div class="item_title">{{t.bindMode}}</div>
    <div class="item_info">{{t.bindModeInfo}}</div>
    <div class="mail_form">
      <el-radio-group v-model="config.bindMode">
        <el-radio v-for="mode in ['off', 'optional', 'required']" :key="mode" :label="mode">{{t.bindModes[mode]}}</el-radio>
      </el-radio-group>
    </div>
    <div class="item_info mail_warn" v-if="config.bindMode==='required'">{{t.requiredInfo}}</div>

    <div class="item_title">{{t.reset}}</div>
    <div class="item_info">{{t.resetInfo}}</div>
    <div class="mail_form">
      <el-switch v-model="config.resetEnable" :active-text="lp.operation.enable" :inactive-text="lp.operation.disable"/>
    </div>

    <div class="item_title">{{t.smtp}}</div>
    <div class="item_info">{{t.smtpInfo}}</div>
    <div class="mail_form mail_grid">
      <label>{{t.host}}</label>
      <el-input v-model="config.host" placeholder="smtp.example.com"/>
      <label>{{t.security}}</label>
      <el-select v-model="config.security" popper-class="systemconfig" @change="changeSecurity">
        <el-option value="ssl" label="SSL/TLS"/>
        <el-option value="starttls" label="STARTTLS"/>
        <el-option value="none" :label="t.securityNone"/>
      </el-select>
      <label>{{t.port}}</label>
      <el-input-number v-model="config.port" :min="1" :max="65535" :controls="false"/>
      <label>{{t.username}}</label>
      <el-input v-model="config.username" autocomplete="off" placeholder="oa@example.com"/>
      <label>{{t.password}}</label>
      <el-input v-model="config.password" type="password" autocomplete="new-password"
                :placeholder="passwordExists ? t.passwordKeep : t.passwordInfo"/>
      <label>{{t.from}}</label>
      <el-input v-model="config.from" :placeholder="t.fromInfo"/>
      <label>{{t.fromName}}</label>
      <el-input v-model="config.fromName" :placeholder="t.fromNameInfo"/>
    </div>

    <div class="item_title">{{t.test}}</div>
    <div class="item_info">{{t.testInfo}}</div>
    <div class="mail_form">
      <el-input v-model="to" placeholder="name@example.com" class="mail_to"/>
      <button class="grayColor_bg" @click="test" :disabled="busy">{{t.testAction}}</button>
    </div>

    <div class="mail_form"><button class="mainColor_bg" @click="save" :disabled="busy">{{busy ? t.busy : t.save}}</button></div>
  </div>
</template>

<script setup>
import {ref} from 'vue';
import {lp, component} from '@o2oa/component';
import {personMailAction} from '@/util/acrions';

const t = lp._mailConfig;
const config = ref(null);
const passwordExists = ref(false);
const to = ref('');
const busy = ref(false);

const load = async ()=>{
  const data = await personMailAction('get');
  passwordExists.value = data.passwordExists;
  // 发件人与用户名相同时不单独显示
  config.value = Object.assign(data, {password: '', from: data.from === data.username ? '' : data.from});
};

const changeSecurity = (value)=>{
  config.value.port = {ssl: 465, starttls: 587, none: 25}[value];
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

const test = ()=>run(async ()=>{
  await personMailAction('test', Object.assign({}, config.value, {to: to.value}));
  component.notice(t.testOk, 'success');
});

const save = ()=>run(async ()=>{
  await personMailAction('save', config.value);
  component.notice(t.saved, 'success');
  await load();
});

load();
</script>

<style scoped>
.mail_form{
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  padding: 5px 30px;
}
.mail_form button{
  margin-left: 0;
}
.mail_grid{
  display: grid;
  grid-template-columns: max-content minmax(0, 320px);
  font-size: 14px;
  color: #666666;
}
.mail_to{
  width: 300px;
}
.mail_warn{
  color: #e34141;
}
</style>
