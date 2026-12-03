// Frame of the app: emerald sidebar (a drawer on phones), market ribbon on top, and the page.
import { Link, NavLink, Outlet, useLocation } from 'react-router-dom'
import {
  IconBuildingBank,
  IconBuildingStore,
  IconCashRegister,
  IconChartPie,
  IconCoins,
  IconFlame,
  IconLogout,
  IconMenu2,
  IconMoon,
  IconPencil,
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
import { gramsInPriceUnit, PRICE_UNITS, useLatestQuote, useRates, useSettings, type PriceUnit } from '../api/queries'
import { dateTime, money, number } from '../lib/format'
import { cx } from '../ui/kit'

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
    title: 'Oro y precios',
    items: [
      { to: '/tablero', label: 'Tablero', icon: <IconChartPie size={19} /> },
      { to: '/tarifas', label: 'Tarifas', icon: <IconCoins size={19} /> },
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
    <span className="flex flex-col justify-center border-l border-line pl-4 leading-tight">
      <span className="text-[10px] font-semibold uppercase tracking-wide text-ink-3">{label}</span>
      <span>{children}</span>
    </span>
  )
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
          <Link to="/tarifas" className="ml-2 font-semibold text-emerald-ink underline underline-offset-2">
            Consultarla en Tarifas
          </Link>
        )}
      </span>
    )
  } else {
    body = (
      <>
        <Figure label="Oro USD/oz">
          <b className="num font-semibold text-gold-ink">{number(q.usdPerOunce, 2)}</b>
        </Figure>
        <Figure label="TRM">
          <b className="num font-semibold">${number(q.trm, 2)}</b>
        </Figure>
        <Figure
          label={
            <span className="flex items-center gap-1">
              Oro fino por
              <select
                value={unit}
                onChange={(e) => pickUnit(e.target.value as PriceUnit)}
                aria-label="Unidad para ver el precio del oro fino"
                className="h-5 rounded border border-line-strong bg-surface px-1 text-[11px] font-semibold normal-case tracking-normal text-ink outline-none focus:border-gold"
              >
                {Object.entries(PRICE_UNITS).map(([key, u]) => (
                  <option key={key} value={key}>
                    {u.label}
                  </option>
                ))}
              </select>
            </span>
          }
        >
          <b className="num font-semibold text-gold-ink">
            {q.fineGramPrice?.amount != null ? money(q.fineGramPrice.amount * gramsInPriceUnit(unit, settings.data)) : '—'}
          </b>
        </Figure>
        <Figure label={q.source?.startsWith('Automático') ? 'Consulta automática' : 'Registrada a mano'}>
          <span className="text-ink-2" title={q.source ?? undefined}>
            {dateTime(q.quotedAt)}
          </span>
        </Figure>
      </>
    )
  }

  return (
    <div className="flex h-12 items-center gap-4 overflow-x-auto whitespace-nowrap border-b border-line bg-surface-2 px-4 text-[13px] lg:px-6">
      <span className="order-[-2] text-[11px] font-semibold uppercase tracking-wide text-ink-3 lg:order-none">Mercado</span>
      {body}
      {isOwner && !quote.isLoading && (
        // On phones the actions come first so they are not hidden at the end of the scrolling ribbon.
        <span className="order-[-1] flex items-center gap-1.5 lg:order-none">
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
          <Link
            to="/tarifas#cotizacion-manual"
            title="Registrar el precio a mano"
            className="inline-flex h-8 items-center gap-1.5 rounded-lg border border-line-strong bg-surface px-3 text-[13px] font-semibold text-ink hover:border-emerald-ink hover:text-emerald-ink"
          >
            <IconPencil size={15} /> A mano
          </Link>
        </span>
      )}
      <span className={cx('ml-auto font-semibold', missing || expired ? 'text-warn' : 'text-ok')}>
        {rates.isLoading || rates.error ? '' : missing ? '● Faltan tarifas' : expired ? '● Hay tarifas vencidas' : '● Tarifas vigentes'}
      </span>
    </div>
  )
}

/** The owner always sees where they are working, including while loading, on failure and with no branches. */
function BranchPicker({ onDone }: { onDone: () => void }) {
  const { isOwner, me, branches, branchesStatus, branchId, branchName, setBranchId } = useSession()
  const label = <div className="text-[11px] uppercase tracking-wide text-nav-ink-2 font-semibold">Sede</div>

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

export default function Shell() {
  const { me, session, isOwner, signOut } = useSession()
  const [theme, toggleTheme] = useTheme()
  const [menuOpen, setMenuOpen] = useState(false)
  const location = useLocation()
  const user = session?.user
  const role = me?.role === 'OWNER' ? 'Dueño · ve todas las sedes' : 'Administrador · trabaja en su sede'

  useEffect(() => setMenuOpen(false), [location.pathname])

  return (
    <div className="h-dvh overflow-hidden lg:grid lg:grid-cols-[232px_minmax(0,1fr)]">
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
        <div className="flex items-center gap-2.5 px-5 h-16">
          <img src="/favicon.svg" alt="" className="size-8" />
          <div className="leading-tight flex-1">
            <div className="font-extrabold text-[15px] text-white">Gómez Oro</div>
            <div className="text-[11px] text-nav-ink-2">Compraventa de oro</div>
          </div>
          <button onClick={() => setMenuOpen(false)} className="lg:hidden grid place-items-center size-9 rounded-lg hover:bg-white/10" aria-label="Cerrar menú">
            <IconX size={20} />
          </button>
        </div>

        <BranchPicker onDone={() => setMenuOpen(false)} />

        <nav aria-label="Secciones" className="flex-1 overflow-y-auto px-3 py-2">
          {sections.map((section) => {
            const items = section.items.filter((i) => !i.ownerOnly || isOwner)
            if (!items.length) return null
            return (
              <div key={section.title} className="mb-4">
                <div className="px-2 pb-1.5 text-[11px] uppercase tracking-wide text-nav-ink-2 font-semibold">{section.title}</div>
                {items.map((item) => (
                  <NavLink
                    key={item.to}
                    to={item.to}
                    className={({ isActive }) =>
                      cx(
                        'flex items-center gap-3 rounded-lg px-3 h-10 text-sm font-semibold transition',
                        isActive ? 'bg-nav-2 text-white shadow-[inset_3px_0_0_var(--c-gold)]' : 'hover:bg-white/5',
                      )
                    }
                  >
                    {item.icon}
                    {item.label}
                  </NavLink>
                ))}
              </div>
            )
          })}
        </nav>

        <div className="border-t border-white/10 px-4 py-3">
          <div className="text-sm font-semibold text-white truncate">{user?.name ?? user?.username}</div>
          <div className="text-xs text-nav-ink-2">{me ? role : ''}</div>
          <div className="mt-2 flex gap-1">
            <button
              onClick={toggleTheme}
              className="grid place-items-center size-9 rounded-lg hover:bg-white/10"
              title={theme === 'dark' ? 'Tema claro' : 'Tema oscuro'}
              aria-label={theme === 'dark' ? 'Cambiar a tema claro' : 'Cambiar a tema oscuro'}
            >
              {theme === 'dark' ? <IconSun size={18} /> : <IconMoon size={18} />}
            </button>
            <button onClick={signOut} className="flex items-center gap-2 rounded-lg px-3 h-9 text-sm hover:bg-white/10">
              <IconLogout size={18} /> Salir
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
        <main id="contenido" tabIndex={-1} className="flex-1 overflow-y-auto px-4 py-5 lg:px-6 lg:py-6 outline-none">
          <Outlet />
        </main>
      </div>
    </div>
  )
}
