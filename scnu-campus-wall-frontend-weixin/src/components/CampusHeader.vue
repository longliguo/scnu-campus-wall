<script setup lang="ts">
defineProps<{ discover?: boolean }>()

let statusBar = 0
let headingStyle = {}
// #ifdef MP-WEIXIN
const windowInfo = uni.getWindowInfo()
const capsule = uni.getMenuButtonBoundingClientRect()
statusBar = windowInfo.statusBarHeight || 0
headingStyle = {
  paddingRight: windowInfo.windowWidth - capsule.left + 8 + 'px',
  height: capsule.height + 2 * (capsule.top - statusBar) + 'px',
}
// #endif
</script>

<template>
  <view class="campus-header" :class="{ 'discover-header': discover }" :style="{ paddingTop: statusBar + 'px' }">
    <image class="campus-sky" src="/static/wall/campus/sky.svg" aria-hidden="true" />
    <view class="heading" :style="headingStyle">
      <text class="brand">{{ discover ? '发现与搜索' : '南海华师校园墙' }}</text>
      <view class="mascot" aria-hidden="true">
        <image v-if="discover" class="glint" src="/static/wall/campus/spark.svg" />
        <image class="girl" src="/static/wall/campus/girl.svg" mode="widthFix" />
        <image v-if="discover" class="lens" src="/static/wall/discover/lens.svg" mode="widthFix" />
        <image class="hands" src="/static/wall/campus/hands.svg" mode="widthFix" />
      </view>
    </view>
    <slot />
  </view>
</template>

<style scoped>
.campus-header { position: relative; flex: none; padding-bottom: 3px; overflow: hidden; background: #349ffb; }
.campus-sky { position: absolute; left: 0; bottom: 0; width: 100%; height: 88px; pointer-events: none; }
.campus-header::after { position: absolute; content: ''; bottom: 0; left: 0; right: 0; height: 31px; background: linear-gradient(transparent, #eaf4fc); pointer-events: none; }
.heading { position: relative; display: flex; align-items: center; height: 46px; min-height: 46px; gap: 5%; padding-left: 4.2%; }
.brand { flex: none; font-size: min(7vw, 28px); font-weight: 950; letter-spacing: -.04em; line-height: 1.24; color: #fff; white-space: nowrap; transform: skew(-8deg) rotate(-2.8deg); text-shadow: -2px 0 #1a75c8, 2px 0 #1a75c8, 0 -2px #1a75c8, 0 3px #1d5f9f; }
@supports (paint-order: stroke fill) {
  .brand { paint-order: stroke fill; -webkit-text-stroke: 4px #1a75c8; text-shadow: 0 2px #1f70be; filter: drop-shadow(0 1.6px 0 #1d5f9f); }
}
.mascot { position: relative; align-self: flex-end; flex: 0 1 80px; min-width: 0; pointer-events: none; }
.girl, .lens, .hands { position: absolute; left: 0; bottom: 0; width: 100%; height: auto; }
.hands { z-index: 2; width: 60%; transform: translateY(50%); }
/* #ifdef MP-WEIXIN */
@media (max-width: 359px) {
  .brand { font-size: 6.2vw; }
  .heading { gap: 3%; }
}
/* #endif */
.discover-header { padding-bottom: 12px; }
.discover-header .campus-sky { height: 104px; }
.discover-header::after { height: 38px; }
.discover-header .heading { height: 48px; gap: 12%; }
.discover-header .brand { font-size: min(7.4vw, 29px); letter-spacing: -.02em; }
.discover-header .mascot { flex-basis: 78px; }
.glint { position: absolute; left: -24px; bottom: 21px; width: 18px; height: 18px; }
@media (max-width: 373px) {
  .glint { display: none; }
}
</style>
