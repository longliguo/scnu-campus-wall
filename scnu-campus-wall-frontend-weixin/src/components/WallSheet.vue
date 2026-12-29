<script setup lang="ts">
const props = defineProps<{
  title: string
  art?: string
  cancel?: boolean
  hideClose?: boolean
  status?: boolean
  warning?: boolean
  preview?: boolean
}>()
defineEmits<{ close: [] }>()
const previewInset = props.preview ? uni.getWindowInfo().statusBarHeight : 0
</script>

<template>
  <view class="sheet-mask" :class="{ previewing: preview }" @tap="$emit('close')" @touchmove.stop.prevent>
    <view class="sheet-preview" :style="{ paddingTop: previewInset ? previewInset + 'px' : undefined }"><slot name="preview" /></view>
    <view class="sheet" :class="{ warning, status }" role="dialog" aria-modal="true" :aria-label="title" @tap.stop @touchmove.stop>
      <view class="sheet-sky" aria-hidden="true">
        <image class="clouds" src="/static/wall/sheet/clouds.svg" mode="scaleToFill" />
        <image class="trail" src="/static/wall/sheet/trail.svg" mode="aspectFit" />
        <view class="handle" />
      </view>
      <view v-if="!status" class="sheet-header">
        <text class="sheet-title sky-mark">{{ title }}</text>
        <image v-if="art" class="art" :class="{ 'at-end': hideClose, plane: art === 'campus/plane', stamp: art === 'sheet/stamp' }" :src="'/static/wall/' + art + '.svg'" mode="aspectFit" aria-hidden="true" />
      </view>
      <button v-if="!hideClose" class="sheet-close" :class="{ cancel }" :aria-label="cancel ? '取消' : '关闭'" @tap="$emit('close')">
        <text v-if="cancel">取消</text><view v-else class="cross" />
      </button>
      <view class="sheet-body"><slot /></view>
      <slot name="actions" />
    </view>
  </view>
</template>

<style scoped>
.sheet-mask {
  position: fixed; inset: 0; z-index: 22; display: flex; flex-direction: column; align-items: center;
  background: #122f5070; overscroll-behavior: contain; color: #18334f; font-size: 15px;
}
.previewing { backdrop-filter: blur(3px); }
.sheet-preview { flex: 1; padding-top: env(safe-area-inset-top); min-height: 0; display: flex; align-items: center; justify-content: center; pointer-events: none; }
.previewing .sheet-preview { flex: 1 0 auto; margin: 6px 0; }
.previewing .sheet { flex-shrink: 1; }
.sheet {
  position: relative; display: flex; flex-direction: column; flex: none; width: 100%; max-width: 520px; max-height: 89vh;
  padding: 0 17px max(22px, env(safe-area-inset-bottom)); border-radius: 24px 24px 0 0; overflow: hidden;
  background: linear-gradient(175deg, #fff 80%, #f3faff); box-shadow: 0 -5px 15px #0a305212;
}
.sheet-sky { position: absolute; top: 0; left: 0; right: 0; height: 121px; background: linear-gradient(transparent 12%, #fff 97%), linear-gradient(112deg, #e4f7ff 3%, #cbeeff 48%, #91d7ff); pointer-events: none; }
.clouds { width: 100%; height: 111px; }
.trail { position: absolute; right: 72px; top: 15px; width: min(45vw, 179px); height: 49px; }
.handle { position: absolute; left: 50%; top: 8px; margin-left: -17px; width: 34px; height: 4px; border-radius: 5px; background: #416fa648; }
.sheet-header { position: relative; flex: none; min-height: 72px; display: flex; align-items: center; padding: 8px 0 0 2px; }
.art { position: absolute; right: 44px; bottom: 1px; width: min(23vw, 93px); height: 65px; }
.at-end { right: 15px; }
.art.plane { width: 40px; height: 42px; bottom: 14px; transform: rotate(-8deg); }
.art.stamp { width: 76px; height: 52px; bottom: 7px; }
.sheet-close { position: absolute; right: 12px; top: 17px; z-index: 1; width: 44px; height: 44px; padding: 0; display: grid; place-items: center; background: transparent; color: #395a77; }
.sheet-close.cancel { font-size: 15px; }
.cross { width: 32px; height: 32px; border-radius: 50%; background: #ffffffde; box-shadow: 0 1px 3px #3694cf1a; display: grid; place-items: center; }
.cross::before, .cross::after { content: ''; grid-area: 1 / 1; width: 14px; height: 1.7px; background: currentColor; transform: rotate(45deg); border-radius: 1px; }
.cross::after { transform: rotate(-45deg); }
.sheet-body { position: relative; min-height: 0; overflow-y: auto; overscroll-behavior: contain; margin: 0 -5px; padding: 3px 5px; }
.status .trail { left: -2px; top: 34px; opacity: .7; transform: rotate(-18deg); }
.status .sheet-close { top: 11px; }
.warning .sheet-sky { height: 181px; background: linear-gradient(transparent, #fff 92%), linear-gradient(135deg, #ffd2bc, #fff1de 73%, #fff7f1); }
.warning .handle { background: #b672523a; }
.warning .sheet-close { color: #995f4b; }
@media (max-width: 359px) {
  .sheet { padding-left: 13px; padding-right: 13px; }
  .sheet-title { font-size: 18px; }
  .art { right: 46px; }
  .at-end { right: 12px; }
  .trail { right: 52px; }
}
@media (max-height: 730px) {
  .sheet { padding-bottom: max(13px, env(safe-area-inset-bottom)); }
  .sheet-header { min-height: 62px; }
  .sheet-close { top: 12px; }
  .art { height: 57px; }
}
@media (prefers-reduced-motion: no-preference) {
  .sheet { animation: rise .2s ease-out; }
  @keyframes rise { from { transform: translateY(12px); opacity: .65; } to { transform: none; opacity: 1; } }
}
</style>
