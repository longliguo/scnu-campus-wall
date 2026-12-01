import { createApp } from 'vue'
import { ElButton } from 'element-plus/es/components/button/index.mjs'
import { ElInput } from 'element-plus/es/components/input/index.mjs'
import { ElTag } from 'element-plus/es/components/tag/index.mjs'
import { ElTable } from 'element-plus/es/components/table/index.mjs'
import { ElTableColumn } from 'element-plus/es/components/table/index.mjs'
import { ElDrawer } from 'element-plus/es/components/drawer/index.mjs'
import 'element-plus/dist/index.css'
import App from './App.vue'
import './style.css'

const app = createApp(App)
for (const component of [ElButton, ElInput, ElTag, ElTable, ElTableColumn, ElDrawer]) app.component(component.name!, component)
app.mount('#app')
