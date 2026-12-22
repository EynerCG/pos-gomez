import { readFileSync, writeFileSync } from 'node:fs'
import { join } from 'node:path'
import { defineConfig, loadEnv, type Plugin } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'

/** Only the app's own scripts run and data only travels to its API: injected code could not read and send the session. */
const securityPolicy = (apiUrl: string) =>
  [
    "default-src 'self'",
    "script-src 'self'",
    "style-src 'self' 'unsafe-inline'",
    "img-src 'self' data: blob:",
    "font-src 'self' data:",
    `connect-src 'self'${apiUrl ? ` ${new URL(apiUrl).origin}` : ''}`,
    "object-src 'none'",
    "base-uri 'self'",
    "form-action 'self'",
    "frame-ancestors 'none'",
  ].join('; ')

/** Writes the policy, with the API address of this build, in the headers file of the static site. */
function headersFile(policy: string): Plugin {
  let out = 'dist'
  return {
    name: 'headers-file',
    apply: 'build',
    configResolved: (config) => {
      out = config.build.outDir
    },
    closeBundle: () => {
      const file = join(out, '_headers')
      writeFileSync(file, readFileSync(file, 'utf8').replace('__CSP__', policy))
    },
  }
}

// Always builds static files (dist/): they work the same on Cloudflare Pages and inside Tauri.
// In development the API calls go through the Vite proxy, so the cloud needs no CORS for localhost.
// POS_API_TARGET picks the backend: the local one (http://localhost:8080) or Render by default.
export default defineConfig(({ mode }) => {
  const env = { ...loadEnv(mode, process.cwd(), ''), ...process.env }
  const target = env.POS_API_TARGET || 'https://pos-gomez-server.onrender.com'
  // Name of the business until the company name of Ajustes is known (see src/app/brand.ts).
  process.env.VITE_APP_NAME ??= env.VITE_APP_NAME || 'Gómez Oro'
  const policy = securityPolicy(env.VITE_API_URL || '')
  return {
    plugins: [react(), tailwindcss(), headersFile(policy)],
    preview: { headers: { 'Content-Security-Policy': policy } },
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
