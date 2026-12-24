<template>
  <div class="custom_fields">
    <div class="custom_row" v-for="(row, i) in rows" :key="i">
      <el-input v-model="row.name" class="custom_name" :placeholder="t.customName" :aria-label="t.customName" maxlength="50"/>
      <el-input v-model="row.value" type="textarea" :autosize="{minRows: 1, maxRows: 8}" :placeholder="t.customValue" :aria-label="t.customValue" maxlength="5000"/>
      <a @click="rows.splice(i, 1)">{{t.customRemove}}</a>
    </div>
    <a @click="rows.push({name: '', value: ''})">+ {{t.customAdd}}</a>
  </div>
</template>

<script setup>
import {lp} from '@o2oa/component';

// 直接修改传入的数组
defineProps({rows: {type: Array, required: true}});
const t = lp._appRelease;
</script>

<style scoped>
.custom_row{
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin-bottom: 8px;
}
.custom_name{
  flex: 0 0 38%;
}
.custom_fields a{
  color: #4a90e2;
  cursor: pointer;
  font-size: 14px;
  line-height: 32px;
  white-space: nowrap;
}
</style>
