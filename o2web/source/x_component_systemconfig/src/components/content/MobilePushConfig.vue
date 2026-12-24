<template>
  <div class="systemconfig_area">
    <div class="systemconfig_title">{{lp.pushConfig}}</div>

    <div class="systemconfig_tab_area">
      <el-tabs tab-position="right">
        <el-tab-pane :label="lp._pushChannel.jpush" lazy>
          <JpushConfig></JpushConfig>
        </el-tab-pane>
        <el-tab-pane :label="lp._pushChannel.connect" lazy>
          <ConnectConfig v-if="state" :state="state" @reload="load"></ConnectConfig>
        </el-tab-pane>
        <el-tab-pane label="Telegram" lazy>
          <EventConfig v-if="state" channel="telegram" :state="state" @reload="load"></EventConfig>
        </el-tab-pane>
        <el-tab-pane label="FCM" lazy>
          <EventConfig v-if="state" channel="fcm" :state="state" @reload="load"></EventConfig>
        </el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>

<script setup>
import {ref} from 'vue';
import {lp} from '@o2oa/component';
import {pushChannelAction} from '@/util/acrions';
import JpushConfig from './MobilePushConfig/JpushConfig.vue';
import ConnectConfig from './MobilePushConfig/ConnectConfig.vue';
import EventConfig from './MobilePushConfig/EventConfig.vue';

const state = ref();

const load = async ()=>{
  state.value = await pushChannelAction('getConfig');
};
load();
</script>

<style scoped>
</style>
