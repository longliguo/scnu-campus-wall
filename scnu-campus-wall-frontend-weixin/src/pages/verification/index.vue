<script setup lang="ts">
import { chooseImages as chooseValidatedImages } from '../../api/image-selection'
import { reactive, shallowRef } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { api } from '../../api/community'
import { showError } from '../../api/client'
import { requireSession } from '../../ui'
import SkyPage from '../../components/SkyPage.vue'
import WallIcon from '../../components/WallIcon.vue'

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
const agreement = shallowRef(false)
const checking = shallowRef(false)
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
  } }, active => { checking.value = active })
}

async function submit() {
  if (pending.value || checking.value || !requireSession()) return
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

function back() {
  if (getCurrentPages().length > 1) uni.navigateBack()
  else uni.reLaunch({ url: '/pages/mine/index' })
}
</script>

<template>
  <SkyPage title="校园认证" fallback="mine" :muted-scenery="step === 2">
    <view class="sky-content wizard">
      <view class="steps sky-card">
        <template v-for="(label, index) in steps" :key="label">
          <view v-if="index" class="step-line" :class="{ filled: index < step }" />
          <view class="step row" :class="{ active: index < step }" :aria-current="step === index + 1 ? 'step' : undefined">
            <view class="step-no">
              <WallIcon v-if="index + 1 < step" name="sheet/check" />
              <text v-else>{{ index + 1 }}</text>
            </view>
            <text>{{ label }}</text>
          </view>
        </template>
      </view>
      <template v-if="step === 1">
        <view class="role-head row between">
          <text>选择你的身份</text>
          <image src="/static/wall/publish/mascot-write.svg" mode="aspectFit" aria-hidden="true" />
        </view>
        <view role="radiogroup" aria-label="身份">
          <button v-for="item in roles" :key="item.code" class="role row" :class="{ chosen: role === item.code }"
            role="radio" :aria-checked="role === item.code" @tap="role = item.code">
            <view class="role-icon" :class="item.code"><WallIcon :name="'account/' + item.code" /></view>
            <text>{{ item.label }}</text>
            <view class="indicator"><WallIcon v-if="role === item.code" name="sheet/check" /></view>
          </button>
        </view>
        <button class="sky-button next" @tap="step = 2">下一步<WallIcon name="chevron" /></button>
      </template>
      <template v-else-if="step === 2">
        <view class="sky-card form">
          <view class="row between form-title">
            <text>个人资料</text>
            <button class="sample" :disabled="pending || checking" @tap="useSample">填入联调样例</button>
          </view>
          <view v-for="field in fields" :key="field.key" class="form-row row">
            <text>{{ field.label }}</text>
            <input v-model="form[field.key]" class="verification-field" :aria-label="field.label"
              :placeholder="'请填写' + field.label" maxlength="32" :disabled="pending || agreement" />
          </view>
        </view>
        <view class="sky-card proof">
          <text class="form-title">认证凭证</text>
          <button class="evidence" :class="{ attached: evidence }" :disabled="pending || checking" @tap="chooseEvidence">
            <image v-if="evidence && evidence !== 'sample'" :src="evidence" mode="aspectFit" aria-label="预览凭证，点击重选" />
            <template v-else-if="evidence"><WallIcon name="audit-approved" /><text>已添加模拟凭证</text></template>
            <template v-else><text class="add-symbol">＋</text><text>录取通知书 / 校园卡 / 学生证</text></template>
          </button>
          <view class="hint row"><WallIcon name="sheet/info" />请使用联调样例。资料和证件样图仅在本机预览。</view>
        </view>
        <view class="row consent">
          <checkbox-group @change="accepted = $event.detail.value.length > 0">
            <label class="row"><checkbox value="demo" color="#076cc4" :checked="accepted" :disabled="pending" />勾选即代表您已阅读并同意</label>
          </checkbox-group>
          <button class="agreement" @tap="agreement = true">《校园墙服务协议》</button>
        </view>
        <view class="sky-actions controls">
          <button class="sky-secondary previous" :disabled="pending" @tap="step = 1"><WallIcon name="chevron" />上一步</button>
          <button class="sky-button submit" :loading="pending" :disabled="pending || checking" @tap="submit">提交认证</button>
        </view>
      </template>
      <view v-else class="sky-card complete">
        <view class="complete-art" aria-hidden="true">
          <image class="fly" src="/static/wall/publish/mascot-fly.svg" mode="aspectFit" />
          <image class="seal" src="/static/wall/account/seal.svg" mode="aspectFit" />
        </view>
        <text class="complete-title">模拟认证完成</text>
        <button class="sky-button" @tap="back">返回个人中心</button>
      </view>
    </view>
    <view v-if="agreement" class="agreement-mask" @touchmove.stop.prevent @tap="agreement = false">
      <view class="agreement-card" role="dialog" aria-modal="true" aria-label="校园墙服务协议" @tap.stop>
        <text class="form-title">校园墙服务协议</text>
        <text class="terms">本地联调版仅模拟认证。请使用示例资料，填写的资料及证件照片只用于当前页面预览。提交时只记录所选身份及同意状态。</text>
        <button class="sky-button" @tap="agreement = false">确定</button>
      </view>
    </view>
  </SkyPage>
</template>

<style scoped>
.wizard .steps { display: flex; align-items: center; justify-content: space-between; min-height: 63px; margin: 1px 0 15px; padding: 0 15px; }
.step { gap: 5px; flex: none; color: #5c728b; font-size: 13px; font-weight: 550; }
.step-no, .indicator { display: grid; place-items: center; width: 22px; height: 22px; border-radius: 50%; background: #eaf1f9; font-size: 12px; font-weight: 700; }
.step.active { color: #076cc4; font-weight: 700; }
.step-no :deep(.wall-icon), .indicator :deep(.wall-icon), .controls :deep(.wall-icon), .hint :deep(.wall-icon), .next :deep(.wall-icon) { width: 16px; height: 16px; }
.step-line { flex: 1; margin: 0 8px; border-top: 1.5px dashed #bdd1e3; }
.filled { border-color: #2986e1; }
.role-head { height: 55px; padding: 0 10px; font-size: 18px; font-weight: 700; }
.role-head image { width: 85px; height: 57px; align-self: flex-end; }
.role { width: 100%; gap: 16px; padding: 11px 19px 11px 15px; border-radius: 18px; color: #192f49; background: #fff; margin: 0 0 14px; box-shadow: 0 0 0 1px #cfe3f6, 0 3px 8px #195f9d0d; font-size: 17px; font-weight: 650; }
.role.chosen { background: linear-gradient(120deg, #fff 25%, #e6f5ff); color: #0665bb; box-shadow: 0 0 0 1.7px #1688ed, 0 4px 11px #198bef16; }
.role-icon { border-radius: 21px; display: grid; place-items: center; width: 66px; height: 66px; background: #e5f4ff; }
.freshman { background: #fff4d9; }
.alumni { background: #f0efff; }
.role-icon :deep(.wall-icon) { width: 62px; height: 62px; }
.indicator { background: white; border: 1px solid #b9ccde; margin-left: auto; }
.active .step-no, .chosen .indicator { background: linear-gradient(140deg, #3aaffb, #0665d6); color: white; border: 0; box-shadow: 0 2px 5px #2274cd30; }
.next { width: calc(100% - 12px); margin: 22px 6px 0; }
.next :deep(.wall-icon) { filter: brightness(0) invert(1); }
.form, .proof { padding: 16px; }
.form { padding-bottom: 7px; }
.form-title { font-size: 16px; line-height: 24px; font-weight: 700; }
.form-row { min-height: 47px; gap: 20px; border-bottom: 1px solid #e6eef7; font-size: 14px; font-weight: 600; }
.form-row:last-child { border-bottom: 0; }
.verification-field { height: 44px; flex: 1; min-width: 0; font-size: 14px; font-weight: 400; }
.sample, .agreement { background: transparent; padding: 0; color: #076cc4; font-size: 13px; font-weight: 650; line-height: 44px; margin: -10px 0; }
.evidence { width: 100%; min-height: 103px; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 6px; margin-top: 11px; border: 1.5px dashed #9fc9ef; color: #076cc4; font-size: 14px; padding: 0; background: #f3f8fe; border-radius: 12px; }
.evidence.attached { background: #e9f8f6; color: #097768; border-color: #86cec1; }
.evidence image { width: 100%; height: 100px; }
.evidence :deep(.wall-icon) { width: 31px; height: 31px; }
.add-symbol { font-size: 27px; line-height: 30px; }
.hint { margin-top: 10px; gap: 6px; color: #4c6883; font-size: 13px; line-height: 1.65; }
.consent { flex-wrap: wrap; margin: 12px 5px; gap: 0; color: #435f7c; font-size: 13px; }
.consent .row { gap: 3px; min-height: 30px; }
.consent checkbox { transform: scale(.8); margin-right: -3px; }
.controls { padding: 0 5px; }
.controls .previous { width: 37%; background: white; color: #076cc4; padding-inline: 6px; }
.previous :deep(.wall-icon) { transform: rotate(180deg); }
.wizard .complete { display: flex; flex-direction: column; align-items: center; padding: 28px 15px 24px; background: radial-gradient(ellipse 170px 150px at 50% 50px, #d9f5ff, transparent), white; }
.complete-art { position: relative; width: 226px; height: 160px; }
.fly { width: 100%; height: 100%; }
.seal { position: absolute; right: 5px; bottom: 4px; width: 79px; height: 79px; }
.complete-title { font-size: 22px; font-weight: 700; line-height: 1.5; margin: 8px 0 28px; }
.agreement-mask { position: fixed; inset: 0; z-index: 25; display: grid; place-items: center; background: #122f5057; }
.agreement-card { width: min(82vw, 338px); border-radius: 20px; padding: 24px; text-align: center; background: #fff; }
.terms { display: block; margin: 14px 0 22px; color: #435f7c; text-align: left; font-size: 14px; line-height: 1.75; }
@media (max-width: 369px) {
  .wizard .steps { padding: 0 9px; }
  .step { gap: 3px; font-size: 12px; }
  .step-line { margin: 0 4px; }
  .consent, .agreement { font-size: 12px; }
}
</style>
