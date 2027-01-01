import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import { resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const projectRoot = fileURLToPath(new URL('.', import.meta.url))

export default defineConfig({
  plugins: [react()],
  build: {
    rollupOptions: {
      output: {
        manualChunks(id) {
          const modulePath = id.replaceAll('\\', '/');
          if (/\/node_modules\/(react|react-dom|scheduler|use-sync-external-store)\//.test(modulePath)) {
            return 'react-vendor';
          }
          if (/\/node_modules\/(?:@ant-design\/icons(?:-svg)?|@fortawesome)\//.test(modulePath)) {
            return 'icon-vendor';
          }
        },
      },
    },
  },
  resolve: {
    alias: {
      '@': resolve(projectRoot, 'src'),
    },
  },
  server: {
    port: 3000,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        rewrite: (path) => path,
      },
    },
  },
})

