<script setup lang="ts">
import { chooseImages as chooseValidatedImages } from '../../api/image-selection'
import { reactive, shallowRef } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { api } from '../../api/community'
import { showError } from '../../api/client'
import { requireSession } from '../../ui'

const roles = [{ code: 'student', label: '在校生' }, { code: 'freshman', label: '新生' }, { code: 'alumni', label: '毕业校友' }]
const steps = ['选择身份', '完善资料', '认证完成']
const fields = [
  { key: 'name', label: '姓名' }, { key: 'studentNo', label: '学号' },
  { key: 'grade', label: '年级' }, { key: 'major', label: '专业' },
] as const
const form = reactive({ name: '', studentNo: '', grade: '', major: '' })
const role = shallowRef('student')
const step = shallowRef(1)
const accepted = shallowRef(false)
const pending = shallowRef(false)
const evidence = shallowRef('')

onLoad(async () => {
  try {
    const profile = await api.mine()
    if (profile.verification === 'verified') { role.value = profile.role; step.value = 3 }
  } catch (error) { showError(error) }
})

function useSample() {
  Object.assign(form, { name: '南海测试同学', studentNo: 'DEMO-001', grade: '联调年级', major: '联调专业' })
  evidence.value = 'sample'
}

function chooseEvidence() {
  chooseValidatedImages({ count: 1, sizeType: ['compressed'], success(result) {
    evidence.value = typeof result.tempFilePaths === 'string' ? result.tempFilePaths : result.tempFilePaths[0] || ''
  } })
}

function agreement() {
  uni.showModal({
    title: '校园墙服务协议',
    content: '本地联调版仅模拟认证。请使用示例资料，填写的资料及证件照片只用于当前页面预览。提交时只记录所选身份及同意状态。',
    showCancel: false,
  })
}

async function submit() {
  if (pending.value || !requireSession()) return
  if (!fields.every(field => form[field.key].trim()) || !evidence.value || !accepted.value) {
    uni.showToast({ title: '请完善示例资料并勾选协议', icon: 'none' })
    return
  }
  pending.value = true
  try {
    await api.verify(role.value)
    uni.setStorageSync('campus-wall-feed-dirty', true)
    evidence.value = ''
    Object.assign(form, { name: '', studentNo: '', grade: '', major: '' })
    step.value = 3
  } catch (error) { showError(error) }
  finally { pending.value = false }
}

function back() { uni.navigateBack() }
</script>

<template>
  <view class="wall-page verification">
    <view class="wizard">
      <view class="steps">
        <template v-for="(label, index) in steps" :key="label">
          <text :class="{ active: index + 1 <= step }">{{ index + 1 }}.{{ label }}</text>
          <text v-if="index < steps.length - 1">›</text>
        </template>
      </view>
      <view class="panel">
        <template v-if="step === 1">
          <button v-for="item in roles" :key="item.code" class="role row between"
            :class="{ chosen: role === item.code }" @tap="role = item.code">
            <text>{{ item.label }}</text><text class="indicator">{{ role === item.code ? '✓' : '○' }}</text>
          </button>
          <button class="wall-action next" @tap="step = 2">♢ 下一步</button>
        </template>
        <template v-else-if="step === 2">
          <input v-for="field in fields" :key="field.key" v-model="form[field.key]" class="verification-field"
            :placeholder="field.label" maxlength="32" :disabled="pending" />
          <text class="hint">请使用联调样例。录取通知书、校园卡或学生证的样图只在本机预览。</text>
          <button class="evidence" :disabled="pending" @tap="chooseEvidence">
            <image v-if="evidence && evidence !== 'sample'" :src="evidence" mode="aspectFit" />
            <template v-else><text class="add-symbol">{{ evidence ? '✓' : '＋' }}</text><text>{{ evidence ? '已添加模拟凭证' : '录取通知书/校园卡/学生证' }}</text></template>
          </button>
          <button class="sample" :disabled="pending" @tap="useSample">填入联调样例</button>
          <view class="row consent">
            <checkbox-group @change="accepted = $event.detail.value.length > 0">
              <label class="row"><checkbox value="demo" :checked="accepted" />勾选即代表您已阅读并同意</label>
            </checkbox-group>
            <button class="agreement" @tap="agreement">《校园墙服务协议》</button>
          </view>
          <view class="row controls">
            <button class="wall-action previous" :disabled="pending" @tap="step = 1">‹ 上一步</button>
            <button class="wall-action" :loading="pending" :disabled="pending" @tap="submit">♢ 提交认证</button>
          </view>
        </template>
        <view v-else class="complete">
          <text class="complete-check">✓</text><text class="complete-title">模拟认证完成</text>
          <button class="wall-action" @tap="back">返回个人中心</button>
        </view>
      </view>
    </view>
  </view>
</template>

<style scoped>
.verification { min-height: calc(100vh - 44px); padding: 28rpx; background: var(--wall-background); }
.wizard { border-radius: 14rpx; padding: 0 23rpx 28rpx; background: var(--wall-primary); }
.steps { display: flex; justify-content: space-between; align-items: center; min-height: 92rpx; padding: 0 6rpx; color: #d6e2ff; font-size: 26rpx; }
.steps .active { color: #fff; font-weight: 750; }
.panel { min-height: 1100rpx; border-radius: 12rpx; padding: 42rpx 29rpx 38rpx; background: #fff; }
.role { min-height: 155rpx; width: 100%; margin: 15rpx 0 47rpx; padding: 0 37rpx; background: #f1f1f1; color: #777; font-size: 30rpx; font-weight: 750; border-radius: 7rpx; }
.role.chosen { background: var(--wall-primary); color: #fff; box-shadow: 0 6rpx 13rpx #00184458; }
.indicator { font-size: 26rpx; }
.next { margin-top: 178rpx; width: 375rpx; min-height: 94rpx; }
.verification-field { display: block; width: 100%; height: 79rpx; padding: 0 27rpx; margin-bottom: 22rpx; border: 1rpx solid #efefef; border-radius: 6rpx; font-size: 28rpx; }
.hint { display: block; margin: 0 7rpx 31rpx; color: #777; font-size: 21rpx; line-height: 1.5; }
.evidence { width: 100%; height: 221rpx; display: flex; flex-direction: column; align-items: center; justify-content: center; background: #f1f1f1; color: #777; font-size: 23rpx; padding: 0; }
.evidence image { width: 100%; height: 100%; }
.add-symbol { font-size: 40rpx; }
.sample, .agreement { background: transparent; color: var(--wall-primary); padding: 10rpx 4rpx; font-size: 22rpx; }
.sample { margin: 8rpx auto; }
.consent { flex-wrap: wrap; justify-content: center; gap: 0; margin: 24rpx 0 49rpx; color: #333; font-size: 21rpx; }
.consent .row { gap: 4rpx; }
.consent checkbox { transform: scale(.65); margin-right: -7rpx; }
.controls { gap: 26rpx; }
.controls .wall-action { min-height: 91rpx; width: auto; flex: 2; }
.controls .previous { flex: 1; }
.complete { display: flex; flex-direction: column; align-items: center; gap: 32rpx; padding-top: 195rpx; }
.complete-check { color: #1ba871; font-size: 66rpx; }
.complete-title { color: #172439; font-size: 35rpx; font-weight: 700; }
</style>
