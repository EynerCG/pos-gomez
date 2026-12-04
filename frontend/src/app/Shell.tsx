// Frame of the app: emerald sidebar (a drawer on phones), market ribbon on top, and the page.
import { Link, NavLink, Outlet, useLocation } from 'react-router-dom'
import {
  IconBuildingBank,
  IconBuildingStore,
  IconChevronsLeft,
  IconChevronsRight,
  IconDotsVertical,
  IconKey,
  IconCashRegister,
  IconChartPie,
  IconCoins,
  IconFlame,
  IconLogout,
  IconMenu2,
  IconMoon,
  IconClock,
  IconRefresh,
  IconReportAnalytics,
  IconScale,
  IconSun,
  IconX,
} from '@tabler/icons-react'
import { useEffect, useState, type ReactNode } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { api } from '../api/client'
import type { MarketCheck } from '../api/types'
import { useToast } from './toast'
import { useSession } from './session'
import { gramsInPriceUnit, PRICE_UNITS, useCurrentShift, useLatestQuote, useRates, useSettings, type PriceUnit } from '../api/queries'
import { dateTime, money, number, time } from '../lib/format'
import { Button, cx, ErrorNote, Field, Input } from '../ui/kit'

interface NavItem {
  to: string
  label: string
  icon: ReactNode
  ownerOnly?: boolean
}

const sections: { title: string; items: NavItem[] }[] = [
  {
    title: 'Operación',
    items: [
      { to: '/comprar', label: 'Comprar oro', icon: <IconScale size={19} /> },
      { to: '/turno', label: 'Turno y caja', icon: <IconCashRegister size={19} /> },
      { to: '/boveda', label: 'Bóveda', icon: <IconBuildingBank size={19} /> },
      { to: '/fundicion', label: 'Fundición', icon: <IconFlame size={19} /> },
    ],
  },
  {
    title: 'Análisis y precios',
    items: [
      { to: '/tablero', label: 'Tablero', icon: <IconChartPie size={19} /> },
      { to: '/base', label: 'Base de compra', icon: <IconCoins size={19} /> },
      { to: '/reportes', label: 'Reportes', icon: <IconReportAnalytics size={19} /> },
    ],
  },
  {
    title: 'Administración',
    items: [{ to: '/sedes', label: 'Sedes', icon: <IconBuildingStore size={19} />, ownerOnly: true }],
  },
]

function useTheme() {
  const [theme, setTheme] = useState(() => document.documentElement.dataset.theme ?? 'light')
  useEffect(() => {
    document.documentElement.dataset.theme = theme
    localStorage.setItem('pos.theme', theme)
  }, [theme])
  return [theme, () => setTheme((t) => (t === 'dark' ? 'light' : 'dark'))] as const
}

/** One figure of the market ribbon: a small label over its value, with a divider on the left. */
function Figure({ label, children }: { label: ReactNode; children: ReactNode }) {
  return (
    <span className="flex flex-col justify-center leading-tight md:border-l md:border-line md:pl-4">
      <span className="text-[11px] font-semibold uppercase tracking-wide text-ink-3 md:text-[10px]">{label}</span>
      <span className="text-[15px] md:text-[13px]">{children}</span>
    </span>
  )
}

/** Small Colombian flag next to the TRM (the peso's exchange rate). */
function ColombiaFlag() {
  return (
    <svg width="16" height="11" viewBox="0 0 16 11" aria-hidden className="shrink-0 rounded-[2px] ring-1 ring-black/10">
      <rect width="16" height="5.5" fill="#FCD116" />
      <rect y="5.5" width="16" height="2.75" fill="#003893" />
      <rect y="8.25" width="16" height="2.75" fill="#CE1126" />
    </svg>
  )
}

/** "hoy, 9:51 p. m.", "ayer, 9:51 p. m." or the date, for when the quote was taken. */
function updatedAt(iso?: string | null) {
  if (!iso) return '—'
  const day = (d: Date) => d.toLocaleDateString('es-CO', { timeZone: 'America/Bogota' })
  const at = new Date(iso)
  const now = new Date()
  const yesterday = new Date(now.getTime() - 86_400_000)
  const when = day(at) === day(now) ? 'hoy' : day(at) === day(yesterday) ? 'ayer' : day(at)
  return `${when}, ${time(iso)}`
}

function MarketRibbon() {
  const quote = useLatestQuote()
  const rates = useRates()
  const { isOwner } = useSession()
  const settings = useSettings()
  const [unit, setUnit] = useState<PriceUnit>(() => {
    const saved = localStorage.getItem('pos.price-unit')
    return saved && saved in PRICE_UNITS ? (saved as PriceUnit) : 'GRAM'
  })
  const pickUnit = (u: PriceUnit) => {
    localStorage.setItem('pos.price-unit', u)
    setUnit(u)
  }
  const missing = (rates.data ?? []).some((r) => !r.rate)
  const expired = (rates.data ?? []).some((r) => r.rate && r.expired)
  const q = quote.data
  const queries = useQueryClient()
  const notify = useToast()
  // Same as "Consultar ahora" in Tarifas, so the owner doesn't have to leave the screen.
  const refresh = useMutation({
    mutationFn: () => api<MarketCheck>('POST', '/api/gold/market/refresh'),
    onSuccess: (check) => {
      queries.setQueryData(['market'], check)
      // Show the new quote right away: refetching it from a slow server left the old time on screen for a while.
      if (check.quote) queries.setQueryData(['quote-latest'], check.quote)
      queries.invalidateQueries({ queryKey: ['quote-latest'] })
      queries.invalidateQueries({ queryKey: ['analytics'] })
      notify(check.quote ? 'Precio del oro actualizado' : (check.problem ?? 'No se pudo consultar el mercado'), check.quote ? 'ok' : 'error')
    },
    onError: () => notify('No se pudo consultar el mercado. Intenta de nuevo o regístralo a mano.', 'error'),
  })

  let body: ReactNode
  if (quote.isLoading) {
    body = <span className="text-ink-3">Cargando la cotización…</span>
  } else if (quote.error) {
    body = (
      <span className="flex items-center gap-2 text-danger font-semibold">
        No se pudo cargar la cotización.
        <button onClick={() => quote.refetch()} className="inline-flex items-center gap-1 underline underline-offset-2">
          <IconRefresh size={14} /> Reintentar
        </button>
      </span>
    )
  } else if (!q) {
    body = (
      <span className="text-ink-2">
        Aún no hay cotización registrada.
        {isOwner && (
          <Link to="/base" className="ml-2 font-semibold text-emerald-ink underline underline-offset-2">
            Consultarla en Base
          </Link>
        )}
      </span>
    )
  } else {
    body = (
      <>
        {/* On narrow screens only the fine gold price stays, at a readable size; the rest is on wider ones. */}
        <span className="hidden flex-col justify-center gap-0.5 leading-tight md:flex">
          <span className="text-[10px] font-semibold uppercase tracking-wide text-ink-3">Oro USD/oz</span>
          <b className="num font-semibold text-gold-ink">{number(q.usdPerOunce, 2)}</b>
          <span className="flex h-[3px] w-full overflow-hidden rounded-full" aria-hidden>
            <span className="w-1/2 bg-[#FCD116]" />
            <span className="w-1/4 bg-[#003893]" />
            <span className="w-1/4 bg-[#CE1126]" />
          </span>
        </span>
        <span className="hidden items-center gap-2 border-l border-line pl-4 md:flex">
          <ColombiaFlag />
          <span className="flex flex-col justify-center leading-tight">
            <span className="text-[10px] font-semibold uppercase tracking-wide text-ink-3">TRM</span>
            <b className="num font-semibold">${number(q.trm, 2)}</b>
          </span>
        </span>
        <Figure label="Precio oro fino">
          <span className="flex items-center gap-1">
            <b className="num font-semibold text-gold-ink">
              {q.fineGramPrice?.amount != null ? money(q.fineGramPrice.amount * gramsInPriceUnit(unit, settings.data)) : '—'}
            </b>
            <span className="relative num font-semibold text-gold-ink hover:underline underline-offset-2">
              / {PRICE_UNITS[unit].short}
              <select
                value={unit}
                onChange={(e) => pickUnit(e.target.value as PriceUnit)}
                aria-label="Unidad para ver el precio del oro fino"
                title="Ver el precio por otra unidad"
                className="absolute inset-0 cursor-pointer opacity-0"
              >
                {Object.entries(PRICE_UNITS).map(([key, u]) => (
                  <option key={key} value={key}>
                    {u.label}
                  </option>
                ))}
              </select>
            </span>
          </span>
        </Figure>
        <span className="hidden items-center gap-2 border-l border-line pl-4 lg:flex" title={`${q.source ?? ''} · ${dateTime(q.quotedAt)}`}>
          <IconClock size={17} className="text-ink-3" />
          <span className="flex flex-col justify-center leading-tight">
            <span className="text-[10px] font-semibold uppercase tracking-wide text-ink-3">Última actualización</span>
            <span className="text-ink-2">{updatedAt(q.quotedAt).replace(/^./, (c) => c.toUpperCase())}</span>
          </span>
        </span>
      </>
    )
  }

  return (
    <div className="flex h-14 items-center gap-4 overflow-x-auto whitespace-nowrap border-b border-line bg-surface-2 px-4 text-[13px] lg:px-6">
      {body}
      {isOwner && !quote.isLoading && (
        // On phones the actions come first so they are not hidden at the end of the scrolling ribbon.
        <span className="order-1 ml-auto flex shrink-0 items-center gap-1.5">
          <button
            type="button"
            onClick={() => refresh.mutate()}
            disabled={refresh.isPending}
            title="Consultar ahora el oro internacional y la TRM"
            className="inline-flex h-8 items-center gap-1.5 rounded-lg bg-primary px-3 text-[13px] font-semibold text-on-primary hover:opacity-90 disabled:cursor-wait disabled:opacity-70"
          >
            <IconRefresh size={15} className={refresh.isPending ? 'animate-spin' : undefined} />
            {refresh.isPending ? 'Consultando…' : 'Actualizar'}
          </button>
        </span>
      )}
      {!rates.isLoading && !rates.error && (missing || expired) && (
        <Link to="/base" className="font-semibold text-warn underline-offset-2 hover:underline">
          {missing ? '● Falta base' : '● Base vencida'}
        </Link>
      )}
    </div>
  )
}

/** The owner always sees where they are working, including while loading, on failure and with no branches. */
function BranchPicker({ onDone }: { onDone: () => void }) {
  const { isOwner, me, branches, branchesStatus, branchId, branchName, setBranchId } = useSession()
  const label = <div className="text-[11px] uppercase tracking-wide text-nav-ink-2 font-semibold">Sede activa</div>

  if (!isOwner) {
    return (
      <div className="px-4 pb-3">
        {label}
        <div className="mt-1 text-sm font-semibold text-white">{branchName ?? (me ? 'Tu sede asignada' : '…')}</div>
      </div>
    )
  }
  let content: ReactNode
  if (branchesStatus.loading) {
    content = (
      <div className="mt-1 h-9 rounded-lg bg-white/10 animate-pulse px-3 text-xs leading-9 text-nav-ink-2" role="status">
        Cargando sedes…
      </div>
    )
  } else if (branchesStatus.error) {
    content = (
      <div className="mt-1 rounded-lg bg-white/10 px-3 py-2 text-xs text-white" role="alert">
        No se pudieron cargar las sedes.
        <button onClick={branchesStatus.retry} className="mt-1 flex items-center gap-1 font-semibold text-gold">
          <IconRefresh size={14} /> Reintentar
        </button>
      </div>
    )
  } else if (!branches.length) {
    content = (
      <div className="mt-1 rounded-lg bg-white/5 px-3 py-2 text-xs">
        No hay sedes activas.
        <Link to="/sedes" onClick={onDone} className="mt-1 block font-semibold text-gold">
          Crear una sede
        </Link>
      </div>
    )
  } else {
    content = (
      <select
        value={branchId ?? ''}
        onChange={(e) => setBranchId(e.target.value)}
        aria-label="Sede en la que trabajas"
        className="mt-1 w-full h-9 rounded-lg bg-nav-2 text-white text-sm px-2 border border-white/10 outline-none focus:border-gold"
      >
        {branches.map((b) => (
          <option key={b.id} value={b.id}>
            {b.name}
          </option>
        ))}
      </select>
    )
  }
  return (
    <div className="px-4 pb-3">
      {label}
      {content}
    </div>
  )
}

/** The signed-in person changes their own password: current one, new one twice. */
function PasswordDialog({ onClose }: { onClose: () => void }) {
  const notify = useToast()
  const [current, setCurrent] = useState('')
  const [next, setNext] = useState('')
  const [again, setAgain] = useState('')
  const problem = next && next.length < 8 ? 'Mínimo 8 caracteres.' : again && again !== next ? 'No coincide con la nueva.' : null
  const save = useMutation({
    mutationFn: () => api('POST', '/api/auth/password', { body: { current, next } }),
    onSuccess: () => {
      notify('Contraseña cambiada')
      onClose()
    },
  })
  useEffect(() => {
    const close = (e: KeyboardEvent) => e.key === 'Escape' && onClose()
    window.addEventListener('keydown', close)
    return () => window.removeEventListener('keydown', close)
  }, [onClose])
  return (
    <div className="fixed inset-0 z-50 grid place-items-center bg-black/40 p-4" onClick={onClose}>
      <form
        role="dialog"
        aria-modal="true"
        aria-label="Cambiar contraseña"
        className="flex w-full max-w-sm flex-col gap-3 rounded-2xl border border-line bg-surface p-5 text-ink shadow-xl"
        onClick={(e) => e.stopPropagation()}
        onSubmit={(e) => {
          e.preventDefault()
          if (current && next && again && !problem) save.mutate()
        }}
      >
        <h2 className="text-lg font-bold">Cambiar contraseña</h2>
        <Field label="Contraseña actual">
          <Input type="password" autoComplete="current-password" value={current} onChange={(e) => setCurrent(e.target.value)} autoFocus />
        </Field>
        <Field label="Nueva contraseña" error={next && next.length < 8 ? 'Mínimo 8 caracteres.' : null}>
          <Input type="password" autoComplete="new-password" value={next} onChange={(e) => setNext(e.target.value)} />
        </Field>
        <Field label="Repite la nueva" error={again && again !== next ? 'No coincide con la nueva.' : null}>
          <Input type="password" autoComplete="new-password" value={again} onChange={(e) => setAgain(e.target.value)} />
        </Field>
        <ErrorNote error={save.error} />
        <div className="mt-1 grid grid-cols-2 gap-3">
          <Button type="button" onClick={onClose}>
            Cancelar
          </Button>
          <Button type="submit" variant="primary" busy={save.isPending} disabled={!current || !next || !again || !!problem}>
            Guardar
          </Button>
        </div>
      </form>
    </div>
  )
}

function initials(name?: string | null) {
  const parts = (name ?? '').trim().split(/\s+/).filter(Boolean)
  if (!parts.length) return '?'
  return (parts.length > 1 ? parts[0][0] + parts[1][0] : parts[0].slice(0, 2)).toUpperCase()
}

export default function Shell() {
  const { me, session, isOwner, signOut, branchId } = useSession()
  const [theme, toggleTheme] = useTheme()
  const [menuOpen, setMenuOpen] = useState(false)
  const [userMenu, setUserMenu] = useState(false)
  const [password, setPassword] = useState(false)
  // On a computer the sidebar can fold down to its icons; the choice is remembered.
  const [folded, setFolded] = useState(() => localStorage.getItem('pos.sidebar') === 'folded')
  const fold = (value: boolean) => {
    localStorage.setItem('pos.sidebar', value ? 'folded' : 'open')
    setFolded(value)
    setUserMenu(false)
  }
  const shift = useCurrentShift(branchId)
  const location = useLocation()
  const user = session?.user
  const name = user?.name ?? user?.username
  const role = me?.role === 'OWNER' ? 'Dueño' : 'Administrador'
  // Folded only applies on large screens: the phone drawer always shows the labels.
  const compact = folded && !menuOpen

  useEffect(() => {
    setMenuOpen(false)
    setUserMenu(false)
  }, [location.pathname])

  return (
    <div className={cx('h-dvh overflow-hidden lg:grid', folded ? 'lg:grid-cols-[72px_minmax(0,1fr)]' : 'lg:grid-cols-[232px_minmax(0,1fr)]')}>
      <a
        href="#contenido"
        className="sr-only focus:not-sr-only focus:fixed focus:left-3 focus:top-3 focus:z-50 focus:rounded-lg focus:bg-gold focus:px-4 focus:py-2 focus:font-semibold focus:text-ink"
      >
        Saltar al contenido
      </a>

      {menuOpen && <div className="fixed inset-0 z-30 bg-black/40 lg:hidden" onClick={() => setMenuOpen(false)} aria-hidden />}

      <aside
        aria-label="Menú principal"
        className={cx(
          'fixed inset-y-0 left-0 z-40 flex w-[260px] flex-col bg-nav text-nav-ink transition-transform lg:static lg:w-auto lg:translate-x-0',
          menuOpen ? 'translate-x-0' : '-translate-x-full',
        )}
      >
        <div className={cx('flex h-16 items-center gap-2.5', compact ? 'lg:justify-center lg:px-2 px-5' : 'px-5')}>
          <img src="/favicon.svg" alt="" className={cx('size-8', compact && 'lg:hidden')} />
          <div className={cx('flex-1 leading-tight', compact && 'lg:hidden')}>
            <div className="text-[15px] font-extrabold text-white">Gómez Oro</div>
            <div className="text-[11px] text-nav-ink-2">Compraventa de oro</div>
          </div>
          <button
            onClick={() => fold(!folded)}
            className="hidden size-8 place-items-center rounded-lg border border-white/15 hover:bg-white/10 lg:grid"
            aria-label={folded ? 'Mostrar el menú' : 'Plegar el menú'}
            title={folded ? 'Mostrar el menú' : 'Plegar el menú'}
          >
            {folded ? <IconChevronsRight size={17} /> : <IconChevronsLeft size={17} />}
          </button>
          <button onClick={() => setMenuOpen(false)} className="grid size-9 place-items-center rounded-lg hover:bg-white/10 lg:hidden" aria-label="Cerrar menú">
            <IconX size={20} />
          </button>
        </div>

        <div className={cx(compact && 'lg:hidden')}>
          <BranchPicker onDone={() => setMenuOpen(false)} />
        </div>

        <nav aria-label="Secciones" className={cx('flex-1 overflow-y-auto py-2', compact ? 'px-3 lg:px-2' : 'px-3')}>
          {sections.map((section) => {
            const items = section.items.filter((i) => !i.ownerOnly || isOwner)
            if (!items.length) return null
            return (
              <div key={section.title} className="mb-4">
                <div className={cx('px-2 pb-1.5 text-[11px] font-semibold uppercase tracking-wide text-nav-ink-2', compact && 'lg:hidden')}>{section.title}</div>
                {items.map((item) => (
                  <NavLink
                    key={item.to}
                    to={item.to}
                    title={compact ? item.label : undefined}
                    className={({ isActive }) =>
                      cx(
                        'flex h-10 items-center gap-3 rounded-lg px-3 text-sm font-semibold transition',
                        compact && 'lg:justify-center lg:px-0',
                        isActive ? 'bg-nav-2 text-white shadow-[inset_3px_0_0_var(--c-gold)]' : 'hover:bg-white/5',
                      )
                    }
                  >
                    <span className="relative">
                      {item.icon}
                      {item.to === '/turno' && shift.data && compact && <span className="absolute -right-1 -top-1 hidden size-2 rounded-full bg-ok lg:block" />}
                    </span>
                    <span className={cx('flex-1', compact && 'lg:hidden')}>{item.label}</span>
                    {item.to === '/turno' && shift.data && (
                      <span className={cx('rounded-full bg-ok/20 px-2 py-0.5 text-[11px] font-semibold text-[#7ee2a8]', compact && 'lg:hidden')}>Abierto</span>
                    )}
                  </NavLink>
                ))}
              </div>
            )
          })}
        </nav>

        <div className="relative border-t border-white/10 px-3 py-3">
          <div className={cx('flex items-center gap-2.5', compact && 'lg:justify-center')}>
            <span className="grid size-9 shrink-0 place-items-center rounded-full bg-gold/25 text-xs font-bold text-gold" title={compact ? `${name} · ${role}` : undefined}>
              {initials(name)}
            </span>
            <div className={cx('min-w-0 flex-1 leading-tight', compact && 'lg:hidden')}>
              <div className="truncate text-sm font-semibold text-white">{name}</div>
              <div className="text-xs text-nav-ink-2">{me ? role : ''}</div>
            </div>
            <button
              onClick={() => setUserMenu((v) => !v)}
              className={cx('grid size-8 place-items-center rounded-lg hover:bg-white/10', compact && 'lg:hidden')}
              aria-label="Opciones de la cuenta"
              aria-expanded={userMenu}
            >
              <IconDotsVertical size={18} />
            </button>
          </div>
          {userMenu && (
            <div className="absolute bottom-full left-3 right-3 mb-1 rounded-xl border border-white/10 bg-nav-2 p-1 shadow-xl">
              <button
                onClick={() => {
                  setUserMenu(false)
                  setPassword(true)
                }}
                className="flex h-9 w-full items-center gap-2 rounded-lg px-3 text-sm hover:bg-white/10"
              >
                <IconKey size={17} /> Cambiar contraseña
              </button>
            </div>
          )}
          <div className={cx('mt-2 flex items-center gap-1 whitespace-nowrap text-sm', compact && 'lg:flex-col')}>
            <button
              onClick={toggleTheme}
              className="flex h-9 items-center gap-2 rounded-lg px-2.5 hover:bg-white/10"
              title={compact ? (theme === 'dark' ? 'Modo claro' : 'Modo oscuro') : undefined}
            >
              {theme === 'dark' ? <IconSun size={18} /> : <IconMoon size={18} />}
              <span className={cx(compact && 'lg:hidden')}>{theme === 'dark' ? 'Modo claro' : 'Modo oscuro'}</span>
            </button>
            <span className={cx('h-5 w-px bg-white/15', compact && 'lg:hidden')} aria-hidden />
            <button onClick={signOut} className="flex h-9 items-center gap-2 rounded-lg px-2.5 hover:bg-white/10" title={compact ? 'Salir' : undefined}>
              <IconLogout size={18} />
              <span className={cx(compact && 'lg:hidden')}>Salir</span>
            </button>
          </div>
        </div>
      </aside>
      <div className="flex h-full min-h-0 min-w-0 flex-col">
        <header className="flex items-center gap-3 bg-nav px-3 h-14 text-white lg:hidden">
          <button onClick={() => setMenuOpen(true)} className="grid place-items-center size-10 rounded-lg hover:bg-white/10" aria-label="Abrir menú">
            <IconMenu2 size={22} />
          </button>
          <img src="/favicon.svg" alt="" className="size-7" />
          <span className="font-extrabold">Gómez Oro</span>
        </header>
        <MarketRibbon />
        <main id="contenido" tabIndex={-1} className="flex-1 overflow-y-auto px-4 py-5 lg:px-6 lg:py-4 outline-none">
          <Outlet />
        </main>
      </div>
      {password && <PasswordDialog onClose={() => setPassword(false)} />}
    </div>
  )
}
