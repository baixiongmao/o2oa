<template>
  <div>
    <div class="push_head">
      <div class="item_title">{{name}}</div>
      <div>
        <button class="mainColor_bg" @click="save">{{t.save}}</button>
        <button class="grayColor_bg" @click="$emit('close')">{{t.back}}</button>
      </div>
    </div>

    <div class="push_grid">
      <div>
        <template v-if="type">
          <div class="push_label">{{t.condition}}</div>
          <el-input v-model="condition" placeholder='body.priority == "高"' @focus="focus($event, 'condition')"/>
          <div class="push_tip">{{t.conditionInfo}}</div>
          <el-checkbox v-model="own">{{t.useOwn}}</el-checkbox>
        </template>
        <button v-else class="grayColor_bg push_reset" @click="reset">{{t.resetTemplate}}</button>

        <fieldset :disabled="!!type && !own" class="push_fields">
          <el-radio-group v-model="data.mode" :disabled="locked" @change="changeMode">
            <el-radio-button label="visual">{{t.modeVisual}}</el-radio-button>
            <el-radio-button label="json">JSON</el-radio-button>
            <el-radio-button label="script">{{t.modeScript}}</el-radio-button>
          </el-radio-group>

          <template v-if="data.mode==='visual'">
            <template v-if="channel==='telegram'">
              <PushField v-for="f in ['text', 'image']" :key="f" :label="t[f]" :multiline="f==='text'" :disabled="locked" v-model="data[f]" @focus="(e)=>focus(e, f)"/>
              <div class="push_label">{{t.parseMode}}</div>
              <el-select v-model="data.parseMode" :disabled="locked" popper-class="systemconfig">
                <el-option value="HTML" label="HTML"/><el-option value="MarkdownV2" label="MarkdownV2"/><el-option value="none" :label="t.parseNone"/>
              </el-select>
              <div class="push_label">{{t.buttons}}</div>
              <div class="push_row" v-for="(b, i) in data.buttons" :key="i">
                <el-input v-model="b.text" :disabled="locked" :placeholder="t.buttonText" @focus="focus($event, 'text', b)"/>
                <el-input v-model="b.url" :disabled="locked" placeholder="{{link}}" @focus="focus($event, 'url', b)"/>
                <el-checkbox v-model="b.sameRow" :disabled="locked || i===0">{{t.sameRow}}</el-checkbox>
                <button class="grayColor_bg" @click="data.buttons.splice(i, 1)">{{t.remove}}</button>
              </div>
              <button class="grayColor_bg push_add" @click="data.buttons.push({text: '', url: '', sameRow: false})">{{t.addButton}}</button>
              <div>
                <el-checkbox v-for="f in ['silent', 'protect', 'disablePreview']" :key="f" v-model="data[f]" :disabled="locked">{{t[f]}}</el-checkbox>
              </div>
            </template>
            <template v-else>
              <PushField v-for="f in ['title', 'body', 'image']" :key="f" :label="t[f==='title' ? 'fcmTitle' : f==='body' ? 'fcmBody' : f]" :multiline="f==='body'" :disabled="locked" v-model="data[f]" @focus="(e)=>focus(e, f)"/>
              <div class="push_label">{{t.data}}</div>
              <div class="push_row" v-for="(d, i) in data.data" :key="i">
                <el-input v-model="d.key" :disabled="locked" placeholder="key"/>
                <el-input v-model="d.value" :disabled="locked" placeholder="{{body.id}}" @focus="focus($event, 'value', d)"/>
                <button class="grayColor_bg" @click="data.data.splice(i, 1)">{{t.remove}}</button>
              </div>
              <button class="grayColor_bg push_add" @click="data.data.push({key: '', value: ''})">{{t.addData}}</button>
              <div class="push_label">{{t.priority}}</div>
              <el-select v-model="data.priority" :disabled="locked" popper-class="systemconfig">
                <el-option value="high" :label="t.priorityHigh"/><el-option value="normal" :label="t.priorityNormal"/>
              </el-select>
              <el-checkbox v-model="data.dataOnly" :disabled="locked" style="margin-left: 15px">{{t.dataOnly}}</el-checkbox>
              <div class="push_two">
                <PushField v-for="f in fcmFields" :key="f" :label="t[f]" :disabled="locked" v-model="data[f]" @focus="(e)=>focus(e, f)"/>
              </div>
            </template>
          </template>

          <template v-else>
            <div class="push_tip">{{data.mode==='json' ? t.jsonInfo : t.scriptInfo}}</div>
            <el-input class="push_code" type="textarea" :rows="20" v-model="data[data.mode]" :disabled="locked" spellcheck="false" @focus="focus($event, data.mode)"/>
          </template>
        </fieldset>
      </div>

      <div>
        <div class="push_label">{{t.preview}}</div>
        <div class="push_preview">
          <div v-if="preview.error" class="push_error">{{preview.error}}</div>
          <template v-else-if="preview.payload">
            <div v-if="preview.match===false" class="push_warn">{{t.notMatch}}</div>
            <div v-if="preview.warning" class="push_warn">{{preview.warning}}</div>
            <div class="push_card" v-if="channel==='telegram'">
              <div v-if="preview.payload.photo" class="push_image">{{t.image}}: {{preview.payload.photo}}</div>
              <div class="push_text" v-html="telegramHtml"></div>
              <div class="push_buttons" v-for="(row, i) in telegramButtons" :key="i">
                <div v-for="(b, j) in row" :key="j" :title="b.url">{{b.text}}</div>
              </div>
            </div>
            <div class="push_card" v-else>
              <div v-if="!preview.payload.notification" class="push_warn">{{t.dataOnlyPreview}}</div>
              <template v-else>
                <b>{{preview.payload.notification.title}}</b>
                <div class="push_text">{{preview.payload.notification.body}}</div>
                <div v-if="preview.payload.notification.image" class="push_image">{{t.image}}: {{preview.payload.notification.image}}</div>
              </template>
            </div>
            <el-collapse><el-collapse-item :title="t.rawPayload"><pre>{{JSON.stringify(preview.payload, null, 2)}}</pre></el-collapse-item></el-collapse>
          </template>
        </div>
        <div class="push_row">
          <button class="mainColor_bg" @click="test" :disabled="testing">{{t.test}}</button>
          <span class="push_tip">{{testResult || t.testInfo}}</span>
        </div>

        <div class="push_label">{{t.variables}}</div>
        <div class="push_tip">{{t.variablesInfo}}</div>
        <div class="push_vars">
          <div v-for="v in variables" :key="v.path" :title="v.value" @mousedown.prevent="insert(v.path)"><code>{{v.path}}</code> {{v.value}}</div>
        </div>

        <div class="push_label">{{t.sample}}</div>
        <button class="grayColor_bg push_add" v-if="type" @click="loadReal">{{t.loadReal}}</button>
        <el-input class="push_code" type="textarea" :rows="8" v-model="sample" spellcheck="false"/>
        <div v-if="sampleError" class="push_error">{{t.sampleError}}</div>

        <el-collapse>
          <el-collapse-item :title="t.syntax"><pre class="push_syntax">{{t.syntaxText}}</pre></el-collapse-item>
        </el-collapse>
      </div>
    </div>
  </div>
</template>

<script setup>
import {ref, computed, watch, nextTick, onBeforeUnmount} from 'vue';
import {lp, component} from '@o2oa/component';
import {pushChannelAction, getLatestMessage} from '@/util/acrions';
import PushField from './PushField.vue';
import {samples, starters, fcmFields, sanitize} from './template';

const t = lp._pushChannel;
const props = defineProps({
  channel: String,
  type: String,
  name: String,
  event: Object,
  template: Object,
  fallback: Object
});
const emit = defineEmits(['save', 'close']);

const clone = (o)=>JSON.parse(JSON.stringify(o));
const normalize = (o)=>Object.assign({mode: 'visual', buttons: [], data: [], parseMode: 'HTML', priority: 'high'}, clone(o));

const own = ref(!!props.template);
const data = ref(normalize(props.template || props.fallback));
const condition = ref(props.event.condition || '');
const locked = computed(()=>!!props.type && !own.value);

const message = samples[props.type] || samples.task_create;
const sample = ref(JSON.stringify(Object.assign({type: props.type || 'task_create', lang: 'zh-cn'}, message), null, 2));
const sampleError = ref(false);
const preview = ref({});
const testing = ref(false);
const testResult = ref('');

const reset = ()=>{
  data.value = normalize(props.fallback);
};

const changeMode = (mode)=>{
  if (mode !== 'visual' && !data.value[mode]) data.value[mode] = starters[props.channel][mode];
};

const body = ()=>{
  const o = JSON.parse(sample.value);
  return Object.assign(o, {channel: props.channel, condition: condition.value, template: data.value});
};

let timer = null;
let sequence = 0;
const refresh = ()=>{
  clearTimeout(timer);
  timer = setTimeout(async ()=>{
    let wi;
    try {
      wi = body();
      sampleError.value = false;
    } catch (e) {
      sampleError.value = true;
      return;
    }
    const current = ++sequence;
    try {
      const result = await pushChannelAction('preview', wi);
      // 只使用最后一次的结果
      if (current === sequence) preview.value = result;
    } catch (e) {
      // 错误信息由平台统一显示
    }
  }, 400);
};
watch([data, condition, sample], refresh, {deep: true, immediate: true});
onBeforeUnmount(()=>clearTimeout(timer));

const telegramHtml = computed(()=>{
  const p = preview.value.payload || {};
  return sanitize(p.text || p.caption || '', p.parse_mode);
});
const telegramButtons = computed(()=>{
  const markup = (preview.value.payload || {}).reply_markup;
  return (markup && markup.inline_keyboard) || [];
});

const variables = computed(()=>{
  const list = [];
  const walk = (o, prefix, depth)=>Object.keys(o).forEach((k)=>{
    // 名称中有特殊字符时使用 ["名称"] 的写法
    const path = /^[\p{L}\p{N}_$-]+$/u.test(k) ? (prefix ? prefix+'.'+k : k) : `${prefix}["${k}"]`;
    const v = o[k];
    if (v === null || v === '') return;
    if (Array.isArray(v)) list.push({path, value: `[${v.length}]`});
    else if (typeof v === 'object') { if (depth < 3) walk(v, path, depth+1); }
    else list.push({path, value: String(v).substring(0, 100)});
  });
  walk(preview.value.variables || {}, '', 0);
  return list;
});

// 点击变量时插入到最后编辑的输入框
let target = null;
const focus = (e, field, owner)=>{
  target = {node: e.target, field, owner};
};
const insert = async (path)=>{
  if (!target || (locked.value && target.field !== 'condition')) return;
  const {node, field, owner} = target;
  const text = field === 'condition' ? path : (field === 'script' ? 'message.'+path : `{{${path}}}`);
  const start = node.selectionStart;
  const value = node.value.substring(0, start) + text + node.value.substring(node.selectionEnd);
  if (field === 'condition') condition.value = value;
  else (owner || data.value)[field] = value;
  await nextTick();
  node.focus();
  node.setSelectionRange(start+text.length, start+text.length);
};

const loadReal = async ()=>{
  const m = await getLatestMessage(props.type);
  if (!m) {
    component.notice(t.noReal, 'info');
    return;
  }
  let content = m.body;
  try {
    content = JSON.parse(m.body);
  } catch (e) {
    // 不是 json, 保留原文
  }
  let lang = 'zh-cn';
  try {
    lang = JSON.parse(sample.value).lang || lang;
  } catch (e) {
    // 示例消息写错时使用默认语言
  }
  sample.value = JSON.stringify({type: m.type, lang, person: m.person, title: m.title, body: content}, null, 2);
};

const test = async ()=>{
  testing.value = true;
  testResult.value = '';
  try {
    const result = await pushChannelAction('test', body());
    testResult.value = (result.status === 'success' ? t.testOk : t.testFail) + (result.message || '');
  } catch (e) {
    // 错误信息由平台统一显示
  } finally {
    testing.value = false;
  }
};

const save = ()=>{
  if (preview.value.error) {
    component.notice(t.fixError + preview.value.error, 'error');
    return;
  }
  const template = clone(data.value);
  if (props.channel === 'telegram') delete template.data;
  else {
    delete template.buttons;
    delete template.parseMode;
  }
  emit('save', {template: locked.value ? null : template, condition: condition.value.trim()});
};
</script>

<style scoped>
.push_head{
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.push_grid{
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  gap: 30px;
  padding: 10px 30px;
}
.push_fields{
  margin: 10px 0;
  padding: 0;
  border: 0;
  min-width: 0;
}
.push_fields:disabled{
  opacity: 0.6;
}
.push_label{
  margin: 14px 0 6px;
  font-size: 14px;
  font-weight: bold;
  color: #666666;
}
.push_tip{
  margin: 4px 0;
  font-size: 12px;
  line-height: 18px;
  color: #999999;
}
.push_row{
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 6px 0;
}
.push_row button, .push_add, .push_reset{
  margin-left: 0;
  white-space: nowrap;
}
.push_two{
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 0 15px;
}
.push_code :deep(textarea){
  font-family: Consolas, Menlo, monospace;
  font-size: 12px;
}
.push_preview{
  min-height: 120px;
  padding: 15px;
  border-radius: 10px;
  background-color: #f2f6fe;
}
.push_card{
  max-width: 420px;
  padding: 12px;
  border-radius: 10px;
  background-color: #ffffff;
  font-size: 14px;
  color: #333333;
}
.push_text{
  white-space: pre-wrap;
  word-break: break-word;
  line-height: 22px;
}
.push_buttons{
  display: flex;
  gap: 4px;
  margin-top: 6px;
}
.push_buttons div{
  flex: 1;
  padding: 6px;
  border-radius: 6px;
  background-color: #e8f0fc;
  text-align: center;
}
.push_image{
  color: #999999;
  font-size: 12px;
  word-break: break-all;
}
.push_vars{
  max-height: 240px;
  overflow: auto;
  border: 1px solid #eeeeee;
  border-radius: 6px;
}
.push_vars div{
  padding: 4px 8px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12px;
  color: #999999;
  cursor: pointer;
}
.push_vars div:hover{
  background-color: #f1f1f1;
}
.push_vars code{
  color: #333333;
}
.push_error{
  color: #e34141;
  font-size: 14px;
}
.push_warn{
  margin-bottom: 8px;
  color: #cc9b29;
  font-size: 13px;
}
pre{
  margin: 0;
  white-space: pre-wrap;
  word-break: break-all;
  font-size: 12px;
  line-height: 18px;
}
</style>
