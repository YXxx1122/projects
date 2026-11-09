import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      // 只要前端请求 /api 开头的路径，就代理转发
      '/api': {
        target: 'http://127.0.0.1:9192', // 后端地址
        changeOrigin: true,
        // 核心：把 /api 替换成空字符串
        // 比如 /api/user/register 会变成 /user/register 发给后端
        rewrite: (path) => path.replace(/^\/api/, '') 
      }
    }
  }
})