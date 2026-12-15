import vue from '@vitejs/plugin-vue'
import { defineConfig } from 'vite'

export default defineConfig({
  plugins: [vue()],
  server: {
    host: '127.0.0.1',
    proxy: {
      '^/api/(user|file)(/|\\?|$)': process.env.API_PROXY_TARGET || 'http://127.0.0.1:8080',
      '^/api/admin/[a-f0-9-]+/(members|share-links)(/|\\?|$)':
        process.env.API_PROXY_TARGET || 'http://127.0.0.1:8080',
      '^/api/history/[a-f0-9-]+/versions(/|\\?|$)':
        process.env.API_PROXY_TARGET || 'http://127.0.0.1:8080',
      '^/collab/(health$|documents/|ws/)': {
        target: process.env.COLLAB_PROXY_TARGET || 'http://localhost:1234',
        ws: true,
        rewrite: (path) => path.replace(/^\/collab(?:\/ws)?\//, '/'),
      },
    },
  },
})
