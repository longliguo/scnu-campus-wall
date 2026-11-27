<script setup lang="ts">
import { shallowRef } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { api } from '../../api/community'
import { showError } from '../../api/client'
import { requireSession } from '../../ui'
import WallEmpty from '../../components/WallEmpty.vue'

const content = shallowRef('')
const saving = shallowRef(false)
const section = shallowRef('rules')
const rules = shallowRef(true)
const groups = shallowRef<{ label: string; value: string }[][]>([])
const diagnosticId = 'local-' + Date.now().toString(36)
const policies = [
  { title: '1 违反法律法规', items: ['遵守法律法规和学校规章。', '禁止侵害他人合法权益、煽动暴力、散布谣言或发布违法内容。'] },
  { title: '2 违反校规', items: ['请勿发布代课、代考、作弊等违反学校规定的内容。', '尊重校园生活秩序，禁止冒用学校或他人名义。'] },
  { title: '3 扰乱社区秩序', items: ['请按分类发帖，避免刷屏或反复发布相同内容。', '友善交流，避免人身攻击和泄露未经同意的个人信息。', '发现违规内容可从详情页提交举报。'] },
]

onLoad(options => {
  section.value = options?.section || 'rules'
  if (section.value === 'rules') return
  uni.setNavigationBarColor({ frontColor: '#000000', backgroundColor: '#f3f3f3' })
  uni.setNavigationBarTitle({ title: section.value === 'version' ? '版本信息' : '问题反馈' })
  if (section.value === 'version') loadVersion()
})

function loadVersion() {
  const app = uni.getAppBaseInfo()
  const device = uni.getDeviceInfo()
  const window = uni.getWindowInfo()
  groups.value = [
    [{ label: '基础库版本', value: app.SDKVersion || '—' }, { label: '微信版本', value: app.version || '—' },
      { label: '系统类型', value: device.system || '—' }, { label: '平台', value: device.platform || '—' }],
    [{ label: '设备品牌', value: device.brand || '—' }, { label: '设备型号', value: device.model || '—' },
      { label: '性能等级', value: String('benchmarkLevel' in device ? device.benchmarkLevel ?? '—' : '—') },
      { label: '像素比', value: String(window.pixelRatio) }],
  ]
}

function copy(value: string) {
  uni.setClipboardData({ data: value })
}

function copyVersion() {
  copy(groups.value.flat().map(item => item.label + ' ' + item.value).join('\n'))
}

function permissions() {
  // #ifdef MP-WEIXIN
  uni.getSetting({
    success(result) {
      const status = Object.entries(result.authSetting).map(([key, value]) => key + ' · ' + (value ? '已授权' : '未授权')).join('\n')
      uni.showModal({ title: '微信授权信息', content: status || '暂无授权记录', showCancel: false })
    },
    fail: showError,
  })
  // #endif
  // #ifndef MP-WEIXIN
  uni.showModal({ title: '微信授权信息', content: '当前运行在网页端。', showCancel: false })
  // #endif
}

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
  <view v-if="section === 'version'" class="wall-page version-page">
    <view v-for="(group, index) in groups" :key="index" class="version-group">
      <view v-for="item in group" :key="item.label" class="row between version-row">
        <text>{{ item.label }}</text><text class="version-value">{{ item.value }}</text>
      </view>
    </view>
    <view class="version-group">
      <view class="row version-row"><text>诊断ID</text><text class="version-value">{{ diagnosticId }}</text>
        <button class="copy" @tap="copy(diagnosticId)">复制</button></view>
    </view>
    <view class="row between version-actions">
      <button @tap="permissions">微信授权信息</button><button @tap="copyVersion">复制版本信息</button>
    </view>
  </view>
  <view v-else-if="section === 'rules'" class="wall-page rules-page">
    <view class="rules-header"><view class="row rules-toggle">
      <button :class="{ active: rules }" @tap="rules = true">社区规范</button>
      <button :class="{ active: !rules }" @tap="rules = false">小黑屋</button>
    </view></view>
    <view v-if="rules" class="rules-content">
      <text class="intro">南海华师校园墙致力于为同学提供友善、有序的交流空间。请大家遵守以下社区规范。收到举报或发现违规时，将根据情况处理。</text>
      <text class="rule-title">违规行为的界定如下 👇</text>
      <view v-for="policy in policies" :key="policy.title" class="policy">
        <text class="rule-title">{{ policy.title }}</text>
        <text v-for="(line, index) in policy.items" :key="line" class="rule-item">{{ index + 1 }}. {{ line }}</text>
      </view>
    </view>
    <view v-else class="rules-empty"><WallEmpty label="小黑屋还在建设中，请遵守社区规范~" /></view>
  </view>
  <view v-else class="wall-page feedback-page">
    <textarea v-model="content" class="field multiline" maxlength="1000" placeholder="描述你遇到的问题" />
    <button class="wall-action" :disabled="saving || !content.trim()" @tap="feedback">提交反馈</button>
  </view>
</template>

<style scoped>
.rules-page, .version-page, .feedback-page { min-height: calc(100vh - 44px); }
.rules-header { padding: 27rpx 0; background: #fff; box-shadow: 0 3rpx 8rpx #2221; }
.rules-toggle { width: 70%; padding: 4rpx; gap: 0; margin: 0 auto; background: #ededed; border-radius: 8rpx; }
.rules-toggle button, .rules-toggle uni-button { flex: 1; padding: 12rpx 5rpx; font-weight: 700; font-size: 25rpx; background: transparent; border-radius: 7rpx; }
.rules-toggle .active { background: #fff; }
.rules-content { margin: 24rpx 20rpx; background: #fff; padding: 28rpx; color: #111; font-size: 26rpx; line-height: 1.55; }
.intro { display: block; text-indent: 2em; margin-bottom: 24rpx; }
.rule-title { display: block; font-size: 29rpx; font-weight: 750; }
.policy { margin-top: 23rpx; }
.rule-item { display: block; }
.rules-empty { margin-top: 27vh; }
.version-page { padding: 20rpx 22rpx; }
.version-group { border-radius: 21rpx; background: #fff; overflow: hidden; margin-bottom: 24rpx; }
.version-row { min-height: 101rpx; padding: 11rpx 30rpx; color: #222; border-bottom: 1rpx solid #f4f4f4; }
.version-row:last-child { border-bottom: 0; }
.version-value { margin-left: auto; text-align: right; overflow-wrap: anywhere; }
.copy { color: #12a868; padding: 0; background: transparent; }
.version-actions { padding: 38rpx 17rpx; }
.version-actions button, .version-actions uni-button { background: #f7f7f7; color: #444; padding: 19rpx 25rpx; border-radius: 5rpx; box-shadow: 0 2rpx 9rpx #1111; font-size: 26rpx; }
.feedback-page { padding: 28rpx; }
.feedback-page .wall-action { margin-top: 40rpx; }
</style>
