<script setup lang="ts">
import { shallowRef } from 'vue'
import { api } from '../../api/community'
import { showError } from '../../api/client'
import { requireSession } from '../../ui'

const content = shallowRef('')
const saving = shallowRef(false)

async function feedback() {
  if (!content.value.trim() || saving.value || !requireSession()) return
  saving.value = true
  try {
    await api.feedback(content.value)
    content.value = ''
    uni.showToast({ title: '反馈已记录', icon: 'none' })
  } catch (error) { showError(error) }
  finally { saving.value = false }
}
</script>

<template>
  <view class="feedback-page">
    <view class="sky-card letter">
      <image class="clouds" src="/static/wall/sheet/clouds.svg" mode="scaleToFill" aria-hidden="true" />
      <view class="letter-head">
        <image class="trail" src="/static/wall/sheet/trail.svg" mode="aspectFit" aria-hidden="true" />
        <text class="sky-mark">问题描述</text>
        <text class="instruction">请写下操作步骤和出现的问题</text>
        <image class="writer" src="/static/wall/publish/mascot-write.svg" mode="aspectFit" aria-hidden="true" />
      </view>
      <view class="letter-box">
        <textarea v-model="content" class="description" maxlength="1000" placeholder="描述你遇到的问题…"
          placeholder-style="color:#627e99" :disabled="saving" :cursor-spacing="72" aria-label="问题描述" />
        <view class="letter-foot row between">
          <image class="stamp" src="/static/wall/sheet/mail.svg" mode="aspectFit" aria-hidden="true" />
          <text class="limit"><text class="amount">{{ content.length }}</text> / 1000</text>
        </view>
      </view>
    </view>
    <button class="sky-button submit" :disabled="saving || !content.trim()" :loading="saving" @tap="feedback">提交反馈</button>
  </view>
</template>

<style scoped>
.feedback-page .letter { position: relative; overflow: hidden; background: linear-gradient(transparent 3%, #fff 27%), linear-gradient(110deg, #e4f5ff, #a9e1ff); padding: 0 13px 16px; }
.clouds { position: absolute; left: 0; top: 0; width: 100%; height: 106px; pointer-events: none; }
.letter-head { position: relative; min-height: 78px; display: flex; flex-direction: column; align-items: flex-start; justify-content: center; gap: 4px; padding: 4px 0 0 4px; }
.sky-mark { font-size: 19px; }
.instruction { color: #425f79; font-size: 13px; line-height: 20px; }
.trail { position: absolute; top: 12px; right: 84px; width: min(36vw, 137px); height: 39px; opacity: .77; }
.writer { position: absolute; right: 0; bottom: 0; width: min(28vw, 112px); height: 77px; }
.letter-box { position: relative; border-radius: 13px; background: linear-gradient(168deg, #fff 10%, #f9fcff); box-shadow: inset 0 0 0 1.3px #c5dff2; padding: 9px 15px 10px; overflow: hidden; }
.letter-box:focus-within { box-shadow: inset 0 0 0 1.3px #61adef, 0 0 0 2px #f1f8ff; }
.description { display: block; width: 100%; height: 189px; line-height: 27px; font-size: 15px; color: #193752; background: repeating-linear-gradient(transparent 0 26px, #dfebf7 26px 27px); }
.letter-foot { margin-top: 5px; }
.stamp { opacity: .55; width: 75px; height: 35px; }
.limit { color: #526f8b; font-size: 12.5px; font-variant-numeric: tabular-nums; }
.amount { color: #116bb6; font-weight: 650; font-size: 14px; }
.letter-box::after { content: ''; position: absolute; bottom: 0; left: 0; right: 0; height: 4px; background: repeating-linear-gradient(-56deg, #479ce4 0 11px, transparent 11px 21px, #fc8b75 21px 32px, transparent 32px 42px); opacity: .73; }
.submit { width: calc(100% - 14px); margin: 21px 7px 0; }
@media (max-width: 354px) {
  .writer { width: 24vw; }
  .trail { right: 60px; width: 29vw; }
  .instruction { font-size: 12px; }
}
</style>
