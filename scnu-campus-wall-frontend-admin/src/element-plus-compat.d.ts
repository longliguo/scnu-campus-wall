import type { HTMLAttributes } from 'vue'

// Element Plus 2.13.0 的虚拟表格从 JSX.IntrinsicAttributes 读取 class，
// Vue 3 的该接口仅含 key/ref；使用 Vue 官方 HTML 类型补齐这一属性。
declare global {
  namespace JSX {
    interface IntrinsicAttributes {
      class?: HTMLAttributes['class']
    }
  }
}
