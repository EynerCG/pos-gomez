// Small building blocks with the "esmeralda y oro" identity.
import { createContext, useContext, useEffect, useId, useMemo, useState } from 'react'
import type { ButtonHTMLAttributes, InputHTMLAttributes, ReactNode, Ref, SelectHTMLAttributes } from 'react'
import { IconAlertTriangle, IconLoader2 } from '@tabler/icons-react'

const cx = (...parts: (string | false | null | undefined)[]) => parts.filter(Boolean).join(' ')

type ButtonProps = ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: 'primary' | 'secondary' | 'ghost' | 'danger' | 'gold'
  busy?: boolean
  icon?: ReactNode
}

export function Button({ variant = 'secondary', busy, icon, className, children, disabled, ...rest }: ButtonProps) {
  const styles = {
    primary: 'bg-primary text-on-primary hover:bg-primary-hover',
    gold: 'bg-gold text-[#2b1d03] hover:brightness-105',
    secondary: 'bg-surface text-ink border border-line-strong hover:bg-surface-2',
    ghost: 'text-ink-2 hover:bg-surface-2 hover:text-ink',
    danger: 'bg-danger-soft text-danger border border-danger/30 hover:brightness-95',
  }[variant]
  return (
    <button
      {...rest}
      disabled={disabled || busy}
      className={cx(
        'inline-flex items-center justify-center gap-2 rounded-lg px-3.5 h-10 text-sm font-semibold transition',
        'disabled:opacity-60 disabled:cursor-not-allowed active:scale-[0.98]',
        styles,
        className,
      )}
    >
      {busy ? <IconLoader2 size={18} className="animate-spin" /> : icon}
      {children}
    </button>
  )
}

export function Card({ className, children }: { className?: string; children: ReactNode }) {
  return <section className={cx('rounded-2xl border border-line bg-surface', className)}>{children}</section>
}

export function CardHeader({ title, hint, action }: { title: ReactNode; hint?: ReactNode; action?: ReactNode }) {
  return (
    <div className="flex items-start justify-between gap-3 px-5 pt-4 pb-3">
      <div>
        <h2 className="text-[15px] font-bold text-ink">{title}</h2>
        {hint && <p className="text-sm text-ink-2 mt-0.5">{hint}</p>}
      </div>
      {action && <div className="shrink-0 whitespace-nowrap">{action}</div>}
    </div>
  )
}

/** The error or hint of a Field reaches its Input or Select also when something wraps it (an icon, a "$"). */
const FieldAria = createContext<{ 'aria-invalid'?: boolean; 'aria-describedby'?: string }>({})

export function Field({ label, hint, error, children }: { label: string; hint?: ReactNode; error?: string | null; children: ReactNode }) {
  const id = useId()
  const described = !!(error || hint)
  const aria = useMemo(() => ({ 'aria-invalid': error ? true : undefined, 'aria-describedby': described ? id : undefined }), [error, described, id])
  return (
    <label className="flex flex-col gap-1.5 text-sm">
      <span className="font-semibold text-ink-2">{label}</span>
      <FieldAria value={aria}>{children}</FieldAria>
      {error ? (
        <span id={id} className="text-danger text-xs font-semibold">
          {error}
        </span>
      ) : (
        hint && (
          <span id={id} className="text-ink-3 text-xs">
            {hint}
          </span>
        )
      )}
    </label>
  )
}

const inputStyle =
  'h-10 rounded-lg border border-line-strong bg-surface px-3 text-ink placeholder:text-ink-3 outline-none ' +
  'focus:border-gold focus:ring-2 focus:ring-gold/25 transition ' +
  'aria-[invalid=true]:border-danger aria-[invalid=true]:ring-2 aria-[invalid=true]:ring-danger/15'

export function Input({ className, ...rest }: InputHTMLAttributes<HTMLInputElement> & { ref?: Ref<HTMLInputElement> }) {
  return <input {...useContext(FieldAria)} {...rest} className={cx(inputStyle, className)} />
}

export function Select({ className, children, ...rest }: SelectHTMLAttributes<HTMLSelectElement>) {
  return (
    <select {...useContext(FieldAria)} {...rest} className={cx(inputStyle, 'pr-8', className)}>
      {children}
    </select>
  )
}

export function Badge({ tone = 'neutral', children }: { tone?: 'neutral' | 'ok' | 'warn' | 'danger' | 'gold' | 'emerald'; children: ReactNode }) {
  const styles = {
    neutral: 'bg-surface-2 text-ink-2 border-line',
    ok: 'bg-ok-soft text-ok border-ok/25',
    warn: 'bg-warn-soft text-warn border-warn/25',
    danger: 'bg-danger-soft text-danger border-danger/25',
    gold: 'bg-gold-soft text-gold-ink border-gold/30',
    emerald: 'bg-emerald-soft text-emerald-ink border-emerald-ink/20',
  }[tone]
  return <span className={cx('inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 text-xs font-semibold', styles)}>{children}</span>
}

export function Stat({ label, value, hint, tone }: { label: string; value: ReactNode; hint?: ReactNode; tone?: 'gold' }) {
  return (
    <div className="rounded-2xl border border-line bg-surface px-5 py-4">
      <div className="text-xs font-semibold uppercase tracking-wide text-ink-3">{label}</div>
      <div className={cx('num mt-1.5 text-2xl font-semibold', tone === 'gold' ? 'text-gold-ink' : 'text-ink')}>{value}</div>
      {hint && <div className="mt-1 text-xs text-ink-2">{hint}</div>}
    </div>
  )
}

export function ErrorNote({ error }: { error: unknown }) {
  if (!error) return null
  const message = error instanceof Error ? error.message : String(error)
  return (
    <div role="alert" className="flex items-start gap-2 rounded-xl border border-danger/30 bg-danger-soft px-3.5 py-2.5 text-sm text-danger">
      <IconAlertTriangle size={18} className="mt-0.5 shrink-0" />
      <span>{message}</span>
    </div>
  )
}

/**
 * Spinner. After a few seconds it says why it may take long (the server wakes up after a while idle) and, with
 * {@code onRetry}, offers to try again.
 */
export function Loading({ label = 'Cargando…', onRetry }: { label?: string; onRetry?: () => void }) {
  const [slow, setSlow] = useState(false)
  useEffect(() => {
    const t = setTimeout(() => setSlow(true), 6000)
    return () => clearTimeout(t)
  }, [])
  return (
    <div className="flex flex-col items-center gap-2 py-10 text-center text-sm text-ink-2" role="status">
      <span className="flex items-center gap-2">
        <IconLoader2 size={18} className="animate-spin" /> {label}
      </span>
      {slow && (
        <span className="max-w-sm text-ink-3">
          El servidor está tardando en responder; si estuvo inactivo puede demorar hasta un minuto.
          {onRetry && (
            <button type="button" onClick={onRetry} className="ml-1 font-semibold text-emerald-ink underline underline-offset-2">
              Reintentar
            </button>
          )}
        </span>
      )}
    </div>
  )
}

/** Short empty state: what is missing, why, and (with {@code action}) what to do next. */
export function Empty({ icon, title, children, action }: { icon: ReactNode; title: string; children?: ReactNode; action?: ReactNode }) {
  return (
    <div className="flex flex-wrap items-center gap-x-4 gap-y-2 px-5 py-5">
      <div className="grid size-10 shrink-0 place-items-center rounded-xl bg-emerald-soft text-emerald-ink">{icon}</div>
      <div className="min-w-[12rem] flex-1">
        <div className="font-bold text-ink">{title}</div>
        {children && <div className="text-sm text-ink-2">{children}</div>}
      </div>
      {action && <div className="shrink-0 max-sm:pl-14">{action}</div>}
    </div>
  )
}

export function Segmented<T extends string>({ value, options, onChange, label }: { value: T; options: { value: T; label: string }[]; onChange: (v: T) => void; label: string }) {
  return (
    <div role="radiogroup" aria-label={label} className="inline-flex rounded-lg border border-line-strong bg-surface-2 p-0.5">
      {options.map((o) => (
        <button
          key={o.value}
          type="button"
          role="radio"
          aria-checked={value === o.value}
          onClick={() => onChange(o.value)}
          className={cx(
            'rounded-md px-3 h-8 pointer-coarse:h-11 text-sm font-semibold transition',
            value === o.value ? 'bg-gold-soft text-gold-ink shadow-[inset_0_0_0_1px_var(--c-gold)]' : 'text-ink-2 hover:text-ink',
          )}
        >
          {o.label}
        </button>
      ))}
    </div>
  )
}

export function PageHeader({ title, subtitle, actions }: { title: string; subtitle?: ReactNode; actions?: ReactNode }) {
  return (
    <div className="flex flex-wrap items-end justify-between gap-3 mb-4">
      <div>
        <h1 className="text-2xl font-extrabold tracking-tight text-ink">{title}</h1>
        {subtitle && <p className="text-sm text-ink-2 mt-0.5">{subtitle}</p>}
      </div>
      {actions && <div className="flex gap-2">{actions}</div>}
    </div>
  )
}

export { cx }
