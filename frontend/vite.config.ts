import { defineConfig, loadEnv } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'

// Always builds static files (dist/): they work the same on Cloudflare Pages and inside Tauri.
// In development the API calls go through the Vite proxy, so the cloud needs no CORS for localhost.
// POS_API_TARGET picks the backend: the local one (http://localhost:8080) or Render by default.
export default defineConfig(({ mode }) => {
  const env = { ...loadEnv(mode, process.cwd(), ''), ...process.env }
  const target = env.POS_API_TARGET || 'https://pos-gomez-server.onrender.com'
  return {
    plugins: [react(), tailwindcss()],
    server: {
      port: 5173,
      strictPort: true,
      proxy: { '/api': { target, changeOrigin: true } },
    },
  }
})
