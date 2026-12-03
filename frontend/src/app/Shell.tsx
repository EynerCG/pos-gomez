// Frame of the app: emerald sidebar, market ribbon on top, and the page.
import { NavLink, Outlet } from 'react-router-dom'
import {
  IconBuildingBank,
  IconCashRegister,
  IconChartPie,
  IconCoins,
  IconFlame,
  IconLogout,
  IconMoon,
  IconReportAnalytics,
  IconScale,
  IconSun,
} from '@tabler/icons-react'
import { useEffect, useState, type ReactNode } from 'react'
import { useSession } from './session'
import { useLatestQuote, useRates } from '../api/queries'
import { dateTime, money, number } from '../lib/format'
import { cx } from '../ui/kit'

const sections: { title: string; items: { to: string; label: string; icon: ReactNode; ownerOnly?: boolean }[] }[] = [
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
]

function useTheme() {
  const [theme, setTheme] = useState(() => document.documentElement.dataset.theme ?? 'light')
  useEffect(() => {
    document.documentElement.dataset.theme = theme
    localStorage.setItem('pos.theme', theme)
  }, [theme])
  return [theme, () => setTheme((t) => (t === 'dark' ? 'light' : 'dark'))] as const
}

function MarketRibbon() {
  const quote = useLatestQuote()
  const rates = useRates()
  const missing = (rates.data ?? []).some((r) => !r.rate)
  const expired = (rates.data ?? []).some((r) => r.rate && r.expired)
  const q = quote.data
  return (
    <div className="flex items-center gap-5 overflow-x-auto whitespace-nowrap border-b border-line bg-surface-2 px-6 h-10 text-[13px]">
      <span className="text-ink-3 font-semibold uppercase tracking-wide text-[11px]">Mercado</span>
      <span>
        Oro <b className="num text-gold-ink font-semibold">USD {q?.usdPerOunce != null ? number(q.usdPerOunce, 1) : '—'}</b>
        <span className="text-ink-3">/oz</span>
      </span>
      <span>
        TRM <b className="num font-semibold">{q?.trm != null ? number(q.trm, 2) : '—'}</b>
      </span>
      <span>
        Gramo fino <b className="num text-gold-ink font-semibold">{money(q?.fineGramPrice?.amount)}</b>
      </span>
      {q?.quotedAt && <span className="text-ink-3">{dateTime(q.quotedAt)}</span>}
      <span className={cx('ml-auto font-semibold', missing || expired ? 'text-warn' : 'text-ok')}>
        {rates.isLoading ? '' : missing ? '● Faltan tarifas' : expired ? '● Hay tarifas vencidas' : '● Tarifas vigentes'}
      </span>
    </div>
  )
}

export default function Shell() {
  const { me, session, isOwner, branches, branchId, setBranchId, signOut } = useSession()
  const [theme, toggleTheme] = useTheme()
  const user = session?.user

  return (
    <div className="grid h-dvh overflow-hidden grid-cols-[232px_minmax(0,1fr)]">
      <aside className="flex flex-col bg-nav text-nav-ink">
        <div className="flex items-center gap-2.5 px-5 h-16">
          <img src="/favicon.svg" alt="" className="size-8" />
          <div className="leading-tight">
            <div className="font-extrabold text-[15px] text-white">Gómez Oro</div>
            <div className="text-[11px] text-nav-ink-2">Compraventa de oro</div>
          </div>
        </div>

        {isOwner && branches.length > 0 && (
          <div className="px-4 pb-3">
            <label className="text-[11px] uppercase tracking-wide text-nav-ink-2 font-semibold">Sede</label>
            <select
              value={branchId ?? ''}
              onChange={(e) => setBranchId(e.target.value)}
              className="mt-1 w-full h-9 rounded-lg bg-nav-2 text-white text-sm px-2 border border-white/10 outline-none focus:border-gold"
            >
              {branches.map((b) => (
                <option key={b.id} value={b.id}>
                  {b.name}
                </option>
              ))}
            </select>
          </div>
        )}

        <nav className="flex-1 overflow-y-auto px-3 py-2">
          {sections.map((section) => (
            <div key={section.title} className="mb-4">
              <div className="px-2 pb-1.5 text-[11px] uppercase tracking-wide text-nav-ink-2 font-semibold">{section.title}</div>
              {section.items.map((item) => (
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
          ))}
        </nav>

        <div className="border-t border-white/10 px-4 py-3">
          <div className="text-sm font-semibold text-white truncate">{user?.name ?? user?.username}</div>
          <div className="text-xs text-nav-ink-2">{me?.role === 'OWNER' ? 'Dueño' : 'Administrador'}</div>
          <div className="mt-2 flex gap-1">
            <button
              onClick={toggleTheme}
              className="grid place-items-center size-9 rounded-lg hover:bg-white/10"
              title={theme === 'dark' ? 'Tema claro' : 'Tema oscuro'}
              aria-label="Cambiar tema"
            >
              {theme === 'dark' ? <IconSun size={18} /> : <IconMoon size={18} />}
            </button>
            <button
              onClick={signOut}
              className="flex items-center gap-2 rounded-lg px-3 h-9 text-sm hover:bg-white/10"
            >
              <IconLogout size={18} /> Salir
            </button>
          </div>
        </div>
      </aside>

      <div className="flex min-h-0 min-w-0 flex-col">
        <MarketRibbon />
        <main className="flex-1 overflow-y-auto px-6 py-6">
          <Outlet />
        </main>
      </div>
    </div>
  )
}
