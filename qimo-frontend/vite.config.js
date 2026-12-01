import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import projectConfig from './qimo.config.json'
import { fileURLToPath, URL } from 'node:url'

const backend = process.env.VITE_PROXY_TARGET?.trim()
  || projectConfig.apiBase?.trim()
  || 'http://localhost:8080'

export default defineConfig({
  plugins: [vue()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url))
    }
  },
  server: {
    host: '127.0.0.1',
    port: 5173,
    proxy: {
      '/api': { target: backend, changeOrigin: true },
      '/uploads': { target: backend, changeOrigin: true }
    }
  }
})
