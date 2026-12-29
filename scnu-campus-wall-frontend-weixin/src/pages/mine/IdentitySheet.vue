<script setup lang="ts">
import { catAvatars } from '../../api/avatars'
import WallSheet from '../../components/WallSheet.vue'

defineProps<{ pending: boolean; loggedIn: boolean }>()
defineEmits<{ login: [account: string]; logout: []; close: [] }>()
const accounts = [
  { id: 'student-a', label: '南海同学 A', icon: catAvatars[0].path },
  { id: 'student-b', label: '南海同学 B', icon: catAvatars[1].path },
]
</script>

<template>
  <WallSheet title="选择测试身份" art="mascot/id" @close="!pending && $emit('close')">
    <view class="login-sheet">
      <button v-for="item in accounts" :key="item.id" class="pass" :disabled="pending" @tap="$emit('login', item.id)">
        <view class="pass-top">
          <image class="pass-sky" src="/static/wall/sheet/pass.svg" mode="scaleToFill" aria-hidden="true" />
          <view class="cut" />
          <image class="pass-face" :src="item.icon" mode="aspectFill" />
        </view>
        <view class="pass-name row between">{{ item.label }}<text class="enter" aria-hidden="true">→</text></view>
      </button>
    </view>
    <button v-if="loggedIn" class="logout" :disabled="pending" @tap="$emit('logout')">退出登录</button>
  </WallSheet>
</template>

<style scoped>
.login-sheet { display: flex; gap: 13px; padding: 0 1px; }
.pass {
  --light: #fff3db; --tint: #ffcf99; --edge: #f7d2aa; --ink: #ad541f;
  flex: 1; min-width: 0; padding: 0; overflow: hidden; border-radius: 17px; background: #fff; color: #18334f;
  box-shadow: 0 0 0 1.3px var(--edge), 0 5px 12px #1039600e;
}
.pass + .pass { --light: #e2f9f6; --tint: #92dfdf; --edge: #b1e3df; --ink: #097e76; }
.pass-top { position: relative; display: flex; justify-content: center; align-items: flex-end; height: 96px; padding-bottom: 8px; background: radial-gradient(ellipse 90% 60% at 40% 98%, #ffffff67, transparent), linear-gradient(140deg, var(--light), var(--tint)); }
.pass-sky { position: absolute; left: 0; bottom: 0; width: 100%; height: 81px; }
.pass-face { position: relative; width: 59px; height: 59px; border: 3px solid white; border-radius: 50%; box-shadow: 0 3px 6px #0054861a, 0 0 0 2px #ffffff5c; }
.cut { position: absolute; top: 8px; width: 35px; height: 6px; border-radius: 10px; background: white; box-shadow: inset 0 1px 1px #0b55843d; }
.pass-name { height: 45px; padding: 0 13px 0 17px; font-size: 15px; font-weight: 650; border-top: 1px dashed var(--edge); }
.enter { flex: none; width: 23px; line-height: 23px; background: var(--light); color: var(--ink); border-radius: 50%; }
.logout { width: 100%; margin-top: 14px; color: #a53743; font-size: 14px; line-height: 44px; background: #fff1f2; border-radius: 23px; }
@media (max-width: 359px) { .pass-name { padding: 0 10px; font-size: 14px; } }
</style>
