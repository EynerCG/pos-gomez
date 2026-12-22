import { defineConfig, loadEnv } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'

// Always builds static files (dist/): they work the same on Render (routes and security headers are in render.yaml) and inside Tauri.
// In development the API calls go through the Vite proxy, so the cloud needs no CORS for localhost.
// POS_API_TARGET picks the backend: the local one (http://localhost:8080) or Render by default.
export default defineConfig(({ mode }) => {
  const env = { ...loadEnv(mode, process.cwd(), ''), ...process.env }
  const target = env.POS_API_TARGET || 'https://pos-gomez-server.onrender.com'
  // Name of the business until the company name of Ajustes is known (see src/app/brand.ts).
  process.env.VITE_APP_NAME ??= env.VITE_APP_NAME || 'Gómez Oro'
  return {
    plugins: [react(), tailwindcss()],
    server: {
      port: 5173,
      strictPort: true,
      proxy: {
        '/api': {
          target,
          changeOrigin: true,
          // The browser sends Origin: http://localhost:5173 and the API rejects origins outside POS_CORS_ORIGINS
          // with 403. Through the proxy the call is same-origin, so the header is dropped.
          configure: (proxy) => proxy.on('proxyReq', (req) => req.removeHeader('origin')),
        },
      },
    },
  }
})
