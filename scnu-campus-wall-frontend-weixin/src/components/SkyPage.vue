<script setup lang="ts">
import { computed } from 'vue'

const props = defineProps<{
  title: string
  home?: 'messages' | 'mine'
  fallback?: 'mine' | 'campus' | 'messages'
  dialogue?: boolean
  mutedScenery?: boolean
}>()

let statusBar = 0
let navHeight = 50
let inset = 52
// #ifdef MP-WEIXIN
const info = uni.getWindowInfo()
const capsule = uni.getMenuButtonBoundingClientRect()
statusBar = info.statusBarHeight || 0
navHeight = capsule.bottom + capsule.top - 2 * statusBar
inset = info.windowWidth - capsule.left + 6
// #endif

// 长标题使用返回键与胶囊之间的全部空间。
const wideTitle = computed(() => inset > 52 && !props.dialogue && props.title.length > 5)

function back() {
  if (getCurrentPages().length > 1) uni.navigateBack()
  else uni.reLaunch({ url: `/pages/${props.fallback || 'messages'}/index` })
}
</script>

<template>
  <view class="wall-page sky-page" :class="{ 'with-nav': home, dialogue }">
    <image class="scenery" :class="{ muted: mutedScenery }" src="/static/wall/publish/panorama.svg" mode="widthFix" aria-hidden="true" />
    <view class="sky-header" :class="{ home }" :style="{ paddingTop: statusBar + 'px' }">
      <image class="sky" src="/static/wall/campus/sky.svg" mode="scaleToFill" aria-hidden="true" />
      <view class="bar" :style="{ height: Math.max(navHeight, home ? 68 : 46) + 'px', paddingRight: inset + 'px', paddingLeft: home ? '18px' : (wideTitle ? 52 : inset) + 'px' }">
        <button v-if="!home" class="back" aria-label="返回" @tap="back"><view class="arrow" /></button>
        <text class="heading" :class="{ name: dialogue }">{{ title }}</text>
        <view v-if="home" class="mascot" aria-hidden="true">
          <image v-if="home === 'mine'" class="pose" src="/static/wall/mascot/mine.svg" mode="aspectFit" />
          <template v-else>
            <image class="girl" src="/static/wall/campus/girl.svg" mode="aspectFit" />
            <image class="pose" src="/static/wall/sky/messages.svg" mode="aspectFit" />
          </template>
        </view>
        <image v-else-if="!dialogue && !wideTitle" class="plane" src="/static/wall/campus/plane.svg" mode="aspectFit" aria-hidden="true" />
      </view>
    </view>
    <slot />
  </view>
</template>

<style scoped>
.sky-page {
  --wall-primary: #076bc2; --wall-muted: #536e8a; --wall-soft: #eaf5ff;
  position: relative; z-index: 0; display: flex; flex-direction: column; min-height: 100vh;
  color: #1d3049; background: linear-gradient(#eaf4fc 45%, #dfedfb); font-size: 15px;
}
.sky-page :deep(button:active), .sky-page :deep(uni-button:active) { opacity: .78; }
.scenery { position: absolute; z-index: -1; left: 0; bottom: 0; width: 100%; height: auto; opacity: .48; pointer-events: none; }
.sky-page:not(.dialogue):not(.with-nav) .scenery { max-height: 190px; }
.scenery.muted { opacity: .18; }
.with-nav .scenery { bottom: var(--wall-nav-height); opacity: .5; }
.dialogue { height: 100vh; }
.dialogue .scenery { opacity: .15; bottom: 60px; }
.sky-header { flex: none; position: sticky; top: 0; z-index: 6; background: #349ffb; }
.sky { position: absolute; bottom: 0; width: 100%; height: 100%; max-height: 100px; pointer-events: none; }
.sky-header::after { content: ''; position: absolute; inset: 50% 0 0; background: linear-gradient(transparent, #eaf4fc); pointer-events: none; }
.bar { position: relative; z-index: 1; display: flex; align-items: center; justify-content: center; }
.back { position: absolute; left: 6px; display: flex; align-items: center; justify-content: center; width: 44px; height: 44px; padding: 0; background: transparent; }
.arrow { width: 32px; height: 32px; display: grid; place-items: center; border-radius: 50%; background: #fffffff2; box-shadow: 0 2px 4px #1764a61c; }
.arrow::before { content: ''; width: 10px; height: 10px; border: solid #1c507e; border-width: 0 0 2px 2px; transform: translateX(2px) rotate(45deg); }
.heading { min-width: 0; max-width: 100%; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; padding: 4px 5px 7px; font-size: clamp(17px, 5.8vw, 23px); font-weight: 900; line-height: 1.3; color: white; transform: skew(-7deg) rotate(-2deg); text-shadow: -2px 0 #196ebd, 2px 0 #196ebd, 0 -2px #196ebd, 0 3px #165fa6; }
@supports (paint-order: stroke fill) {
  .heading { paint-order: stroke fill; -webkit-text-stroke: 4px #196ebd; text-shadow: 0 2px #175b99; }
}
.heading.name { transform: none; font-size: 18px; font-weight: 750; }
.plane { position: absolute; left: 15%; top: 22%; width: 28px; height: 25px; transform: rotate(-10deg); }
.home { position: relative; padding-bottom: 40px; margin-bottom: -40px; z-index: 0; }
.home .sky { height: 108px; max-height: none; }
.home .bar { justify-content: flex-start; gap: min(7vw, 26px); }
.home .heading { flex: none; font-size: min(7.5vw, 30px); }
.mascot { position: relative; min-width: 0; align-self: flex-end; width: 104px; max-width: 38%; aspect-ratio: 160 / 102; }
.girl, .pose { position: absolute; width: 100%; height: 100%; top: 0; left: 0; }
.girl { height: 90.2%; }
@media (max-width: 359px) {
  .home .bar { gap: 1%; }
  .home .heading { font-size: 6.7vw; }
  .plane { display: none; }
}
</style>
