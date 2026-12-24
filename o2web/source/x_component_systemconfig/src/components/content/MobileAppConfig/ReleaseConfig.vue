<template>
  <div>
    <div class="item_title">{{t.publishTitle}}</div>
    <div class="item_info">{{t.publishInfo}}</div>
    <div class="release_form">
      <label>{{t.platform}}</label>
      <el-radio-group v-model="form.platform" @change="reset(form.platform); fill()">
        <el-radio label="android">Android</el-radio>
        <el-radio label="ios">iOS</el-radio>
      </el-radio-group>

      <template v-if="form.platform==='android'">
        <label>{{t.source}}</label>
        <el-radio-group v-model="source" @change="reset(form.platform)">
          <el-radio label="file">{{t.sourceFile}}</el-radio>
          <el-radio label="url">{{t.sourceUrl}}</el-radio>
        </el-radio-group>
      </template>

      <template v-if="useFile">
        <label>{{t.file}}</label>
        <div>
          <button class="grayColor_bg" @click="fileNode.click()" :disabled="busy">{{uploading ? t.uploading : t.selectFile}}</button>
          <span class="release_file" v-if="apk">{{apk.name}} · {{size(apk.size)}}<template v-if="apk.packageName"> · {{apk.packageName}}</template></span>
          <input type="file" ref="fileNode" accept=".apk" @change="upload" style="display: none"/>
        </div>
      </template>
      <template v-else>
        <label>{{t.url}}</label>
        <el-input v-model="form.downloadUrl" :placeholder="form.platform==='ios' ? 'https://apps.apple.com/...' : 'https://play.google.com/store/apps/details?id=...'"/>
      </template>

      <label>{{t.version}}</label>
      <el-input v-model="form.version" class="release_short" placeholder="1.2.0" :disabled="!!(apk && apk.version)"/>
      <label>{{t.build}}</label>
      <div>
        <el-input v-model="form.build" class="release_short" placeholder="12" :disabled="!!(apk && apk.build)"/>
        <div class="release_tip">{{apk && apk.build ? t.fromFile : t.buildInfo}}</div>
      </div>
      <label>{{t.notes}}</label>
      <el-input v-model="form.notes" type="textarea" :autosize="{minRows: 4}" maxlength="5000"/>
      <label>{{t.custom}}</label>
      <div>
        <CustomFields :rows="form.custom"/>
        <div class="release_tip">{{t.customInfo}}</div>
      </div>
      <label>{{t.force}}</label>
      <el-switch v-model="form.force" :active-text="t.forceInfo"/>
    </div>
    <div class="release_buttons"><button class="mainColor_bg" @click="publish" :disabled="busy">{{t.publish}}</button></div>

    <div class="item_title">{{t.history}}</div>
    <div class="item_info">{{t.historyInfo}}</div>
    <div class="release_table">
      <el-table :data="list" :empty-text="t.empty">
        <el-table-column :label="t.version" min-width="150">
          <template #default="{row}">
            <div>{{row.platform==='ios' ? 'iOS' : 'Android'}} {{row.version}} ({{row.build}})</div>
            <el-tag v-if="row.id===latest[row.platform]" type="success" size="small">{{t.latest}}</el-tag>
            <el-tag v-if="!row.enable" type="info" size="small">{{t.disabled}}</el-tag>
            <el-tag v-if="row.force" type="warning" size="small">{{t.force}}</el-tag>
          </template>
        </el-table-column>
        <el-table-column :label="t.notes" min-width="220">
          <template #default="{row}">
            <template v-if="editing===row.id">
              <el-input v-model="notes" type="textarea" :autosize="{minRows: 3}" maxlength="5000"/>
              <div class="release_tip release_custom">{{t.custom}}</div>
              <CustomFields :rows="custom"/>
              <div class="release_actions">
                <a @click="save(row)">{{t.save}}</a><a @click="editing=''">{{t.cancel}}</a>
              </div>
            </template>
            <template v-else>
              <div class="release_notes">{{row.notes}}</div>
              <div class="release_tip release_notes" v-for="(value, name) in row.custom" :key="name">{{name}}: {{value}}</div>
            </template>
          </template>
        </el-table-column>
        <el-table-column :label="t.time" width="170">
          <template #default="{row}">
            <div>{{row.createTime}}</div>
            <div class="release_tip">{{(row.creator || '').split('@')[0]}}<template v-if="row.size"> · {{size(row.size)}}</template></div>
          </template>
        </el-table-column>
        <el-table-column :label="t.action" width="150">
          <template #default="{row}">
            <div class="release_actions">
              <a :href="link(row)" target="_blank" rel="noopener">{{t.download}}</a>
              <a @click="editing=row.id; notes=row.notes; custom=toRows(row.custom)">{{t.edit}}</a>
              <a @click="edit(row, {force: !row.force})">{{row.force ? t.forceOff : t.forceOn}}</a>
              <a @click="toggle($event, row)">{{row.enable ? t.disable : t.enable}}</a>
              <a v-if="row.id!==latest[row.platform]" @click="remove($event, row)">{{t.remove}}</a>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="item_title">{{t.api}}</div>
    <div class="item_info">{{t.apiInfo}}</div>
    <pre class="release_api">GET {{origin}}/x_program_center/jaxrs/apprelease/check/android/build/12</pre>
  </div>
</template>

<script setup>
import {ref, computed} from 'vue';
import {lp, component} from '@o2oa/component';
import {appReleaseAction} from '@/util/acrions';
import CustomFields from './CustomFields.vue';

const t = lp._appRelease;
const origin = window.location.origin;
const empty = (platform)=>({platform, version: '', build: '', notes: '', custom: [], force: false, downloadUrl: ''});

const form = ref(empty('android'));
const source = ref('file');
const apk = ref(null);
const fileNode = ref();
const uploading = ref(false);
const busy = ref(false);
const list = ref([]);
const editing = ref('');
const notes = ref('');
const custom = ref([]);

const useFile = computed(()=>form.value.platform === 'android' && source.value === 'file');
// 与检查更新接口一致: 生效的记录中构建号最大的
const latest = computed(()=>{
  const o = {};
  list.value.filter((row)=>row.enable).forEach((row)=>{
    if (!o[row.platform] || row.build > o[row.platform].build) o[row.platform] = row;
  });
  return Object.fromEntries(Object.entries(o).map(([k, row])=>[k, row.id]));
});

const size = (bytes)=>(bytes / 1024 / 1024).toFixed(1) + ' MB';
const link = (row)=>/^(https?|itms-services):/i.test(row.downloadUrl) ? row.downloadUrl : origin + row.downloadUrl;

const toRows = (o)=>Object.entries(o || {}).map(([name, value])=>({name, value}));
// 名称不正确时提示并返回 null, 没有填写的行忽略
const toCustom = (rows)=>{
  const o = {};
  for (const row of rows) {
    const name = row.name.trim();
    if (!name && !row.value.trim()) continue;
    let error = '';
    if (!/^[\w.-]{1,50}$/.test(name)) error = t.needCustomName;
    else if (Object.prototype.hasOwnProperty.call(o, name)) error = t.sameCustomName.replace('{name}', name);
    if (error) {
      component.notice(error, 'error');
      return null;
    }
    o[name] = row.value;
  }
  return o;
};

// 新版本默认带入当前最新版本的自定义字段, 避免漏填后 App 取不到
let filled = '[]';
const fill = ()=>{
  const row = list.value.find((o)=>o.id === latest.value[form.value.platform]);
  form.value.custom = toRows(row && row.custom);
  filled = JSON.stringify(form.value.custom);
};

const load = async ()=>{
  list.value = await appReleaseAction('list');
  // 已经改过的不覆盖
  if (JSON.stringify(form.value.custom) === filled) fill();
};

const reset = (platform)=>{
  form.value = Object.assign(empty(platform), {notes: form.value.notes, custom: form.value.custom, force: form.value.force});
  apk.value = null;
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

const upload = async ()=>{
  const file = fileNode.value.files[0];
  // 清空后才能再次选择同一个文件
  fileNode.value.value = '';
  if (!file) return;
  apk.value = null;
  uploading.value = true;
  await run(async ()=>{
    const formData = new FormData();
    formData.append('file', file);
    const data = await appReleaseAction('upload', formData, file);
    apk.value = Object.assign(data, {name: file.name});
    form.value.version = data.version || form.value.version;
    form.value.build = data.build || form.value.build;
  });
  uploading.value = false;
};

const publish = ()=>{
  const o = form.value;
  let error = '';
  if (useFile.value && !apk.value) error = t.needFile;
  else if (!useFile.value && !/^(https?|itms-services):\/\/\S+$/i.test(o.downloadUrl.trim())) error = t.needUrl;
  else if (!o.version.trim()) error = t.needVersion;
  else if (!/^[1-9]\d{0,14}$/.test(String(o.build).trim())) error = t.needBuild;
  if (error) return component.notice(error, 'error');
  const fields = toCustom(o.custom);
  if (!fields) return;
  return run(async ()=>{
    await appReleaseAction('publish', {
      platform: o.platform, version: o.version.trim(), build: Number(o.build), notes: o.notes, custom: fields, force: o.force,
      uploadId: useFile.value ? apk.value.uploadId : '', downloadUrl: useFile.value ? '' : o.downloadUrl.trim()
    });
    component.notice(t.published, 'success');
    form.value = empty(o.platform);
    apk.value = null;
    filled = '[]';
    await load();
  });
};

const edit = (row, data)=>run(async ()=>{
  await appReleaseAction('edit', row.id, data);
  editing.value = '';
  component.notice(t.saved, 'success');
  await load();
});

const save = (row)=>{
  const fields = toCustom(custom.value);
  if (fields) return edit(row, {notes: notes.value, custom: fields});
};

const confirm = (e, title, text, row, action)=>{
  return component.confirm('warn', e, title, text.replace('{version}', `${row.version} (${row.build})`), 500, 190, (dlg)=>{
    dlg.close();
    action();
  }, (dlg)=>{
    dlg.close();
  }, null, component.content);
};

const toggle = (e, row)=>{
  if (!row.enable) return edit(row, {enable: true});
  return confirm(e, t.disable, t.disableConfirm, row, ()=>edit(row, {enable: false}));
};

const remove = (e, row)=>{
  // 中间的强制版本删除后, 更旧的 App 不再因为它而强制更新
  const text = t.removeConfirm + (row.enable && row.force ? t.removeForce : '');
  return confirm(e, t.remove, text, row, ()=>run(async ()=>{
    await appReleaseAction('delete', row.id);
    if (editing.value === row.id) editing.value = '';
    component.notice(t.removed, 'success');
    await load();
  }));
};

load();
</script>

<style scoped>
.release_form{
  display: grid;
  grid-template-columns: max-content minmax(0, 520px);
  align-items: center;
  gap: 12px 16px;
  padding: 10px 30px;
  font-size: 14px;
  color: #666666;
}
.release_form button, .release_buttons button{
  margin-left: 0;
}
.release_short{
  width: 200px;
}
.release_file{
  margin-left: 10px;
  word-break: break-all;
}
.release_tip{
  font-size: 12px;
  color: #999999;
}
.release_buttons, .release_table{
  padding: 5px 30px;
}
.release_notes{
  white-space: pre-wrap;
  word-break: break-word;
}
.release_custom{
  margin: 8px 0 4px;
}
.release_actions{
  display: flex;
  flex-wrap: wrap;
  gap: 2px 12px;
}
.release_actions a{
  color: #4a90e2;
  cursor: pointer;
  text-decoration: none;
}
.release_api{
  margin: 5px 30px;
  padding: 12px;
  border-radius: 6px;
  background-color: #f2f6fe;
  white-space: pre-wrap;
  word-break: break-all;
}
.el-tag + .el-tag{
  margin-left: 4px;
}
</style>
