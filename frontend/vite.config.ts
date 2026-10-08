/// <reference types="vitest/config" />
import { fileURLToPath, URL } from 'node:url'
import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  build: {
    // 글꼴 조각 파일은 CSS 안에 넣지 않는다(한글 글꼴은 조각이 많아 CSS 가 크게 불어난다).
    assetsInlineLimit: (file) => (/\.(woff2?|ttf)$/.test(file) ? false : undefined),
  },
  server: {
    // 개발 중에는 /api 요청과 올린 이미지(/uploads)를 백엔드로 넘겨 동일 출처처럼 동작하게 한다.
    proxy: {
      '/api': 'http://localhost:8080',
      '/uploads': 'http://localhost:8080',
    },
  },
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/test/setup.ts'],
    // 입력을 많이 하는 화면 테스트는 여러 파일이 함께 돌 때 기본 5초를 넘길 수 있다
    testTimeout: 15_000,
  },
})
