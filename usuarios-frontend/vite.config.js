import react from '@vitejs/plugin-react'
import { resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import { defineConfig } from 'vite'

const projectRoot = fileURLToPath(new URL('.', import.meta.url))

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  build: {
    rolldownOptions: {
      input: {
        app: resolve(projectRoot, 'index.html'),
        authPopup: resolve(projectRoot, 'src/auth-popup.js'),
      },
      output: {
        entryFileNames: (chunk) => chunk.name === 'authPopup'
          ? 'src/auth-popup.js'
          : 'assets/[name]-[hash].js',
      },
    },
  },
})
