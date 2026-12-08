import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { fileURLToPath, URL } from 'node:url'

// https://vite.dev/config/
export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  server: {
    port: 25274,
    host: '0.0.0.0',
    proxy: {
      // 管理后台 → 网关
      '/api': {
        target: 'http://localhost:8000',
        changeOrigin: true
      }
    }
  }
})
