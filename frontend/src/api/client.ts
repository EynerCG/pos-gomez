// HTTP client for the pos-gomez API. The same app talks to the cloud (browser) or to the station's local
// server (Tauri / station mode): only VITE_API_URL changes. The session (tokens) lives in localStorage and
// an expired access token is renewed once with the refresh token before giving up.
import type { LoginResponse } from './types'

export const API_URL: string = import.meta.env.VITE_API_URL ?? ''

/** Built for a station (npm run dev:caja): its local server has no branches, users, stations or audit log. */
export const STATION = import.meta.env.MODE === 'caja'

const SESSION_KEY = 'pos.session'

export class ApiError extends Error {
  readonly status: number
  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

export function readSession(): LoginResponse | null {
  try {
    const raw = localStorage.getItem(SESSION_KEY)
    return raw ? (JSON.parse(raw) as LoginResponse) : null
  } catch {
    return null
  }
}

export function saveSession(session: LoginResponse | null) {
  if (session) localStorage.setItem(SESSION_KEY, JSON.stringify(session))
  else localStorage.removeItem(SESSION_KEY)
  window.dispatchEvent(new Event('pos-session'))
}

let refreshing: Promise<boolean> | null = null

async function refresh(): Promise<boolean> {
  const current = readSession()
  if (!current?.refreshToken) return false
  refreshing ??= fetch(`${API_URL}/api/auth/refresh`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ refreshToken: current.refreshToken }),
  })
    .then(async (r) => {
      if (!r.ok) return false
      saveSession((await r.json()) as LoginResponse)
      return true
    })
    .catch(() => false)
    .finally(() => {
      refreshing = null
    })
  return refreshing
}

const GENERIC: Record<number, string> = {
  400: 'Revisa los datos: el servidor no los aceptó.',
  401: 'Usuario o contraseña incorrectos, o la sesión venció.',
  403: 'No tienes permiso para esta acción.',
  404: 'No se encontró lo que buscabas.',
  409: 'La operación no se puede hacer en este momento.',
  429: 'Demasiados intentos. Espera un momento y vuelve a intentar.',
}

async function errorFrom(response: Response): Promise<ApiError> {
  let message = GENERIC[response.status] ?? `Error ${response.status}`
  try {
    const body = await response.json()
    message = body.detail || body.title || message
  } catch {
    // Not JSON (proxy, network): keep the generic message.
  }
  if (response.status === 502 || response.status === 503 || response.status === 504) {
    message = 'El servidor está despertando o no responde. Intenta de nuevo en un momento.'
  }
  return new ApiError(response.status, message)
}

type Query = Record<string, string | number | boolean | undefined | null>

function url(path: string, query?: Query) {
  const params = new URLSearchParams()
  Object.entries(query ?? {}).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') params.set(key, String(value))
  })
  const search = params.toString()
  return `${API_URL}${path}${search ? `?${search}` : ''}`
}

async function send(method: string, path: string, body?: unknown, query?: Query, retry = true): Promise<Response> {
  const session = readSession()
  let response: Response
  try {
    response = await fetch(url(path, query), {
      method,
      headers: {
        ...(body !== undefined ? { 'Content-Type': 'application/json' } : {}),
        ...(session?.accessToken ? { Authorization: `Bearer ${session.accessToken}` } : {}),
      },
      body: body !== undefined ? JSON.stringify(body) : undefined,
    })
  } catch {
    throw new ApiError(0, 'Sin conexión con el servidor.')
  }
  if (response.status === 401 && retry && session?.refreshToken) {
    if (await refresh()) return send(method, path, body, query, false)
    saveSession(null)
  }
  if (!response.ok) throw await errorFrom(response)
  return response
}

/** JSON call; null on 204 (no content) or 404 when `missingIsNull`. */
export async function api<T>(
  method: 'GET' | 'POST' | 'PUT' | 'DELETE',
  path: string,
  options: { body?: unknown; query?: Query; missingIsNull?: boolean } = {},
): Promise<T> {
  try {
    const response = await send(method, path, options.body, options.query)
    if (response.status === 204) return null as T
    const text = await response.text()
    return (text ? JSON.parse(text) : null) as T
  } catch (error) {
    if (options.missingIsNull && error instanceof ApiError && error.status === 404) return null as T
    throw error
  }
}

/** Downloads a file (for example the Excel report) with the session token. */
export async function download(path: string, query: Query, fileName: string) {
  const response = await send('GET', path, undefined, query)
  const blob = await response.blob()
  const link = document.createElement('a')
  link.href = URL.createObjectURL(blob)
  link.download = fileName
  link.click()
  URL.revokeObjectURL(link.href)
}

export async function login(username: string, password: string): Promise<LoginResponse> {
  const response = await fetch(`${API_URL}/api/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password }),
  }).catch(() => {
    throw new ApiError(0, 'Sin conexión con el servidor.')
  })
  if (!response.ok) throw await errorFrom(response)
  const session = (await response.json()) as LoginResponse
  saveSession(session)
  return session
}

export async function logout() {
  const session = readSession()
  saveSession(null)
  if (session?.refreshToken) {
    await fetch(`${API_URL}/api/auth/logout`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ refreshToken: session.refreshToken }),
    }).catch(() => undefined)
  }
}
