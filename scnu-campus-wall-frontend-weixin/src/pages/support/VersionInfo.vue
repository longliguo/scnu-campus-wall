<script setup lang="ts">
import { showError } from '../../api/client'
import WallIcon from '../../components/WallIcon.vue'

const diagnosticId = 'local-' + Date.now().toString(36)
const groups = readVersion()

function readVersion() {
  const app = uni.getAppBaseInfo()
  const device = uni.getDeviceInfo()
  const window = uni.getWindowInfo()
  return [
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
  copy(groups.flat().map(item => item.label + ' ' + item.value).join('\n'))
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
</script>

<template>
  <view class="version-page">
    <view v-for="(group, index) in groups" :key="index" class="sky-card version-group">
      <view v-for="item in group" :key="item.label" class="row between version-row">
        <text>{{ item.label }}</text><text class="version-value">{{ item.value }}</text>
      </view>
    </view>
    <view class="sky-card version-group">
      <view class="row version-row">
        <text>诊断 ID</text><text class="version-value">{{ diagnosticId }}</text>
        <button class="copy row" aria-label="复制诊断 ID" @tap="copy(diagnosticId)"><WallIcon name="account/copy" />复制</button>
      </view>
    </view>
    <view class="version-actions row">
      <button class="sky-secondary" @tap="permissions"><WallIcon name="account/rules" />微信授权信息</button>
      <button class="sky-secondary" @tap="copyVersion"><WallIcon name="account/copy" />复制版本信息</button>
    </view>
  </view>
</template>

<style scoped>
.version-group { padding: 6px 16px; }
.version-row { min-height: 48px; padding: 6px 0; color: #192f49; font-size: 14px; font-weight: 600; }
.version-row + .version-row { border-top: 1px solid #e9f2fa; }
.version-value { flex: 1; min-width: 0; margin-left: auto; text-align: right; overflow-wrap: anywhere; color: #51708c; font-weight: 400; }
.copy { flex: none; min-height: 32px; padding: 0 9px; border-radius: 18px; background: #e6f4ff; color: #076cc4; font-size: 13px; }
.version-actions { margin: 18px 1px 0; gap: 11px; }
.version-actions button { flex: 1; min-width: 0; padding: 6px; font-size: 14px; color: #076cc4; background: #fff; }
.version-page :deep(.wall-icon) { width: 17px; height: 17px; }
@media (max-width: 354px) {
  .version-actions button { font-size: 13px; }
  .version-group { padding-inline: 12px; }
}
</style>
