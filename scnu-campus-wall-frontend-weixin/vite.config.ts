import { defineConfig } from 'vite'
import uniModule from '@dcloudio/vite-plugin-uni'

const uni = (uniModule as typeof uniModule & { default?: typeof uniModule }).default ?? uniModule

export default defineConfig({
  plugins: [uni()],
  server: {
    proxy: {
      '/api/v1': process.env.CAMPUS_WALL_BACKEND || 'http://127.0.0.1:8080',
      '/ws/chat': { target: process.env.CAMPUS_WALL_BACKEND || 'http://127.0.0.1:8080', ws: true },
    },
  },
})
