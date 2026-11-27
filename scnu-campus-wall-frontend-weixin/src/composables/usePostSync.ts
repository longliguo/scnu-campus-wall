import type { ShallowRef } from 'vue'
import { onUnload } from '@dcloudio/uni-app'
import type { Post } from '../api/types'

export function usePostSync(items: ShallowRef<Post[]>) {
  function syncPost(updated: Post) {
    items.value = items.value.map(item => item.id === updated.id ? {
      ...item, views: updated.views, likes: updated.likes, comments: updated.comments,
      liked: updated.liked, favorited: updated.favorited, authorVerified: updated.authorVerified,
    } : item)
  }
  uni.$on('campus-wall-post-reaction', syncPost)
  onUnload(() => uni.$off('campus-wall-post-reaction', syncPost))
}
