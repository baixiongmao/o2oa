<template>
  <TemplateEditor v-if="editing" :channel="channel" :type="editing.type" :name="editing.name" :event="editing.event"
                  :template="editing.template" :fallback="editing.inherit || fallback" @save="saveTemplate" @close="editing=null"/>
  <div v-else>
    <div class="item_info push_warn" v-if="!channelConfig.enable">{{t.channelDisabled}}</div>

    <div class="item_title">{{t.defaultTemplate}}</div>
    <div class="item_info">{{t.defaultTemplateInfo}}</div>
    <div class="push_line"><button class="mainColor_bg" @click="edit('')">{{t.editDefault}}</button></div>

    <div class="item_title">{{t.events}}</div>
    <div class="item_info">{{t.eventsInfo}}</div>
    <div class="push_line">
      <el-input v-model="keyword" :placeholder="t.search" clearable style="width: 300px"/>
      <el-checkbox v-model="onlyEnabled">{{t.onlyEnabled}}</el-checkbox>
    </div>
    <div class="push_event" v-for="e in shown" :key="e.type">
      <el-switch :model-value="enabled(e.type)" @change="(v)=>toggle(e.type, v)"/>
      <div class="push_name">{{e.name}} <span>{{e.type}}</span></div>
      <el-tag v-if="event(e.type).condition" type="warning">{{t.hasCondition}}</el-tag>
      <el-tag v-if="event(e.type).template">{{t.ownTemplate}}</el-tag>
      <button class="grayColor_bg" @click="edit(e.type, e.name)">{{t.edit}}</button>
    </div>
  </div>
</template>

<script setup>
import {ref, computed} from 'vue';
import {lp, component} from '@o2oa/component';
import {pushChannelAction, getConfigData} from '@/util/acrions';
import TemplateEditor from './TemplateEditor.vue';
import messageTypes from '../ServerMessageConfig/messageType.json';

const t = lp._pushChannel;
const props = defineProps({channel: String, state: Object});
const emit = defineEmits(['reload']);

const editing = ref(null);
const keyword = ref('');
const onlyEnabled = ref(false);
const events = ref([]);

const channelConfig = computed(()=>props.state.config[props.channel]);
const fallback = computed(()=>props.state[props.channel+'Template']);

const event = (type)=>(channelConfig.value.events || {})[type] || {};
const enabled = (type)=>!!(channelConfig.value.events || {})[type] && event(type).enable !== false;

const shown = computed(()=>{
  const k = keyword.value.trim().toLowerCase();
  return events.value.filter((e)=>(!k || e.name.toLowerCase().includes(k) || e.type.toLowerCase().includes(k))
      && (!onlyEnabled.value || enabled(e.type)));
});

// 消息类型来自消息配置, 包含自定义的消息
const loadEvents = async ()=>{
  let messages = null;
  try {
    messages = await getConfigData('messages');
  } catch (e) {
    // 没有消息配置时使用系统自带的类型
  }
  const source = Object.assign({}, messageTypes, messages || {});
  const map = {};
  Object.keys(source).forEach((k)=>{
    if (source[k] && Array.isArray(source[k].consumers)) map[k] = (source[k].description || k).replace(/[.。]$/, '');
  });
  const custom = source.custom || {};
  Object.keys(custom).forEach((k)=>{
    map[k.startsWith('custom_') ? k : 'custom_'+k] = custom[k].description || k;
  });
  Object.keys(channelConfig.value.events || {}).forEach((k)=>{
    if (!map[k]) map[k] = k;
  });
  events.value = Object.keys(map).map((type)=>({type, name: map[type]}));
};
loadEvents();

// 在最新配置的副本上修改, 保存成功后重新读取
const change = async (fn)=>{
  const data = JSON.parse(JSON.stringify(props.state.config));
  const c = data[props.channel];
  if (!c.events) c.events = {};
  fn(c);
  try {
    await pushChannelAction('saveConfig', data);
    component.notice(t.saved, 'success');
    editing.value = null;
  } finally {
    emit('reload');
  }
};

const toggle = (type, value)=>change((c)=>{
  c.events[type] = Object.assign(c.events[type] || {}, {enable: value});
}).catch(()=>{});

const edit = (type, name)=>{
  editing.value = {
    type,
    name: name || t.defaultTemplate,
    event: type ? event(type) : {},
    template: (type ? event(type).template : channelConfig.value.defaultTemplate) || null
  };
  if (type && !editing.value.template) editing.value.inherit = channelConfig.value.defaultTemplate || fallback.value;
};

const saveTemplate = ({template, condition})=>change((c)=>{
  const type = editing.value.type;
  if (!type) {
    if (template) c.defaultTemplate = template;
    else delete c.defaultTemplate;
    return;
  }
  const o = c.events[type] || {enable: false};
  o.condition = condition;
  if (template) o.template = template;
  else delete o.template;
  c.events[type] = o;
}).catch(()=>{});
</script>

<style scoped>
.push_line{
  display: flex;
  align-items: center;
  gap: 20px;
  padding: 5px 30px;
}
.push_line button{
  margin-left: 0;
}
.push_event{
  display: flex;
  align-items: center;
  gap: 15px;
  margin: 0 30px;
  padding: 8px 0;
  border-bottom: 1px solid #f1f1f1;
}
.push_name{
  flex: 1;
  color: #333333;
  font-size: 14px;
}
.push_name span{
  margin-left: 8px;
  color: #999999;
  font-size: 12px;
}
.push_warn{
  color: #cc9b29;
}
</style>
