import 'vue'

// 与 main.ts 的显式注册保持一致，让模板属性和事件参与类型检查。
declare module 'vue' {
  export interface GlobalComponents {
    ElButton: typeof import('element-plus/es/components/button/index.mjs')['ElButton']
    ElInput: typeof import('element-plus/es/components/input/index.mjs')['ElInput']
    ElTag: typeof import('element-plus/es/components/tag/index.mjs')['ElTag']
    ElTable: typeof import('element-plus/es/components/table/index.mjs')['ElTable']
    ElTableColumn: typeof import('element-plus/es/components/table/index.mjs')['ElTableColumn']
    ElDrawer: typeof import('element-plus/es/components/drawer/index.mjs')['ElDrawer']
  }
}
