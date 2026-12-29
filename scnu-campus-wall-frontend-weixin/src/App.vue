<script lang="ts">
import { defineComponent } from 'vue'

export default defineComponent({})
</script>

<style>
page { --wall-primary: #005a9c; --wall-heading: #163b65; --wall-soft: #eaf3fa; --wall-background: #f5f7fa; --wall-border: #e0e9f1; --wall-muted: #637487; --wall-nav-height: calc(60px + env(safe-area-inset-bottom)); background: var(--wall-background); color: #242424; font-size: 28rpx; font-family: system-ui, sans-serif; }
view, input, textarea, button { box-sizing: border-box; }
button { margin: 0; font-size: inherit; line-height: 1.35; }
button::after { border: 0; }
image { display: block; }
/* #ifdef H5 */
uni-view, uni-input, uni-textarea, uni-button { box-sizing: border-box; }
uni-button { margin: 0; font-size: inherit; line-height: 1.35; }
.wall-page uni-button::after, .wall-fixed uni-button::after, .sheet-mask uni-button::after { border: 0; }
/* #endif */
.screen { padding: 28rpx 28rpx 52rpx; }
.with-nav { padding-bottom: var(--wall-nav-height); }
.wall-page { max-width: 520px; margin: 0 auto; }
.wall-fixed { position: fixed; left: 0; right: 0; width: 100%; max-width: 520px; margin: 0 auto; }
.wall-tag { display: inline-block; padding: 6rpx 12rpx; border-radius: 8rpx; background: var(--wall-soft); color: var(--wall-primary); font-size: 22rpx; white-space: nowrap; }
.card { background: #fff; border: 1rpx solid #e5ebf4; border-radius: 26rpx; padding: 26rpx; margin-bottom: 18rpx; }
.title { display: block; font-size: 36rpx; font-weight: 720; line-height: 1.3; }
.subtitle { display: block; font-size: 30rpx; font-weight: 650; }
.muted { color: #536581; font-size: 24rpx; line-height: 1.5; }
.eyebrow { color: var(--wall-primary); font-size: 22rpx; font-weight: 650; letter-spacing: 2rpx; }
.row { display: flex; align-items: center; gap: 14rpx; }
.between { justify-content: space-between; }
.wrap { flex-wrap: wrap; }
.stack { display: flex; flex-direction: column; gap: 16rpx; }
.field { background: #f4f7fc; border: 1rpx solid #dde5f0; border-radius: 18rpx; padding: 18rpx 20rpx; min-height: 84rpx; width: 100%; color: #172640; }
.multiline { min-height: 230rpx; line-height: 1.65; }
.primary, .secondary, .link { min-height: 84rpx; display: inline-flex; align-items: center; justify-content: center; padding: 10rpx 24rpx; border-radius: 18rpx; font-weight: 650; }
.primary { background: var(--wall-primary); color: #fff; }
.secondary { background: var(--wall-soft); color: var(--wall-primary); }
.link { background: transparent; color: var(--wall-primary); }
.wide { width: 100%; }
.pill { border-radius: 999rpx; padding: 10rpx 18rpx; background: var(--wall-soft); color: var(--wall-primary); font-size: 23rpx; white-space: nowrap; }
.selected { background: var(--wall-primary); color: #fff; }
.body-copy { line-height: 1.65; white-space: pre-wrap; word-break: break-word; }
.danger { color: #a2372f; }
.wall-action { display: flex; align-items: center; justify-content: center; width: 300rpx; min-height: 80rpx; margin: 0 auto; padding: 0 18rpx; border-radius: 8rpx; background: var(--wall-primary); color: white; font-size: 28rpx; box-shadow: 0 4rpx 10rpx #005a9c1a; }

.sky-content { position: relative; min-width: 0; padding: 9px 12px calc(22px + env(safe-area-inset-bottom)); }
.with-nav .sky-content { padding-top: 0; padding-bottom: 18px; }
.sky-card { margin-bottom: 12px; border-radius: 18px; background: #fff; box-shadow: 0 2px 7px #245d9510, 0 0 0 1px #cfe3f6; }
.sky-end { display: block; text-align: center; padding: 12px 0; font-size: 13px; line-height: 1.6; color: #536e8a; }
@media (max-width: 359px) {
  .sky-content { padding-left: 9px; padding-right: 9px; }
}
.sky-button, .sky-secondary {
  display: flex; align-items: center; justify-content: center; width: 100%; margin: 0; min-height: 48px; padding: 8px 14px;
  gap: 6px; font-size: 16px; font-weight: 650; line-height: 1.4; border-radius: 26px;
}
.sky-button { color: #fff; background: linear-gradient(115deg, #128de7, #055fc7); box-shadow: 0 4px 11px #126ed224, inset 0 2px 1px #ffffff54; }
.wall-page .sky-button[disabled], .sheet-mask .sky-button[disabled] { color: #536e89; background: #d5e4f3; box-shadow: none; }
.sky-secondary { background: #edf5fd; color: #345879; border: 1px solid #d6e8f8; }
.sky-mark { position: relative; z-index: 0; line-height: 1.45; color: #14365e; font-size: 20px; font-weight: 750; }
.sky-mark::before { content: ''; position: absolute; z-index: -1; left: -1px; right: -2px; bottom: 1px; height: 8px; border-radius: 5px 3px 8px 4px; background: linear-gradient(110deg, #ffcf55, #ffe581e8 82%, #ffe69090); transform: rotate(-1.8deg); }
.sky-actions { display: flex; align-items: center; gap: 12px; }
.sky-actions .sky-secondary { width: 30%; flex: none; }
.sky-actions .sky-button { flex: 1; }
</style>
