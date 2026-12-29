<script setup lang="ts">
import { shallowRef } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import SkyPage from '../../components/SkyPage.vue'
import WallEmpty from '../../components/WallEmpty.vue'
import VersionInfo from './VersionInfo.vue'
import FeedbackForm from './FeedbackForm.vue'

const titles = { rules: '社区规范与小黑屋', version: '版本信息', feedback: '问题反馈' }
const section = shallowRef<keyof typeof titles>('rules')
const rules = shallowRef(true)
const policies = [
  { title: '违反法律法规', items: ['遵守法律法规和学校规章。', '禁止侵害他人合法权益、煽动暴力、散布谣言或发布违法内容。'] },
  { title: '违反校规', items: ['请勿发布代课、代考、作弊等违反学校规定的内容。', '尊重校园生活秩序，禁止冒用学校或他人名义。'] },
  { title: '扰乱社区秩序', items: ['请按分类发帖，避免刷屏或反复发布相同内容。', '友善交流，避免人身攻击和泄露未经同意的个人信息。', '发现违规内容可从详情页提交举报。'] },
]

onLoad(options => {
  const name = options?.section
  section.value = name === 'feedback' || name === 'version' ? name : 'rules'
})
</script>

<template>
  <SkyPage :title="titles[section]" fallback="mine" :muted-scenery="section === 'rules' && rules">
    <view class="sky-content">
      <VersionInfo v-if="section === 'version'" />
      <FeedbackForm v-else-if="section === 'feedback'" />
      <view v-else class="rules-page">
        <view class="rules-toggle row" role="tablist">
          <button role="tab" :aria-selected="rules" :class="{ active: rules }" @tap="rules = true">社区规范</button>
          <button role="tab" :aria-selected="!rules" :class="{ active: !rules }" @tap="rules = false">小黑屋</button>
        </view>
        <template v-if="rules">
          <view class="sky-card intro row">
            <text>南海华师校园墙致力于为同学提供友善、有序的交流空间。收到举报或发现违规时，将根据情况处理。</text>
            <image class="writer" src="/static/wall/publish/mascot-write.svg" mode="aspectFit" aria-hidden="true" />
          </view>
          <view v-for="(policy, index) in policies" :key="policy.title" class="sky-card policy">
            <view class="row rule-title"><text class="index">0{{ index + 1 }}</text>{{ policy.title }}</view>
            <view v-for="line in policy.items" :key="line" class="rule-item">{{ line }}</view>
          </view>
        </template>
        <view v-else class="rules-empty">
          <WallEmpty scene="room" label="小黑屋还在建设中" />
          <text>请遵守社区规范，友善交流哦~</text>
        </view>
      </view>
    </view>
  </SkyPage>
</template>

<style scoped>
.rules-toggle { gap: 0; padding: 4px; margin: 3px 0 13px; background: #ffffffb5; box-shadow: 0 0 0 1px #ccdeef; border-radius: 15px; }
.rules-toggle button { flex: 1; padding: 0; line-height: 40px; font-size: 15px; font-weight: 500; color: #546d88; background: transparent; border-radius: 12px; }
.rules-toggle .active { color: white; font-weight: 650; background: linear-gradient(110deg, #138dec, #0564c9); box-shadow: 0 2px 6px #116cbc26; }
.rules-page .intro { gap: 11px; padding: 15px 12px 15px 15px; line-height: 1.72; background: linear-gradient(103deg, #fff 55%, #e4f6ff); color: #294966; font-size: 14px; }
.writer { flex: none; width: min(23vw, 88px); height: 73px; }
.policy { padding: 15px 16px 14px; }
.rule-title { font-size: 16px; font-weight: 700; margin-bottom: 8px; gap: 8px; }
.index { background: #e6f4ff; color: #026dc6; border-radius: 7px; width: 25px; line-height: 25px; text-align: center; font-weight: 700; font-size: 14px; }
.rule-item { position: relative; padding-left: 18px; margin-top: 4px; line-height: 1.65; color: #3c5875; font-size: 14px; }
.rule-item::before { content: ''; position: absolute; top: 9px; left: 3px; width: 5px; height: 5px; border-radius: 50%; background: #4799d9; }
.rules-empty { margin-top: 10vh; text-align: center; font-size: 14px; color: #536e8a; }
.rules-empty :deep(.wall-empty) { color: #192f49; gap: 20px; font-size: 18px; font-weight: 700; margin-bottom: 7px; }
</style>
