<script lang="ts">
import { defineComponent } from 'vue'

export default defineComponent({})
</script>

<style>
page { --wall-primary: #005a9c; --wall-heading: #163b65; --wall-soft: #eaf3fa; --wall-background: #f5f7fa; --wall-border: #e0e9f1; --wall-muted: #637487; background: var(--wall-background); color: #242424; font-size: 28rpx; font-family: system-ui, sans-serif; }
view, input, textarea, button { box-sizing: border-box; }
button { margin: 0; font-size: inherit; line-height: 1.35; }
button::after { border: 0; }
image { display: block; }
/* #ifdef H5 */
uni-view, uni-input, uni-textarea, uni-button { box-sizing: border-box; }
uni-button { margin: 0; font-size: inherit; line-height: 1.35; }
.wall-page uni-button::after, .wall-fixed uni-button::after, .sheet-mask uni-button::after,
.comment-mask uni-button::after { border: 0; }
/* #endif */
.screen { padding: 28rpx 28rpx 52rpx; }
.with-nav { padding-bottom: calc(122rpx + env(safe-area-inset-bottom)); }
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
</style>
