import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// Web 前台商城 Vite 构建与本地联调代理配置
export default defineConfig({
  plugins: [vue()],
  // 显式内联空 PostCSS 配置，防止构建器向上层宿主机目录扫描外部配置
  css: {
    postcss: {
      plugins: []
    }
  },
  server: {
    port: 5173,
    proxy: {
      '/api/shop': {
        target: 'http://127.0.0.1:8080',
        changeOrigin: true
      }
    }
  },
  build: {
    outDir: 'dist',
    assetsDir: 'assets',
    sourcemap: false
  }
})
