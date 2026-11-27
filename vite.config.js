import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

const proxy = { '/api': 'http://localhost:8080' }
export default defineConfig({
  base: './',
  plugins: [vue()],
  server: { proxy },
  preview: { proxy },
})
