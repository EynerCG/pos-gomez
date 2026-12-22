// Business dashboard: what was bought and at what margin against the market, compared with the previous period;
// the daily trend, the karat mix, the sellers (new and returning), when they come, the crucible, the gold sitting in
// the vault and the cash. Alerts on top say in words what needs attention.
import { useMemo, useState, type ReactNode } from 'react'
import { Link } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import {
  IconAlertTriangle,
  IconArrowRight,
  IconBuildingStore,
  IconBulb,
  IconCashRegister,
  IconChartBar,
  IconCircleCheck,
  IconFlame,
  IconInfoCircle,
  IconLock,
  IconScale,
  IconUsers,
} from '@tabler/icons-react'
import { api } from '../api/client'
import { useRates, useSettings } from '../api/queries'
import type { Analytics } from '../api/types'
import { useSession } from '../app/session'
import { GOLD_TYPE_LABEL, dateTime, grams, money, number, today } from '../lib/format'
import { BarChart, Delta, HBars, Heatmap, LineChart, TipRow } from '../ui/charts'
import { Badge, Card, CardHeader, ErrorNote, Input, Loading, PageHeader, cx } from '../ui/kit'

type Kpis = Analytics['current']
type Preset = 'today' | '7d' | '30d' | '90d' | 'month' | 'custom'

const PRESETS: { id: Preset; label: string }[] = [
  { id: 'today', label: 'Hoy' },
  { id: '7d', label: '7 días' },
  { id: '30d', label: '30 días' },
  { id: '90d', label: '90 días' },
  { id: 'month', label: 'Este mes' },
  { id: 'custom', label: 'Rango' },
]

function shift(day: string, days: number) {
  const d = new Date(`${day}T12:00:00Z`)
  d.setUTCDate(d.getUTCDate() + days)
  return d.toISOString().slice(0, 10)
}

function rangeOf(preset: Preset, custom: { from: string; to: string }) {
  const t = today()
  switch (preset) {
    case 'today':
      return { from: t, to: t }
    case '7d':
      return { from: shift(t, -6), to: t }
    case '30d':
      return { from: shift(t, -29), to: t }
    case '90d':
      return { from: shift(t, -89), to: t }
    case 'month':
      return { from: `${t.slice(0, 8)}01`, to: t }
    default:
      return custom
  }
}

const shortDate = (day: string) => new Date(`${day}T12:00:00Z`).toLocaleDateString('es-CO', { day: 'numeric', month: 'short', timeZone: 'UTC' })
const longDate = (day: string) =>
  new Date(`${day}T12:00:00Z`).toLocaleDateString('es-CO', { weekday: 'short', day: 'numeric', month: 'short', year: 'numeric', timeZone: 'UTC' })
/** "1 compra", "3 compras". */
const count = (n: number, one: string, many: string) => `${n} ${n === 1 ? one : many}`
const compact = (v: number) =>
  v >= 1e9 ? `${number(v / 1e9, 1)} mM` : v >= 1e6 ? `${number(v / 1e6, 1)} M` : v >= 1e3 ? `${number(v / 1e3, 0)} mil` : number(v, 0)

// ---------- Alerts ----------

type AlertItem = { key: string; text: ReactNode; to: string; action: string }
type Alert = { tone: 'danger' | 'warn' | 'ok' | 'info'; title: string; text: ReactNode; to?: string; items?: AlertItem[] }

function alertsOf(a: Analytics, tolerance?: number): Alert[] {
  const out: Alert[] = []
  const c = a.current
  if (c.marginPercent != null && c.purchases > 0) {
    if (c.marginPercent < 3)
      out.push({ tone: 'danger', title: 'Margen bajo frente al mercado', text: `Pagaste el oro a ${number(c.marginPercent)} % por debajo del valor de mercado. Revisa la base.`, to: '/comprar?panel=nueva-base' })
    else if (a.previous.marginPercent != null && c.marginPercent < a.previous.marginPercent - 2)
      out.push({ tone: 'warn', title: 'El margen bajó', text: `Pasó de ${number(a.previous.marginPercent)} % a ${number(c.marginPercent)} % frente al periodo anterior.`, to: '/comprar?panel=nueva-base' })
  }
  if (c.marginPercent == null && c.purchases > 0)
    out.push({ tone: 'info', title: 'Sin cotización para comparar', text: 'Registra el precio de referencia del oro para calcular el margen frente al mercado.', to: '/comprar?panel=nueva-base' })
  if (a.smelting.lossAboveTolerance > 0) {
    const lots = a.smelting.lossLots ?? []
    const lost = lots.reduce((sum, l) => sum + l.estimatedLoss, 0)
    out.push({
      tone: 'danger',
      title: 'Merma por encima de la tolerancia',
      text: (
        <>
          {count(a.smelting.lossAboveTolerance, 'lote perdió', 'lotes perdieron')} más del {tolerance != null ? `${number(tolerance)} %` : 'permitido'} en el crisol
          {lost > 0 && (
            <>
              {' '}
              · pérdida estimada <b className="num text-ink">{money(lost)}</b>
            </>
          )}
          .
        </>
      ),
      items: lots.slice(0, 3).map((l) => ({
        key: l.lotId,
        to: `/fundicion?lote=${l.lotId}`,
        action: 'Ver lote',
        text: (
          <>
            <b className="num text-ink">Lote {l.number}</b> · merma <b className="num text-danger">{number(l.lossPercent)} %</b> ({grams(l.lossGrams)}) · {money(l.estimatedLoss)}
            <span className="block text-xs text-ink-3">
              {l.smeltedAt ? `Fundido ${dateTime(l.smeltedAt)}` : 'Sin fecha de fundición'}
              {l.createdBy ? ` · creado por ${l.createdBy}` : ''}
            </span>
          </>
        ),
      })),
      to: lots.length ? undefined : '/fundicion',
    })
  }
  const old = a.vault.find((v) => v.bucket.startsWith('Más'))
  if (old && old.items > 0)
    out.push({ tone: 'warn', title: 'Oro quieto en bóveda', text: `${grams(old.fineGrams)} de oro fino (${money(old.cost)}) lleva más de 30 días sin fundir.`, to: '/fundicion' })
  if (a.cash.shortages < 0)
    out.push({ tone: 'danger', title: 'Faltantes de caja', text: `Los cierres de turno suman ${money(Math.abs(a.cash.shortages))} de faltante.`, to: '/reportes' })
  if (c.expiredRatePurchases > 0)
    out.push({ tone: 'warn', title: 'Compras con base vencida', text: `${count(c.expiredRatePurchases, 'compra se hizo', 'compras se hicieron')} con una base más vieja de lo permitido.`, to: '/comprar?panel=nueva-base' })
  if (c.adjustedLines > 0 && (c.averageAdjustmentPercent ?? 0) >= 2)
    out.push({ tone: 'info', title: 'Precios negociados', text: `${count(c.adjustedLines, 'compra se pagó', 'compras se pagaron')} distinto a la base, en promedio ${number(c.averageAdjustmentPercent)} %.` })
  if (!out.length && c.purchases > 0) out.push({ tone: 'ok', title: 'Todo en orden', text: 'Margen, merma, bóveda y caja están dentro de lo esperado.' })
  return out
}

// ---------- Advisor summary ----------

type RatesState = 'ok' | 'missing' | 'expired' | null

/** The period in words, in plain sentences built from the same figures as the cards (rules, no AI). */
function summaryOf(a: Analytics, period: string, rates: RatesState): string[] {
  const c = a.current
  const p = a.previous
  const out: string[] = []
  if (c.purchases === 0) {
    out.push(`${period} no hubo compras.`)
  } else {
    let first = `${period} compraste ${grams(c.fineGrams)} de oro fino en ${count(c.purchases, 'compra', 'compras')} por ${money(c.paid)}`
    if (c.marginPercent != null) first += `, con un margen de ${number(c.marginPercent)} % frente al mercado`
    out.push(`${first}.`)
    if (p.purchases > 0 && p.fineGrams > 0) {
      const change = ((c.fineGrams - p.fineGrams) / p.fineGrams) * 100
      if (Math.abs(change) >= 0.5)
        out.push(`Frente al periodo anterior compraste ${number(Math.abs(change), 1)} % ${change > 0 ? 'más' : 'menos'} oro fino.`)
    }
    if (c.marginPercent != null && p.marginPercent != null && Math.abs(c.marginPercent - p.marginPercent) >= 1)
      out.push(`El margen ${c.marginPercent > p.marginPercent ? 'subió' : 'bajó'} de ${number(p.marginPercent)} % a ${number(c.marginPercent)} %.`)
  }
  const lossLots = a.smelting.lossAboveTolerance
  if (lossLots > 0) {
    const lost = (a.smelting.lossLots ?? []).reduce((sum, l) => sum + l.estimatedLoss, 0)
    out.push(`${lossLots === 1 ? 'Un lote superó' : `${lossLots} lotes superaron`} la merma tolerada${lost > 0 ? ` (pérdida estimada ${money(lost)})` : ''}.`)
  }
  const old = a.vault.find((v) => v.bucket.startsWith('Más'))
  if (old && old.items > 0) out.push(`Tienes ${grams(old.fineGrams)} de oro fino con más de 30 días en la bóveda.`)
  if (a.cash.shortages < 0) out.push(`Los cierres de caja suman ${money(Math.abs(a.cash.shortages))} de faltante.`)
  const quoted = a.daily.filter((d) => d.marketPrice != null)
  if (quoted.length > 1) {
    const from = quoted[0].marketPrice!
    const to = quoted.at(-1)!.marketPrice!
    const change = ((to - from) / from) * 100
    out.push(Math.abs(change) < 0.5 ? 'El precio del oro se mantuvo estable.' : `El precio del gramo fino ${change > 0 ? 'subió' : 'bajó'} ${number(Math.abs(change), 1)} % en el periodo.`)
  }
  if (rates === 'ok') out.push('La base está vigente.')
  else if (rates === 'expired') out.push('La base está vencida: revísala antes de comprar.')
  else if (rates === 'missing') out.push('Falta definir la base.')
  return out
}

const ALERT_STYLE = {
  danger: { box: 'border-danger/30 bg-danger-soft', icon: <IconAlertTriangle size={18} className="text-danger" />, label: 'Atención' },
  warn: { box: 'border-warn/30 bg-warn-soft', icon: <IconAlertTriangle size={18} className="text-warn" />, label: 'Revisar' },
  ok: { box: 'border-ok/30 bg-ok-soft', icon: <IconCircleCheck size={18} className="text-ok" />, label: 'Bien' },
  info: { box: 'border-line-strong bg-surface', icon: <IconInfoCircle size={18} className="text-emerald-ink" />, label: 'Dato' },
}

// ---------- Pieces ----------

function Kpi({
  label,
  value,
  hint,
  delta,
  tone,
  icon,
  info,
}: {
  label: string
  value: ReactNode
  hint?: ReactNode
  delta?: ReactNode
  tone?: 'gold' | 'ok' | 'danger'
  icon: ReactNode
  /** How the figure is calculated, on hover or keyboard focus. */
  info?: string
}) {
  return (
    <div className="rounded-2xl border border-line bg-surface px-5 py-4">
      <div className="flex items-center justify-between gap-2">
        <span className="flex items-center gap-1 text-xs font-semibold uppercase tracking-wide text-ink-3">
          {label}
          {info && (
            <button type="button" title={info} aria-label={`Cómo se calcula: ${info}`} className="cursor-help rounded text-ink-3 hover:text-ink">
              <IconInfoCircle size={14} />
            </button>
          )}
        </span>
        <span className="text-ink-3">{icon}</span>
      </div>
      <div className={cx('num mt-2 text-[1.6rem] leading-tight font-semibold', tone === 'gold' ? 'text-gold-ink' : tone === 'ok' ? 'text-ok' : tone === 'danger' ? 'text-danger' : 'text-ink')}>{value}</div>
      <div className="mt-1.5 flex flex-wrap items-center gap-x-2 gap-y-0.5 text-xs text-ink-2">
        {delta}
        {hint && <span>{hint}</span>}
      </div>
    </div>
  )
}

function Metric({ label, value, tone }: { label: string; value: ReactNode; tone?: 'ok' | 'danger' | 'gold' }) {
  return (
    <div className="min-w-0 rounded-xl bg-surface-2 px-3.5 py-3">
      <div className="truncate text-[11px] font-semibold uppercase tracking-wide text-ink-3">{label}</div>
      <div className={cx('num mt-1 font-semibold', tone === 'ok' ? 'text-ok' : tone === 'danger' ? 'text-danger' : tone === 'gold' ? 'text-gold-ink' : 'text-ink')}>{value}</div>
    </div>
  )
}

function vsPrevious(now: number | null | undefined, before: number | null | undefined, goodWhenUp = true) {
  return <Delta now={now} before={before} goodWhenUp={goodWhenUp} vs="vs. periodo anterior" />
}

const PERIOD_PHRASE: Record<Preset, string> = {
  today: 'Hoy',
  '7d': 'En los últimos 7 días',
  '30d': 'En los últimos 30 días',
  '90d': 'En los últimos 90 días',
  month: 'En lo que va del mes',
  custom: '',
}

// ---------- Page ----------

export default function DashboardPage() {
  const { branchId, branchName, isOwner } = useSession()
  const [preset, setPreset] = useState<Preset>('30d')
  const [custom, setCustom] = useState(() => ({ from: shift(today(), -29), to: today() }))
  const [allBranches, setAllBranches] = useState(false)
  const range = rangeOf(preset, custom)
  const badRange = range.from > range.to
  const scopeBranch = allBranches ? undefined : branchId

  const analytics = useQuery({
    queryKey: ['analytics', scopeBranch ?? 'all', range.from, range.to],
    queryFn: () => api<Analytics>('GET', '/api/dashboard/analytics', { query: { from: range.from, to: range.to, branchId: scopeBranch } }),
    // Wait for the branch: without it the server answers for every branch and that showed under "Solo <sede>".
    enabled: !badRange && (allBranches || !!branchId),
    placeholderData: (previous) => previous,
  })
  const settings = useSettings()
  const rates = useRates()
  const a = analytics.data
  const alerts = useMemo(() => (a ? alertsOf(a, settings.data?.smeltingLossTolerance) : []), [a, settings.data])
  const ratesState: RatesState = rates.data
    ? rates.data.some((r) => !r.rate)
      ? 'missing'
      : rates.data.some((r) => r.rate && r.expired)
        ? 'expired'
        : 'ok'
    : null
  const period = preset === 'custom' ? `Entre el ${shortDate(range.from)} y el ${shortDate(range.to)}` : PERIOD_PHRASE[preset]

  return (
    <div className="mx-auto max-w-[1320px]">
      <PageHeader
        title="Tablero"
        subtitle={
          <>
            {allBranches ? 'Todas las sedes' : branchName} · {longDate(range.from)}
            {range.from !== range.to && ` – ${longDate(range.to)}`}
          </>
        }
      />

      {/* Filters: one row above everything. */}
      <div className="mb-5 flex flex-wrap items-center gap-3 rounded-2xl border border-line bg-surface px-3 py-2.5">
        <div role="group" aria-label="Periodo" className="flex flex-wrap gap-1">
          {PRESETS.map((p) => (
            <button
              key={p.id}
              type="button"
              aria-pressed={preset === p.id}
              onClick={() => setPreset(p.id)}
              className={cx(
                'h-9 rounded-lg px-3 text-sm font-semibold transition-colors',
                preset === p.id ? 'bg-primary text-on-primary' : 'text-ink-2 hover:bg-surface-2 hover:text-ink',
              )}
            >
              {p.label}
            </button>
          ))}
        </div>
        {preset === 'custom' && (
          <div className="flex items-center gap-2">
            <Input type="date" aria-label="Desde" value={custom.from} max={today()} onChange={(e) => setCustom((c) => ({ ...c, from: e.target.value }))} />
            <span className="text-ink-3">–</span>
            <Input type="date" aria-label="Hasta" value={custom.to} max={today()} onChange={(e) => setCustom((c) => ({ ...c, to: e.target.value }))} />
          </div>
        )}
        <div className="ml-auto flex flex-wrap items-center gap-3">
          {a && (
            <span className="text-xs text-ink-3">
              Comparado con {shortDate(a.previousFrom)}
              {a.previousFrom !== a.previousTo && ` – ${shortDate(a.previousTo)}`}
            </span>
          )}
          {isOwner && (
            <div className="flex items-center gap-2 text-sm text-ink-2">
              Vista
              <div role="group" aria-label="Vista por sede" className="flex rounded-lg border border-line-strong p-0.5">
                {[
                  { all: false, label: branchName ? `Solo ${branchName}` : 'Esta sede' },
                  { all: true, label: 'Todas las sedes' },
                ].map((o) => (
                  <button
                    key={String(o.all)}
                    type="button"
                    aria-pressed={allBranches === o.all}
                    onClick={() => setAllBranches(o.all)}
                    className={cx(
                      'h-8 max-w-48 truncate rounded-md px-2.5 text-sm font-semibold transition-colors',
                      allBranches === o.all ? 'bg-primary text-on-primary' : 'text-ink-2 hover:bg-surface-2 hover:text-ink',
                    )}
                  >
                    {o.label}
                  </button>
                ))}
              </div>
            </div>
          )}
          {analytics.isFetching && a && (
            <span role="status" className="text-xs text-ink-3">
              Actualizando…
            </span>
          )}
        </div>
      </div>

      {badRange ? (
        <ErrorNote error="«Desde» no puede ser posterior a «Hasta»." />
      ) : analytics.isLoading ? (
        <Loading label="Calculando el tablero…" />
      ) : analytics.error ? (
        <ErrorNote error={analytics.error} />
      ) : a ? (
        <Body a={a} alerts={alerts} showBranches={allBranches} summary={summaryOf(a, period, ratesState)} />
      ) : null}
    </div>
  )
}

function Body({ a, alerts, showBranches, summary }: { a: Analytics; alerts: Alert[]; showBranches: boolean; summary: string[] }) {
  const c: Kpis = a.current
  const p: Kpis = a.previous
  const single = a.daily.length === 1
  const quoted = a.daily.filter((d) => d.marketPrice != null)
  const sellersTotal = Math.max(1, c.sellers)
  const vaultFine = a.vault.reduce((s, v) => s + v.fineGrams, 0)
  const vaultCost = a.vault.reduce((s, v) => s + v.cost, 0)
  const activeDays = a.daily.filter((d) => d.purchases > 0).length
  const issues = alerts.filter((al) => al.tone !== 'ok')
  const priceGap = c.paidPerFineGram != null && a.currentMarketPrice ? ((a.currentMarketPrice - c.paidPerFineGram) / a.currentMarketPrice) * 100 : null

  return (
    <div className="flex flex-col gap-5">
      {/* Advisor: the period in words. */}
      {summary.length > 0 && (
        <section aria-label="Resumen del periodo" className="flex items-start gap-3 rounded-2xl border border-gold/40 bg-surface px-5 py-4">
          <IconBulb size={20} className="mt-0.5 shrink-0 text-gold-ink" />
          <div className="min-w-0">
            <h2 className="text-sm font-bold text-ink">Resumen del asesor</h2>
            <p className="mt-0.5 text-sm leading-relaxed text-ink-2">{summary.join(' ')}</p>
          </div>
        </section>
      )}

      {alerts.length > 0 && (
        <section aria-label={issues.length ? 'Asuntos que requieren atención' : 'Estado'} className="flex flex-col gap-2">
          {issues.length > 0 && (
            <h2 className="text-xs font-semibold uppercase tracking-wide text-ink-3">
              Requiere atención · {issues.length}
            </h2>
          )}
          <div className={cx('grid gap-3', alerts.length > 1 && 'md:grid-cols-2')}>
            {alerts.map((al, i) => {
              const s = ALERT_STYLE[al.tone]
              const head = (
                <>
                  <span className="mt-0.5">{s.icon}</span>
                  <div className="min-w-0 flex-1">
                    <div className="text-sm font-bold text-ink">
                      <span className="sr-only">{s.label}: </span>
                      {al.title}
                    </div>
                    <div className="mt-0.5 text-sm text-ink-2">{al.text}</div>
                  </div>
                  {al.to && <IconArrowRight size={16} className="mt-1 shrink-0 text-ink-3" />}
                </>
              )
              return (
                <div key={i} className={cx('h-full rounded-2xl border', s.box)}>
                  {al.to ? (
                    <Link to={al.to} className="flex items-start gap-3 rounded-2xl px-4 py-3 hover:bg-surface/40">
                      {head}
                    </Link>
                  ) : (
                    <div className="flex items-start gap-3 px-4 py-3">{head}</div>
                  )}
                  {al.items && al.items.length > 0 && (
                    <ul className="mx-4 mb-3 flex flex-col divide-y divide-line rounded-xl bg-surface/70">
                      {al.items.map((it) => (
                        <li key={it.key} className="flex flex-wrap items-center gap-x-3 gap-y-1 px-3 py-2 text-sm text-ink-2">
                          <div className="min-w-0 flex-1">{it.text}</div>
                          <Link
                            to={it.to}
                            className="inline-flex h-8 items-center gap-1 rounded-lg border border-line-strong bg-surface px-3 text-sm font-semibold text-emerald-ink hover:border-emerald-ink"
                          >
                            {it.action} <IconArrowRight size={14} />
                          </Link>
                        </li>
                      ))}
                    </ul>
                  )}
                </div>
              )
            })}
          </div>
        </section>
      )}

      {/* KPIs */}
      <section aria-label="Indicadores" className="grid grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-5">
        <Kpi
          label="Pagado en compras"
          icon={<IconCashRegister size={18} />}
          tone="gold"
          value={money(c.paid)}
          delta={vsPrevious(c.paid, p.paid)}
          hint={`${count(c.purchases, 'compra', 'compras')}${c.voided ? ` · ${count(c.voided, 'anulada', 'anuladas')}` : ''}`}
        />
        <Kpi
          label="Oro fino comprado"
          icon={<IconScale size={18} />}
          value={grams(c.fineGrams)}
          delta={vsPrevious(c.fineGrams, p.fineGrams)}
          hint={`Neto: ${grams(c.netGrams)}`}
          info="Gramos de oro puro: el peso neto de cada compra por su ley."
        />
        <Kpi
          label="Margen frente al mercado"
          icon={<IconChartBar size={18} />}
          tone={c.margin == null ? undefined : c.margin >= 0 ? 'ok' : 'danger'}
          value={c.margin == null ? '—' : money(c.margin)}
          delta={c.marginPercent != null && <Badge tone={c.marginPercent >= 3 ? 'ok' : 'danger'}>{number(c.marginPercent)} % del valor</Badge>}
          hint={c.marketValue != null ? `Valor de mercado: ${money(c.marketValue)}` : 'Sin cotización en el periodo'}
          info="Valor del oro fino al precio de referencia vigente en el momento de cada compra, menos lo pagado. El % es sobre ese valor de mercado."
        />
        <Kpi
          label="Compra promedio"
          icon={<IconUsers size={18} />}
          value={money(c.averageTicket)}
          delta={vsPrevious(c.averageTicket, p.averageTicket)}
          hint={count(c.sellers, 'vendedor', 'vendedores')}
        />
        <Kpi
          label="Pagado por gramo fino"
          icon={<IconScale size={18} />}
          value={money(c.paidPerFineGram)}
          delta={vsPrevious(c.paidPerFineGram, p.paidPerFineGram, false)}
          hint={a.currentMarketPrice ? `Mercado hoy: ${money(a.currentMarketPrice)}${priceGap != null ? ` · ${number(priceGap, 1)} % menos` : ''}` : undefined}
          info="Promedio pagado por gramo fino comparado con el precio de HOY. El margen usa el precio vigente en cada compra; por eso los dos porcentajes no coinciden."
        />
      </section>

      {/* Trend + market */}
      <div className="grid grid-cols-1 gap-5 xl:grid-cols-[minmax(0,1.7fr)_minmax(0,1fr)]">
        <Card>
          <CardHeader
            title="Compras por día"
            hint={
              single
                ? 'Elige un periodo más largo para ver la tendencia.'
                : `Compras en ${activeDays} de ${count(a.daily.length, 'día', 'días')}.`
            }
          />
          <div className="px-3 pb-4">
            {c.purchases === 0 ? (
              <p className="px-2 pb-4 text-sm text-ink-2">No hubo compras en este periodo.</p>
            ) : (
              <BarChart
                ariaLabel="Pesos pagados por día"
                data={a.daily}
                value={(d) => d.paid}
                label={(d) => shortDate(d.day)}
                axisFormat={compact}
                tooltip={(d) => (
                  <div className="flex flex-col gap-1">
                    <div className="mb-0.5 font-bold text-ink">{longDate(d.day)}</div>
                    <TipRow label="Pagado" value={money(d.paid)} swatch="var(--c-primary)" />
                    <TipRow label="Compras" value={d.purchases} />
                    <TipRow label="Oro fino" value={grams(d.fineGrams)} />
                    {d.marketPrice != null && <TipRow label="Gramo fino (mercado)" value={money(d.marketPrice)} />}
                  </div>
                )}
              />
            )}
          </div>
        </Card>
        <Card>
          <CardHeader title="Precio del gramo fino" />
          <div className="px-3 pb-4">
            {quoted.length ? (
              <>
                <div className="px-2 pb-2">
                  <span className="num text-2xl font-semibold text-gold-ink">{money(a.currentMarketPrice)}</span>
                  {quoted.length > 1 && <Delta className="ml-2" now={quoted.at(-1)!.marketPrice} before={quoted[0].marketPrice} />}
                </div>
                <LineChart
                  ariaLabel="Precio del gramo fino por día"
                  data={a.daily}
                  value={(d) => d.marketPrice}
                  label={(d) => shortDate(d.day)}
                  axisFormat={compact}
                  tooltip={(d) => (
                    <div className="flex flex-col gap-1">
                      <div className="mb-0.5 font-bold text-ink">{longDate(d.day)}</div>
                      <TipRow label="Gramo fino" value={money(d.marketPrice)} swatch="var(--c-gold)" />
                    </div>
                  )}
                />
              </>
            ) : (
              <p className="px-2 pb-4 text-sm text-ink-2">
                No hay cotizaciones en el periodo. <Link to="/comprar?panel=nueva-base" className="font-semibold text-emerald-ink hover:underline">Calcular la base</Link>
              </p>
            )}
          </div>
        </Card>
      </div>

      {/* Karat mix + sellers */}
      <div className="grid grid-cols-1 gap-5 xl:grid-cols-2">
        <Card>
          <CardHeader title="Compras por ley" />
          <div className="px-5 pb-5">
            {a.karats.length ? (
              <>
                <HBars
                  data={a.karats}
                  value={(k) => k.fineGrams}
                  label={(k) => (/^\d+$/.test(k.karatCode ?? '') ? `Ley ${k.karatCode}` : k.karatCode)}
                  valueLabel={(k) => (
                    <>
                      <b className="text-gold-ink">{grams(k.fineGrams)}</b> fino · {money(k.paid)}
                    </>
                  )}
                  detail={(k) => (
                    <span className="num">
                      {count(k.lines, 'compra', 'compras')} · {money(k.paidPerNetGram)}/g neto
                      {k.marginPercent != null && (
                        <>
                          {' · margen '}
                          <b className={k.marginPercent >= 3 ? 'text-ok' : 'text-danger'}>{number(k.marginPercent)} %</b>
                        </>
                      )}
                    </span>
                  )}
                />
                {a.goldTypes.length > 1 && (
                  <div className="mt-5 flex flex-wrap gap-2 border-t border-line pt-4">
                    {a.goldTypes.map((t) => (
                      <span key={t.goldType} className="rounded-lg bg-surface-2 px-3 py-1.5 text-xs">
                        <b className="text-ink">{GOLD_TYPE_LABEL[t.goldType]}</b> <span className="num text-ink-2">{grams(t.fineGrams)} · {money(t.paid)}</span>
                      </span>
                    ))}
                  </div>
                )}
              </>
            ) : (
              <p className="text-sm text-ink-2">Sin compras en el periodo.</p>
            )}
          </div>
        </Card>

        <Card>
          <CardHeader title="Vendedores" />
          <div className="px-5 pb-5">
            <div className="grid grid-cols-3 gap-2">
              <Metric label="Total" value={c.sellers} />
              <Metric label="Nuevos" value={c.newSellers} />
              <Metric label="Recurrentes" value={c.returningSellers} tone="ok" />
            </div>
            {c.sellers > 0 && (
              <div className="mt-3">
                <div className="flex h-2.5 gap-0.5 overflow-hidden rounded-full" aria-hidden>
                  <div className="h-full rounded-l-full bg-[var(--c-primary)]" style={{ width: `${(c.returningSellers / sellersTotal) * 100}%` }} />
                  <div className="h-full rounded-r-full bg-gold" style={{ width: `${(c.newSellers / sellersTotal) * 100}%` }} />
                </div>
                <div className="mt-1.5 flex gap-4 text-xs text-ink-2">
                  <span className="flex items-center gap-1.5">
                    <span className="size-2 rounded-sm bg-[var(--c-primary)]" /> Recurrentes {number((c.returningSellers / sellersTotal) * 100, 0)} %
                  </span>
                  <span className="flex items-center gap-1.5">
                    <span className="size-2 rounded-sm bg-gold" /> Nuevos {number((c.newSellers / sellersTotal) * 100, 0)} %
                  </span>
                </div>
              </div>
            )}
            {a.topSellers.length > 0 && (
              <div className="mt-4 overflow-x-auto">
                <table className="w-full text-sm">
                  <thead>
                    <tr className="border-b border-line text-left text-xs uppercase tracking-wide text-ink-3">
                      <th className="py-2 pr-3 font-semibold">Vendedor</th>
                      <th className="py-2 pr-3 text-right font-semibold">Compras</th>
                      <th className="whitespace-nowrap py-2 pr-3 text-right font-semibold">Oro fino</th>
                      <th className="py-2 text-right font-semibold">Pagado</th>
                    </tr>
                  </thead>
                  <tbody>
                    {a.topSellers.map((s) => (
                      <tr key={s.sellerId} className="border-b border-line last:border-0">
                        <td className="py-2 pr-3">
                          <div className="flex items-center gap-2">
                            <span className="font-semibold text-ink">{s.name}</span>
                            {s.isNew && (
                              <span title="No te vendió en los 12 meses anteriores">
                                <Badge tone="gold">Nuevo</Badge>
                              </span>
                            )}
                          </div>
                          <div className="text-xs text-ink-3">Última: {dateTime(s.lastPurchaseAt)}</div>
                        </td>
                        <td className="num py-2 pr-3 text-right">{s.purchases}</td>
                        <td className="num whitespace-nowrap py-2 pr-3 text-right">{grams(s.fineGrams)}</td>
                        <td className="num whitespace-nowrap py-2 text-right font-semibold text-gold-ink">{money(s.paid)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </Card>
      </div>

      {/* When + branches */}
      <div className={cx('grid grid-cols-1 gap-5', showBranches && a.branches.length > 1 && 'xl:grid-cols-[minmax(0,1.6fr)_minmax(0,1fr)]')}>
        <Card>
          <CardHeader title="¿Cuándo llegan los vendedores?" />
          <div className="px-5 pb-5">
            {c.purchases ? (
              <Heatmap
                cells={a.hours.map((h) => ({ weekday: h.weekday, hour: h.hour, count: h.purchases }))}
                tooltip={(weekday, day, hour, count) => (
                  <div className="flex flex-col gap-1">
                    <div className="font-bold text-ink">
                      {day} · {hour}:00–{hour + 1}:00
                    </div>
                    <TipRow label="Compras" value={count} />
                    <TipRow label="Pagado" value={money(a.hours.find((h) => h.hour === hour && h.weekday === weekday)?.paid ?? 0)} />
                  </div>
                )}
              />
            ) : (
              <p className="text-sm text-ink-2">Sin compras en el periodo.</p>
            )}
          </div>
        </Card>
        {showBranches && a.branches.length > 1 && (
          <Card>
            <CardHeader title="Por sede" />
            <div className="px-5 pb-5">
              <HBars
                data={a.branches}
                value={(b) => b.paid}
                color="var(--c-primary)"
                label={(b) => (
                  <span className="flex items-center gap-1.5">
                    <IconBuildingStore size={15} className="text-ink-3" /> {b.branch}
                  </span>
                )}
                valueLabel={(b) => money(b.paid)}
                detail={(b) => (
                  <span className="num">
                    {count(b.purchases, 'compra', 'compras')} · {grams(b.fineGrams)} fino
                  </span>
                )}
              />
            </div>
          </Card>
        )}
      </div>

      {/* Crucible, vault, cash */}
      <div className="grid grid-cols-1 gap-5 lg:grid-cols-3">
        <Card>
          <CardHeader title="Fundición" action={<Link to="/fundicion" className="text-sm font-semibold text-emerald-ink hover:underline">Ver lotes</Link>} />
          <div className="px-5 pb-5">
            <div className="mb-3 flex flex-wrap gap-1.5">
              <Badge tone="emerald">
                <IconFlame size={13} /> {count(a.smelting.lots, 'lote', 'lotes')}
              </Badge>
              {a.smelting.inCrucible > 0 && <Badge>{a.smelting.inCrucible} en crisol</Badge>}
              {a.smelting.smelted > 0 && <Badge>{a.smelting.smelted} por vender</Badge>}
              {a.smelting.sold > 0 && <Badge tone="ok">{count(a.smelting.sold, 'vendido', 'vendidos')}</Badge>}
            </div>
            <div className="grid grid-cols-2 gap-2">
              <Metric label="Merma promedio" value={a.smelting.averageLossPercent == null ? '—' : `${number(a.smelting.averageLossPercent)} %`} tone={a.smelting.lossAboveTolerance ? 'danger' : undefined} />
              <Metric label="Granalla" value={grams(a.smelting.grainGrams)} />
              <Metric label="Ganancia" value={money(a.smelting.sold ? a.smelting.profit : null)} tone={a.smelting.profit >= 0 ? 'ok' : 'danger'} />
              <Metric label="Rentabilidad" value={a.smelting.profitPercent == null ? '—' : `${number(a.smelting.profitPercent)} %`} tone="gold" />
            </div>
            {a.smelting.sold > 0 && (
              <p className="mt-3 text-xs text-ink-2">
                Vendiste por <b className="num text-ink">{money(a.smelting.received)}</b> oro que costó <b className="num text-ink">{money(a.smelting.soldCost)}</b>.
              </p>
            )}
          </div>
        </Card>

        <Card>
          <CardHeader title="Bóveda" action={<Link to="/boveda" className="text-sm font-semibold text-emerald-ink hover:underline">Ver bóveda</Link>} />
          <div className="px-5 pb-5">
            <div className="mb-4 grid grid-cols-2 gap-2">
              <Metric label="Oro fino" value={grams(vaultFine)} tone="gold" />
              <Metric label="Capital quieto" value={money(vaultCost)} />
            </div>
            {(a.inProcess?.lots ?? 0) > 0 && (
              <div className="mb-4 rounded-xl bg-surface-2 px-4 py-3 text-sm">
                <div className="flex justify-between gap-3">
                  <span className="text-ink-2">
                    En fundición · {count(a.inProcess.lots, 'lote', 'lotes')} sin vender
                  </span>
                  <span className="num font-semibold">{money(a.inProcess.cost)}</span>
                </div>
                <div className="flex justify-between gap-3">
                  <span className="text-ink-2">Oro fino en esos lotes</span>
                  <span className="num font-semibold text-gold-ink">{grams(a.inProcess.fineGrams)}</span>
                </div>
                <div className="mt-2 flex justify-between gap-3 border-t border-line pt-2">
                  <span className="font-semibold">Capital parado en total</span>
                  <span className="num font-bold">{money(vaultCost + a.inProcess.cost)}</span>
                </div>
              </div>
            )}
            {vaultFine > 0 ? (
              <HBars
                data={a.vault}
                value={(v) => v.fineGrams}
                color="var(--c-gold)"
                label={(v) => (
                  <span className="flex items-center gap-1.5">
                    {v.bucket}
                    {v.bucket.startsWith('Más') && v.items > 0 && <IconLock size={14} className="text-warn" />}
                  </span>
                )}
                valueLabel={(v) => `${grams(v.fineGrams)} · ${count(v.items, 'compra', 'compras')}`}
              />
            ) : (
              <p className="text-sm text-ink-2">La bóveda está vacía.</p>
            )}
          </div>
        </Card>

        <Card>
          <CardHeader title="Caja" action={<Link to="/turno" className="text-sm font-semibold text-emerald-ink hover:underline">Ver turno</Link>} />
          <div className="px-5 pb-5">
            <div className="grid grid-cols-2 gap-2">
              <Metric label="Turnos abiertos" value={a.cash.openShifts} />
              <Metric label="Efectivo esperado" value={money(a.cash.expectedCash)} tone="gold" />
              <Metric label="Faltantes" value={money(a.cash.shortages)} tone={a.cash.shortages < 0 ? 'danger' : undefined} />
              <Metric label="Sobrantes" value={money(a.cash.surpluses)} />
            </div>
            <p className="mt-3 text-xs text-ink-2">{count(a.cash.closedShifts, 'turno cerrado', 'turnos cerrados')} en el periodo.</p>
          </div>
        </Card>
      </div>

      <p className="text-right text-xs text-ink-3">Calculado {dateTime(a.generatedAt)}</p>
    </div>
  )
}
