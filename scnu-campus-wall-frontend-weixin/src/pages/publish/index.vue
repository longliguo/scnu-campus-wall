<script setup lang="ts">
import { chooseImages as chooseValidatedImages } from '../../api/image-selection'
import { computed, ref, shallowRef } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { api } from '../../api/community'
import { showError, upload } from '../../api/client'
import type { Category } from '../../api/types'
import { requireSession } from '../../ui'
import CategorySheet from '../../components/CategorySheet.vue'
import WallIcon from '../../components/WallIcon.vue'
import WallSheet from '../../components/WallSheet.vue'

const categories = shallowRef<Category[]>([])
const category = shallowRef('')
const content = shallowRef('')
const images = ref<{ path: string; url: string; uploading: boolean }[]>([])
const uploading = computed(() => images.value.some(image => image.uploading))
const contactType = shallowRef('')
const contactAccount = shallowRef('')
const saving = shallowRef(false)

const label = computed(() => categories.value.find(item => item.code === category.value)?.label || '请选择分类')
const contactLabel = computed(() => contactAccount.value ? (contactType.value === 'qq' ? 'QQ' : '微信') + ' ' + contactAccount.value : '去设置')
const sheet = shallowRef<'category' | 'contact' | ''>('')
const draftType = shallowRef('qq')
const draftAccount = shallowRef('')

async function loadCategories() {
  try { categories.value = (await api.categories()).filter(item => item.publishable) }
  catch (error) { showError(error) }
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

function chooseImages() {
  chooseValidatedImages({
    count: 9 - images.value.length,
    sizeType: ['compressed'],
    success(result) {
      const paths = typeof result.tempFilePaths === 'string' ? [result.tempFilePaths] : result.tempFilePaths
      for (const path of paths) {
        images.value.push({ path, url: '', uploading: true })
        const image = images.value[images.value.length - 1]
        void uploadImage(image)
      }
    },
  })
}

async function uploadImage(image: { path: string; url: string; uploading: boolean }) {
  try { image.url = await upload(image.path) }
  catch (error) { if (images.value.includes(image)) showError(error) }
  finally { image.uploading = false }
}

function preview(path: string) {
  uni.previewImage({ urls: images.value.map(image => image.path), current: path })
}

async function publish() {
  if (saving.value || uploading.value || !requireSession()) return
  if (!category.value || !content.value.trim()) {
    uni.showToast({ title: '请填写正文并选择分类', icon: 'none' })
    return
  }
  saving.value = true
  try {
    for (const image of images.value) {
      if (!image.url) image.url = await upload(image.path)
    }
    const post = await api.publish({
      category: category.value, content: content.value, images: images.value.map(item => item.url),
      contactType: contactType.value, contactAccount: contactAccount.value,
    })
    if (post.status === 'REJECTED') { uni.showToast({ title: post.reason || '内容未通过审核', icon: 'none' }); return }
    if (post.status !== 'APPROVED') { uni.showToast({ title: '已提交，等待审核', icon: 'none' }); uni.redirectTo({ url: '/pages/activity/index?kind=posts' }); return }
    uni.setStorageSync('campus-wall-category', category.value)
    uni.setStorageSync('campus-wall-feed-dirty', true)
    uni.redirectTo({ url: `/pages/post/index?id=${post.resourceId}` })
  } catch (error) { showError(error) }
  finally { saving.value = false }
}
</script>

<template>
  <view class="wall-page publish-page">
    <textarea v-model="content" class="post-draft" maxlength="2000" :disabled="saving"
      placeholder="详细描述你的需求，请勿重复发帖，遵守社区规范" />
    <view class="images">
      <view v-for="(item, index) in images" :key="item.path + index" class="image-cell">
        <image :src="item.path" mode="aspectFill" @tap="preview(item.path)" />
        <text v-if="item.uploading || item.url" class="upload-status">{{ item.uploading ? '上传中...' : '✓ 上传成功' }}</text>
        <button class="remove" :disabled="saving" aria-label="移除图片" @tap="images.splice(index, 1)">×</button>
      </view>
      <button v-if="images.length < 9" class="add" :disabled="saving" @tap="chooseImages">
        <text class="add-symbol">＋</text><text>添加图片</text>
      </button>
    </view>
    <button class="form-row row" :disabled="saving" @tap="showCategories">
      <WallIcon name="tag" /><text>帖子标签</text><text class="value">{{ label }}</text><WallIcon name="chevron" />
    </button>
    <button class="form-row row" :disabled="saving" @tap="editContact">
      <WallIcon name="phone" /><text>联系方式(可选)</text><text class="value">{{ contactLabel }}</text><WallIcon name="chevron" />
    </button>
    <button class="wall-action submit" :loading="saving" :disabled="saving || uploading" @tap="publish">✓ 发布</button>
    <text class="rule-note">请自觉遵守社区规范，如有违规会被删帖、禁言、关小黑屋</text>
    <CategorySheet v-if="sheet === 'category'" title="选择帖子分类" :categories="categories" :active="category"
      @select="selectCategory" @close="sheet = ''" />
    <WallSheet v-if="sheet === 'contact'" title="选择联系方式" @close="sheet = ''">
      <view class="contact-fields">
        <text class="contact-title">联系方式</text>
        <view class="pair">
          <button v-for="item in [{ code: 'wechat', label: '微信' }, { code: 'qq', label: 'QQ' }]"
            :key="item.code" class="contact-choice row between" :class="{ chosen: draftType === item.code }"
            @tap="selectContact(item.code)">
            <text>{{ item.label }}</text><text v-if="draftType === item.code" class="check">✓</text>
          </button>
        </view>
        <text class="contact-title account-title">联系账号</text>
        <input v-model="draftAccount" class="account-input" :maxlength="draftType === 'qq' ? 15 : 32" :placeholder="draftType === 'qq' ? '请输入QQ账号' : '请输入微信账号'" />
        <view class="pair contact-actions">
          <button class="cancel" @tap="sheet = ''">取消</button><button class="wall-action" @tap="saveContact">确定</button>
        </view>
      </view>
    </WallSheet>
  </view>
</template>

<style scoped>
.publish-page { min-height: calc(100vh - 44px); padding: 42rpx 24rpx 40rpx; background: #fff; }
.post-draft { display: block; width: 100%; height: 302rpx; padding: 7rpx 9rpx; font-size: 29rpx; color: #171717; }
.images { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 10rpx; padding: 11rpx 10rpx 42rpx; }
.image-cell { position: relative; }
.image-cell image, .add { width: 100%; height: 169rpx; border-radius: 6rpx; }
.add { display: flex; flex-direction: column; align-items: center; justify-content: center; padding: 0; color: #777; background: var(--wall-background); font-size: 22rpx; }
.add-symbol { font-size: 36rpx; line-height: 1.15; }
.upload-status { position: absolute; bottom: 0; left: 0; right: 0; padding: 3rpx 6rpx; color: #56d900; background: #0008; font-size: 20rpx; border-radius: 0 0 6rpx 6rpx; }
.remove { position: absolute; top: -8rpx; right: -8rpx; width: 36rpx; height: 36rpx; min-height: 0; line-height: 36rpx; padding: 0; background: #ff250f; color: #fff; border-radius: 50%; font-size: 30rpx; }
.form-row { width: 100%; min-height: 95rpx; padding: 0 8rpx; gap: 9rpx; background: #fff; border-bottom: 1rpx solid #f4f4f4; border-radius: 0; color: #505050; font-size: 27rpx; }
.form-row .wall-icon { width: 24rpx; height: 24rpx; }
.value { margin-left: auto; max-width: 55%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: #777; }
.submit { margin-top: 94rpx; }
.rule-note { display: block; margin: 115rpx 0 30rpx; text-align: center; color: #777; font-size: 22rpx; }
.contact-fields { padding: 12rpx 0 88rpx; }
.contact-title { display: block; margin-bottom: 18rpx; font-size: 26rpx; font-weight: 700; color: #111; }
.pair { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 28rpx; }
.contact-choice { min-height: 95rpx; padding: 0 25rpx; border-radius: 7rpx; background: #ededed; color: #555; text-align: left; font-size: 28rpx; }
.contact-choice.chosen { color: #fff; background: var(--wall-primary); }
.check { border-radius: 50%; width: 25rpx; height: 25rpx; line-height: 25rpx; text-align: center; background: #fff; color: var(--wall-primary); font-size: 17rpx; }
.account-title { margin-top: 43rpx; margin-bottom: 9rpx; }
.account-input { height: 88rpx; padding: 0 22rpx; margin-right: 42rpx; background: #f1f2f4; border-radius: 6rpx; font-size: 27rpx; }
.contact-actions { padding: 0 32rpx; margin-top: 51rpx; }
.contact-actions .wall-action, .cancel { width: 100%; min-height: 80rpx; }
.cancel { display: flex; justify-content: center; align-items: center; border-radius: 8rpx; background: #f4f4f4; color: #222; font-size: 28rpx; }
</style>
