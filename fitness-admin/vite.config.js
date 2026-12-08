import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  // 默认代理到本地 8081；可用 VITE_API_TARGET 指向联调实例
  const target = env.VITE_API_TARGET || 'http://localhost:8081'
  return {
    plugins: [vue()],
    server: {
      port: 5173,
      proxy: {
        '/api': { target, changeOrigin: true },
        '/upload': { target, changeOrigin: true }
      }
    }
  }
})
