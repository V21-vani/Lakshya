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
      // Job listings and the eligibility engine come from placement-services; listed first so they win over /api.
      '/api/jobs': 'http://localhost:8082',
      '/api/eligibility': 'http://localhost:8082',
      '/api/execution': 'http://localhost:8082',
      '/api/reports': 'http://localhost:8082',
      '/api': 'http://localhost:8080',
    },
  },
})
