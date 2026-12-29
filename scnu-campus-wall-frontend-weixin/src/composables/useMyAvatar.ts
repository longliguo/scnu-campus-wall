import { shallowRef, watch } from 'vue'
import { api } from '../api/community'
import { session } from '../api/client'

/** 每个会话页只读取一次已生效的头像，切换身份时丢弃旧请求。 */
export function useMyAvatar() {
  const avatar = shallowRef('')
  watch(session, async (owner, _old, onCleanup) => {
    avatar.value = ''
    if (!owner) return
    let active = true
    onCleanup(() => { active = false })
    try {
      const profile = await api.mine()
      if (active) avatar.value = profile.avatar || ''
    } catch { /* 资料暂时不可用时保留默认猫头像，不影响收发消息。 */ }
  }, { immediate: true })
  return avatar
}
