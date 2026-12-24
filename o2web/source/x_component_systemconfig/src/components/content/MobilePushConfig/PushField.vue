<template>
  <div>
    <div class="push_label">{{label}}</div>
    <el-input :model-value="modelValue" :type="multiline ? 'textarea' : 'text'" :autosize="multiline ? {minRows: 4} : false"
              :disabled="disabled" @update:model-value="(v)=>$emit('update:modelValue', v)" @focus="(e)=>$emit('focus', e)"/>
  </div>
</template>

<script setup>
defineProps({
  label: String,
  modelValue: {type: [String, Number], default: ''},
  multiline: {type: Boolean, default: false},
  disabled: {type: Boolean, default: false}
});
defineEmits(['update:modelValue', 'focus']);
</script>

<style scoped>
.push_label{
  margin: 14px 0 6px;
  font-size: 14px;
  font-weight: bold;
  color: #666666;
}
</style>
