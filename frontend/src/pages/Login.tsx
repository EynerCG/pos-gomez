import { useState, type FormEvent } from 'react'
import { IconEye, IconEyeOff, IconLock, IconUser } from '@tabler/icons-react'
import { useBrand } from '../app/brand'
import { useSession } from '../app/session'
import { Button, ErrorNote, Field, Input } from '../ui/kit'

export default function Login() {
  const { signIn } = useSession()
  const brand = useBrand()
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [busy, setBusy] = useState(false)
  const [showPassword, setShowPassword] = useState(false)
  const [error, setError] = useState<unknown>(null)

  async function submit(event: FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError(null)
    try {
      await signIn(username.trim(), password)
    } catch (e) {
      setError(e)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="grid min-h-full lg:grid-cols-[1.1fr_1fr]">
      <div className="relative hidden lg:flex flex-col justify-between bg-nav p-12 text-nav-ink overflow-hidden">
        <div className="flex items-center gap-3">
          <img src="/favicon.svg" alt="" className="size-11" />
          <div>
            <div className="text-xl font-extrabold text-white">{brand}</div>
            <div className="text-sm text-nav-ink-2">Compraventa de oro</div>
          </div>
        </div>
        <div className="relative z-10 max-w-md">
          <p className="text-4xl font-extrabold leading-tight text-white">
            Cada gramo, <span className="text-gold">bien pesado</span> y bien pagado.
          </p>
        </div>
        <div />
        <svg aria-hidden className="absolute -right-24 -bottom-24 size-[420px] opacity-[0.09]" viewBox="0 0 100 100">
          <path d="M20 38 32 20h36l12 18-30 50z" fill="none" stroke="#E3B95B" strokeWidth="2.5" strokeLinejoin="round" />
          <path d="M20 38h60M38 38l12 50 12-50M32 20l6 18 12-18 12 18 6-18" fill="none" stroke="#E3B95B" strokeWidth="1.6" strokeLinejoin="round" />
        </svg>
      </div>

      <div className="flex items-center justify-center p-6">
        <form onSubmit={submit} className="w-full max-w-sm">
          <img src="/favicon.svg" alt="" className="size-11 lg:hidden mb-6" />
          <h1 className="mb-7 text-2xl font-extrabold text-ink">Iniciar sesión</h1>
          <div className="flex flex-col gap-4">
            <Field label="Usuario">
              <div className="relative">
                <IconUser size={18} className="absolute left-3 top-1/2 -translate-y-1/2 text-ink-3" />
                <Input autoFocus autoComplete="username" value={username} onChange={(e) => setUsername(e.target.value)} className="pl-10 w-full" required />
              </div>
            </Field>
            <Field label="Contraseña">
              <div className="relative">
                <IconLock size={18} className="absolute left-3 top-1/2 -translate-y-1/2 text-ink-3" />
                <Input
                  type={showPassword ? 'text' : 'password'}
                  autoComplete="current-password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  className="pl-10 pr-11 w-full"
                  required
                />
                <button
                  type="button"
                  onClick={() => setShowPassword((v) => !v)}
                  className="absolute right-1.5 top-1/2 -translate-y-1/2 grid place-items-center size-8 rounded-md text-ink-3 hover:text-ink"
                  aria-label={showPassword ? 'Ocultar contraseña' : 'Mostrar contraseña'}
                  aria-pressed={showPassword}
                >
                  {showPassword ? <IconEyeOff size={18} /> : <IconEye size={18} />}
                </button>
              </div>
            </Field>
            <ErrorNote error={error} />
            <Button type="submit" variant="primary" busy={busy} className="h-11 mt-1">
              Entrar
            </Button>
            {busy && <p className="text-xs text-ink-3 text-center">El primer acceso del día puede tardar unos segundos.</p>}
            <p className="text-xs text-ink-3 text-center">
              ¿Olvidaste tu contraseña? Pídele al dueño una nueva.
            </p>
          </div>
        </form>
      </div>
    </div>
  )
}
