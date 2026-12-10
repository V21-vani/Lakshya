import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// Dev server proxies /api to the Spring Boot backend, so the app can use relative URLs.
// VITE_BASE is the folder the site is served from (e.g. /Lakshya/ on GitHub Pages).
export default defineConfig({
  base: process.env.VITE_BASE || '/',
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      // Live job listings (JSearch) come from placement-services; listed first so it wins over /api.
      '/api/jobs': 'http://localhost:8082',
      '/api': 'http://localhost:8080',
    },
  },
})
