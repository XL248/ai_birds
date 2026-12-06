import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import projectConfig from './qimo.config.json'
import { fileURLToPath, URL } from 'node:url'

const backend = process.env.VITE_PROXY_TARGET?.trim()
  || projectConfig.apiBase?.trim()
  || 'http://localhost:8080'

// src 下的临时文件 / 临时目录不走 watch，避免 Windows 上 EBUSY 崩溃
const IGNORED = [
  '**/node_modules/**',
  '**/dist/**',
  '**/.git/**',
  '**/*.tmp',
  '**/*.tmpdir/**',
  '**/.*.tmpdir*/**'
]

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  server: {
    host: projectConfig.host?.trim() || '127.0.0.1',
    port: Number(process.env.PORT) || Number(projectConfig.port) || 5173,
    strictPort: false,
    watch: {
      ignored: IGNORED,
      awaitWriteFinish: { stabilityThreshold: 120, pollInterval: 40 }
    },
    proxy: {
      '/api': { target: backend, changeOrigin: true },
      '/uploads': { target: backend, changeOrigin: true }
    }
  }
})