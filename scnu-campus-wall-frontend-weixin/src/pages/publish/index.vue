<script setup lang="ts">
import { computed, shallowRef } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { api } from '../../api/community'
import { showError } from '../../api/client'
import type { Category } from '../../api/types'
import { requireSession } from '../../ui'
import CategorySheet from '../../components/CategorySheet.vue'
import WallIcon from '../../components/WallIcon.vue'
import WallSheet from '../../components/WallSheet.vue'
import PublishImages from './PublishImages.vue'

let statusBar = 0
let navHeight = 50
// #ifdef MP-WEIXIN
statusBar = uni.getWindowInfo().statusBarHeight || 0
const capsule = uni.getMenuButtonBoundingClientRect()
navHeight = capsule.bottom + capsule.top - 2 * statusBar
// #endif

const limit = 2000
const categories = shallowRef<Category[]>([])
const loadingCategories = shallowRef(false)
const category = shallowRef('')
const content = shallowRef('')
const imageUrls = shallowRef<string[] | null>([])
const contactType = shallowRef('')
const contactAccount = shallowRef('')
const saving = shallowRef(false)

const selected = computed(() => categories.value.find(item => item.code === category.value))
const canPublish = computed(() => !saving.value && !!selected.value && !!content.value.trim()
  && content.value.length <= limit && imageUrls.value !== null)
const contactLabel = computed(() => contactAccount.value ? (contactType.value === 'qq' ? 'QQ' : '微信') + ' ' + contactAccount.value : '去设置')
const sheet = shallowRef<'category' | 'contact' | ''>('')
const draftType = shallowRef('qq')
const draftAccount = shallowRef('')

function back() {
  if (getCurrentPages().length > 1) uni.navigateBack()
  else uni.reLaunch({ url: '/pages/campus/index' })
}

async function loadCategories() {
  if (loadingCategories.value) return
  loadingCategories.value = true
  try {
    categories.value = (await api.categories()).filter(item => item.publishable)
    if (!categories.value.length) uni.showToast({ title: '暂无可发布的分类', icon: 'none' })
  }
  catch (error) { showError(error) }
  finally {
    loadingCategories.value = false
    if (!categories.value.length && sheet.value === 'category') sheet.value = ''
  }
}

onLoad(options => {
  category.value = options?.category || ''
  void loadCategories()
})

function showCategories() {
  sheet.value = 'category'
  if (!categories.value.length) void loadCategories()
}

function selectCategory(code: string) {
  category.value = code
  sheet.value = ''
}

function editContact() {
  draftType.value = contactType.value || 'qq'
  draftAccount.value = contactAccount.value
  sheet.value = 'contact'
}

function selectContact(type: string) {
  if (draftType.value !== type) draftAccount.value = ''
  draftType.value = type
}

function saveContact() {
  const account = draftAccount.value.trim()
  if (account && !(draftType.value === 'qq' ? /^[0-9]{5,15}$/ : /^[a-zA-Z0-9_-]{4,32}$/).test(account)) {
    uni.showToast({ title: '请输入有效的微信或 QQ 联系方式', icon: 'none' })
    return
  }
  contactType.value = account ? draftType.value : ''
  contactAccount.value = account
  sheet.value = ''
}

async function publish() {
  if (!canPublish.value || !imageUrls.value || !requireSession()) return
  saving.value = true
  try {
    const post = await api.publish({
      category: category.value, content: content.value, images: imageUrls.value,
      contactType: contactType.value, contactAccount: contactAccount.value,
    })
    if (post.status === 'REJECTED') { uni.showToast({ title: post.reason || '内容未通过审核', icon: 'none' }); return }
    if (post.status !== 'APPROVED') {
      uni.showToast({ title: '已提交，等待审核', icon: 'none' })
      await uni.redirectTo({ url: '/pages/activity/index?kind=posts' })
      return
    }
    uni.setStorageSync('campus-wall-category', category.value)
    uni.setStorageSync('campus-wall-feed-dirty', true)
    await uni.redirectTo({ url: `/pages/post/index?id=${post.resourceId}` })
  } catch (error) { showError(error) }
  finally { saving.value = false }
}
</script>

<template>
  <view class="wall-page publish-page">
    <view class="publish-header" :style="{ paddingTop: statusBar + 'px' }">
      <image class="sky" src="/static/wall/campus/sky.svg" mode="scaleToFill" aria-hidden="true" />
      <view class="navigation" :style="{ height: navHeight + 'px' }">
        <button class="back" aria-label="返回" :disabled="saving" @tap="back"><view class="back-icon" /></button>
        <text class="nav-title">发布帖子</text>
        <image class="spark" src="/static/wall/campus/spark.svg" mode="aspectFit" aria-hidden="true" />
      </view>
      <image class="mascot" :src="saving ? '/static/wall/publish/mascot-fly.svg' : '/static/wall/publish/mascot-write.svg'"
        mode="widthFix" aria-hidden="true" />
    </view>
    <view class="panel editor">
      <textarea v-model="content" class="post-draft" :maxlength="limit" :disabled="saving" :cursor-spacing="110"
        aria-label="帖子正文" placeholder="今天想和大家分享什么？" placeholder-style="color:#5f758c" />
      <view class="counter">{{ content.length }} / {{ limit }}</view>
      <PublishImages :disabled="saving" @change="imageUrls = $event" />
    </view>
    <view class="panel options">
      <button class="form-row row" :disabled="saving" @tap="showCategories">
        <WallIcon name="publish/category" /><text>帖子分类</text>
        <text class="value" :class="{ category: selected }">{{ selected ? '# ' + selected.label : '请选择分类' }}</text>
        <WallIcon name="chevron" />
      </button>
      <button class="form-row row" :disabled="saving" @tap="editContact">
        <WallIcon name="publish/contact" /><text>联系方式</text><text class="optional">选填</text>
        <text class="value">{{ contactLabel }}</text><WallIcon name="chevron" />
      </button>
    </view>
    <view class="campus-view" aria-hidden="true">
      <image class="scenery" src="/static/wall/publish/panorama.svg" mode="scaleToFill" />
    </view>
    <view class="wall-fixed publish-bar">
      <view class="rule-note row"><WallIcon name="publish/rules" />请遵守社区规范，勿重复发帖</view>
      <button class="submit row" :class="{ saving }" :loading="saving" :disabled="!canPublish" @tap="publish">
        <WallIcon v-if="!saving" name="campus/plane" />
        <text>{{ saving ? '发布中…' : '发布' }}</text>
      </button>
    </view>
    <CategorySheet v-if="sheet === 'category'" title="选择帖子分类" :categories="categories" :active="category"
      :loading="loadingCategories" @select="selectCategory" @close="sheet = ''" />
    <WallSheet v-if="sheet === 'contact'" title="选择联系方式" art="mascot/contact" hide-close @close="sheet = ''">
      <view class="contact-fields">
        <view class="channels" role="radiogroup" aria-label="联系方式">
          <button v-for="item in [{ code: 'wechat', label: '微信' }, { code: 'qq', label: 'QQ' }]"
            :key="item.code" class="contact-choice row" :class="{ chosen: draftType === item.code }"
            role="radio" :aria-checked="draftType === item.code" @tap="selectContact(item.code)">
            <WallIcon :name="'sheet/' + item.code" /><text>{{ item.label }}</text>
            <view class="check"><WallIcon v-if="draftType === item.code" name="sheet/check" /></view>
          </button>
        </view>
        <text class="account-title">联系账号</text>
        <view class="account-field row">
          <WallIcon name="sheet/account" />
          <input v-model="draftAccount" class="account-input" :maxlength="draftType === 'qq' ? 15 : 32"
            :placeholder="draftType === 'qq' ? '请输入QQ账号' : '请输入微信账号'" :cursor-spacing="84"
            aria-label="联系账号" confirm-type="done" @confirm="saveContact" />
        </view>
        <view class="sky-actions contact-actions">
          <button class="sky-secondary cancel" @tap="sheet = ''">取消</button><button class="sky-button" @tap="saveContact">确定</button>
        </view>
      </view>
    </WallSheet>
  </view>
</template>

<style scoped>
.publish-page { display: flex; flex-direction: column; min-height: 100vh; padding-bottom: calc(103px + env(safe-area-inset-bottom)); color: #1d3049; background: linear-gradient(0deg, #deeffe, #eaf4fc 58%); }
.publish-header { position: relative; padding-bottom: 12px; background: linear-gradient(#359ffd 45%, #8cdbfa 84%, #eaf4fc); }
.sky { position: absolute; bottom: 0; width: 100%; height: 100%; max-height: 83px; pointer-events: none; }
.publish-header::before { content: ''; position: absolute; z-index: 1; bottom: 0; width: 100%; height: 24px; background: linear-gradient(transparent, #eaf4fc); pointer-events: none; }
.navigation { position: relative; z-index: 2; display: flex; align-items: center; justify-content: center; }
.back, .back[disabled] { position: absolute; left: 6px; width: 44px; height: 44px; background: transparent; padding: 6px; border-radius: 50%; }
.back-icon { width: 32px; height: 32px; border-radius: 50%; background: #fffffff2; display: flex; align-items: center; justify-content: center; box-shadow: 0 1px 4px #1c6cab1c; }
.back-icon::after { content: ''; width: 10px; height: 10px; border-left: 2px solid #194a78; border-bottom: 2px solid #194a78; transform: translateX(2px) rotate(45deg); }
.nav-title { font-size: min(6.15vw, 24px); font-weight: 900; letter-spacing: .02em; color: white; transform: skew(-8deg) rotate(-3deg); text-shadow: -2px 0 #196ebd, 2px 0 #196ebd, 0 -2px #196ebd, 0 3px #165fa6; }
@supports (paint-order: stroke fill) {
  .nav-title { paint-order: stroke fill; -webkit-text-stroke: 4px #196ebd; filter: drop-shadow(0 1.8px 0 #165fa6); text-shadow: 0 1px #176ab6; }
}
.spark { position: absolute; width: 17px; height: 17px; left: 64%; bottom: 5px; }
/* 两个动作的手沿都在 144 高的画布第 116 行。 */
.mascot { position: absolute; z-index: 3; bottom: 0; left: clamp(49px, 12.95vw, 61px); width: min(22.15vw, 96px); height: auto; transform: translateY(19.444%); pointer-events: none; }

.panel { margin: 0 12px; padding: 0 17px; background: #fff; border-radius: 18px; box-shadow: 0 2px 6px #2e6c9c0f, 0 0 0 1px #cfe4f6; }
.editor { padding-top: 20px; padding-bottom: 18px; }
.post-draft { display: block; width: 100%; height: 128px; color: #1d3049; font-size: 16px; letter-spacing: .01em; line-height: 1.8; caret-color: #1177d2; }
.counter { padding-bottom: 10px; line-height: 20px; text-align: right; color: #5c718b; font-size: 13px; border-bottom: 1px solid #e2edf7; }
.options { margin-top: 12px; }
.form-row { width: 100%; height: 57px; padding: 0; gap: 9px; border-radius: 0; font-size: 15px; line-height: 1.4; font-weight: 600; }
.form-row, .form-row[disabled] { background: #fff; color: #1d3049; }
.form-row + .form-row { border-top: 1px solid #e2edf7; }
.form-row text { white-space: nowrap; }
.form-row :deep(.wall-icon) { width: 21px; height: 21px; }
.form-row :deep(.wall-icon:last-child) { width: 16px; height: 16px; }
.optional { color: #5c718b; font-weight: 400; font-size: 12px; margin-left: -2px; }
.value { margin-left: auto; min-width: 0; overflow: hidden; text-overflow: ellipsis; font-size: 14px; color: #5c718b; font-weight: 400; }
.category { padding: 5px 10px; border-radius: 8px; background: #e9f5ff; color: #076dc2; font-weight: 600; }
.campus-view { position: relative; flex: 1 0 12px; container-type: size; overflow: hidden; pointer-events: none; }
.scenery { position: absolute; bottom: 0; width: 100%; height: 100%; max-height: min(42.73vw, 222px); opacity: .58; }
@container (max-height: 120px) { .scenery { display: none; } }

.publish-bar { z-index: 4; bottom: 0; padding: 0 20px calc(14px + env(safe-area-inset-bottom)); background: #fff; box-shadow: 0 -2px 9px #4271a514; }
.rule-note { height: 40px; justify-content: center; gap: 5px; color: #5c718b; font-size: 12px; }
.rule-note :deep(.wall-icon) { width: 15px; height: 15px; }
.submit { width: 100%; height: 49px; border-radius: 25px; color: #fff; background: linear-gradient(114deg, #0e7de0, #0563d0 86%); box-shadow: 0 5px 12px #176edc34; gap: 8px; justify-content: center; font-size: 17px; font-weight: 700; letter-spacing: 1px; }
.submit :deep(.wall-icon) { width: 25px; height: 21px; }
.submit[disabled] { background: #dcecfb; color: #476584; box-shadow: none; }
.submit[disabled] :deep(.wall-icon) { opacity: .67; filter: saturate(.6); }
.submit.saving { color: #fff; background: linear-gradient(114deg, #167bd4, #1e6ac6); }

@media (max-width: 365px) {
  .mascot { width: 21vw; left: max(47.5px, 13.7vw); }
  .spark { width: 12px; }
  .panel { padding-left: 14px; padding-right: 14px; }
  .post-draft { font-size: 15px; line-height: 1.55; }
  .form-row { gap: 6px; font-size: 14px; }
  .category { padding: 4px 6px; }
}
@media (max-height: 755px) {
  .editor { padding-top: 16px; padding-bottom: 16px; }
  .post-draft { height: 112px; }
  .form-row { height: 53px; }
}
@media (max-height: 680px) {
  .editor { padding: 13px 14px; }
  .post-draft { height: 94px; }
  .counter { padding-bottom: 4px; }
  .form-row { height: 48px; }
}

.contact-fields { padding: 0 1px 4px; }
.channels { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; }
.contact-choice { width: 100%; min-height: 58px; padding: 0 15px 0 13px; gap: 8px; font-size: 16px; font-weight: 650; border-radius: 16px; background: #fff; color: #18334f; box-shadow: 0 0 0 1px #d7e7f5, 0 2px 5px #135f8b0b; }
.contact-choice :deep(.wall-icon) { width: 34px; height: 34px; }
.check { flex: none; display: grid; place-items: center; margin-left: auto; width: 19px; height: 19px; border: 1px solid #b4cadd; border-radius: 50%; background: #fff; }
.contact-choice.chosen { background: #e9f6ff; box-shadow: 0 0 0 1.6px #0782e6, 0 3px 9px #1885ec18; color: #005ca8; }
.chosen .check { background: #0576d7; border-color: #0576d7; }
.check :deep(.wall-icon) { width: 16px; height: 16px; }
.account-title { display: block; margin: 16px 0 9px 2px; font-size: 14px; line-height: 1.45; font-weight: 650; }
.account-field { height: 48px; gap: 11px; padding: 0 13px; background: #f5f9fd; border: 1px solid #d7e7f5; border-radius: 13px; }
.account-field:focus-within { border-color: #2189e9; }
.account-field :deep(.wall-icon) { width: 23px; height: 23px; }
.account-input { flex: 1; min-width: 0; height: 44px; font-size: 15px; }
.contact-actions { margin-top: 21px; }
</style>
