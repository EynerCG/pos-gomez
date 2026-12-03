// Business dashboard: what was bought and at what margin against the market, compared with the previous period;
// the daily trend, the karat mix, the sellers (new and returning), when they come, the crucible, the gold sitting in
// the vault and the cash. Alerts on top say in words what needs attention.
import { useMemo, useState, type ReactNode } from 'react'
import { Link } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import {
  IconAlertTriangle,
  IconBuildingStore,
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
import { useSettings } from '../api/queries'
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

type Alert = { tone: 'danger' | 'warn' | 'ok' | 'info'; title: string; text: ReactNode; to?: string }

function alertsOf(a: Analytics, tolerance?: number): Alert[] {
  const out: Alert[] = []
  const c = a.current
  if (c.marginPercent != null && c.purchases > 0) {
    if (c.marginPercent < 3)
      out.push({ tone: 'danger', title: 'Margen bajo frente al mercado', text: `Pagaste el oro a ${number(c.marginPercent)} % por debajo del valor de mercado. Revisa las tarifas.`, to: '/tarifas' })
    else if (a.previous.marginPercent != null && c.marginPercent < a.previous.marginPercent - 2)
      out.push({ tone: 'warn', title: 'El margen bajó', text: `Pasó de ${number(a.previous.marginPercent)} % a ${number(c.marginPercent)} % frente al periodo anterior.`, to: '/tarifas' })
  }
  if (c.marginPercent == null && c.purchases > 0)
    out.push({ tone: 'info', title: 'Sin cotización para comparar', text: 'Registra el precio de referencia del oro para calcular el margen frente al mercado.', to: '/tarifas' })
  if (a.smelting.lossAboveTolerance > 0)
    out.push({
      tone: 'danger',
      title: 'Merma por encima de la tolerancia',
      text: `${a.smelting.lossAboveTolerance} lote(s) perdieron más del ${tolerance != null ? `${number(tolerance)} %` : 'permitido'} en el crisol.`,
      to: '/fundicion',
    })
  const old = a.vault.find((v) => v.bucket.startsWith('Más'))
  if (old && old.items > 0)
    out.push({ tone: 'warn', title: 'Oro quieto en bóveda', text: `${grams(old.fineGrams)} de oro fino (${money(old.cost)}) lleva más de 30 días sin fundir.`, to: '/fundicion' })
  if (a.cash.shortages < 0)
    out.push({ tone: 'danger', title: 'Faltantes de caja', text: `Los cierres de turno suman ${money(Math.abs(a.cash.shortages))} de faltante.`, to: '/reportes' })
  if (c.expiredRatePurchases > 0)
    out.push({ tone: 'warn', title: 'Compras con tarifa vencida', text: `${c.expiredRatePurchases} compra(s) se hicieron con una tarifa más vieja de lo permitido.`, to: '/tarifas' })
  if (c.adjustedLines > 0 && (c.averageAdjustmentPercent ?? 0) >= 2)
    out.push({ tone: 'info', title: 'Precios negociados', text: `${c.adjustedLines} pieza(s) se pagaron distinto a la tarifa, en promedio ${number(c.averageAdjustmentPercent)} %.` })
  if (!out.length && c.purchases > 0) out.push({ tone: 'ok', title: 'Todo en orden', text: 'Margen, merma, bóveda y caja están dentro de lo esperado.' })
  return out
}

const ALERT_STYLE = {
  danger: { box: 'border-danger/30 bg-danger-soft', icon: <IconAlertTriangle size={18} className="text-danger" />, label: 'Atención' },
  warn: { box: 'border-warn/30 bg-warn-soft', icon: <IconAlertTriangle size={18} className="text-warn" />, label: 'Revisar' },
  ok: { box: 'border-ok/30 bg-ok-soft', icon: <IconCircleCheck size={18} className="text-ok" />, label: 'Bien' },
  info: { box: 'border-line-strong bg-surface', icon: <IconInfoCircle size={18} className="text-emerald-ink" />, label: 'Dato' },
}

// ---------- Pieces ----------

function Kpi({ label, value, hint, delta, tone, icon }: { label: string; value: ReactNode; hint?: ReactNode; delta?: ReactNode; tone?: 'gold' | 'ok' | 'danger'; icon: ReactNode }) {
  return (
    <div className="rounded-2xl border border-line bg-surface px-5 py-4">
      <div className="flex items-center justify-between gap-2">
        <span className="text-xs font-semibold uppercase tracking-wide text-ink-3">{label}</span>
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
  return <Delta now={now} before={before} goodWhenUp={goodWhenUp} />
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
    enabled: !badRange,
    placeholderData: (previous) => previous,
  })
  const settings = useSettings()
  const a = analytics.data
  const alerts = useMemo(() => (a ? alertsOf(a, settings.data?.smeltingLossTolerance) : []), [a, settings.data])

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
        <div className="ml-auto flex items-center gap-3">
          {isOwner && (
            <label className="flex items-center gap-2 text-sm text-ink-2">
              <input type="checkbox" checked={allBranches} onChange={(e) => setAllBranches(e.target.checked)} className="size-4 accent-[var(--c-primary)]" />
              Todas las sedes
            </label>
          )}
          {analytics.isFetching && a && <span className="text-xs text-ink-3">Actualizando…</span>}
        </div>
      </div>

      {badRange ? (
        <ErrorNote error="«Desde» no puede ser posterior a «Hasta»." />
      ) : analytics.isLoading ? (
        <Loading label="Calculando el tablero…" />
      ) : analytics.error ? (
        <ErrorNote error={analytics.error} />
      ) : a ? (
        <Body a={a} alerts={alerts} showBranches={allBranches} />
      ) : null}
    </div>
  )
}

function Body({ a, alerts, showBranches }: { a: Analytics; alerts: Alert[]; showBranches: boolean }) {
  const c: Kpis = a.current
  const p: Kpis = a.previous
  const single = a.daily.length === 1
  const quoted = a.daily.filter((d) => d.marketPrice != null)
  const sellersTotal = Math.max(1, c.sellers)
  const vaultFine = a.vault.reduce((s, v) => s + v.fineGrams, 0)
  const vaultCost = a.vault.reduce((s, v) => s + v.cost, 0)
  const priceGap = c.paidPerFineGram != null && a.currentMarketPrice ? ((a.currentMarketPrice - c.paidPerFineGram) / a.currentMarketPrice) * 100 : null

  return (
    <div className="flex flex-col gap-5">
      {alerts.length > 0 && (
        <section aria-label="Alertas" className="grid gap-3 md:grid-cols-2 xl:grid-cols-3">
          {alerts.map((al, i) => {
            const s = ALERT_STYLE[al.tone]
            const body = (
              <div className={cx('flex h-full items-start gap-3 rounded-2xl border px-4 py-3', s.box, al.to && 'hover:border-line-strong')}>
                <span className="mt-0.5">{s.icon}</span>
                <div className="min-w-0">
                  <div className="text-sm font-bold text-ink">
                    <span className="sr-only">{s.label}: </span>
                    {al.title}
                  </div>
                  <div className="mt-0.5 text-sm text-ink-2">{al.text}</div>
                </div>
              </div>
            )
            return al.to ? (
              <Link key={i} to={al.to} className="block">
                {body}
              </Link>
            ) : (
              <div key={i}>{body}</div>
            )
          })}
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
        <Kpi label="Oro fino comprado" icon={<IconScale size={18} />} value={grams(c.fineGrams)} delta={vsPrevious(c.fineGrams, p.fineGrams)} hint={`Neto ${grams(c.netGrams)}`} />
        <Kpi
          label="Margen frente al mercado"
          icon={<IconChartBar size={18} />}
          tone={c.margin == null ? undefined : c.margin >= 0 ? 'ok' : 'danger'}
          value={c.margin == null ? '—' : money(c.margin)}
          delta={c.marginPercent != null && <Badge tone={c.marginPercent >= 3 ? 'ok' : 'danger'}>{number(c.marginPercent)} %</Badge>}
          hint={c.marketValue != null ? `Valor de mercado ${money(c.marketValue)}` : 'Sin cotización en el periodo'}
        />
        <Kpi label="Compra promedio" icon={<IconUsers size={18} />} value={money(c.averageTicket)} delta={vsPrevious(c.averageTicket, p.averageTicket)} hint={count(c.sellers, 'vendedor', 'vendedores')} />
        <Kpi
          label="Pagado por gramo fino"
          icon={<IconScale size={18} />}
          value={money(c.paidPerFineGram)}
          delta={vsPrevious(c.paidPerFineGram, p.paidPerFineGram, false)}
          hint={a.currentMarketPrice ? `Mercado hoy ${money(a.currentMarketPrice)}${priceGap != null ? ` · ${number(priceGap, 1)} % abajo` : ''}` : undefined}
        />
      </section>
      <p className="-mt-2 text-xs text-ink-3">
        Flechas: cambio frente a {longDate(a.previousFrom)}
        {a.previousFrom !== a.previousTo && ` – ${longDate(a.previousTo)}`}. El margen valora el oro fino al precio de referencia vigente en el momento de cada compra.
      </p>

      {/* Trend + market */}
      <div className="grid grid-cols-1 gap-5 xl:grid-cols-[minmax(0,1.7fr)_minmax(0,1fr)]">
        <Card>
          <CardHeader title="Compras por día" hint={single ? 'Elige un periodo más largo para ver la tendencia.' : 'Pesos pagados cada día. Pasa el cursor para ver el detalle.'} />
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
          <CardHeader title="Precio del gramo fino" hint="Referencia del mercado al cierre de cada día." />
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
                No hay cotizaciones en el periodo. <Link to="/tarifas" className="font-semibold text-emerald-ink hover:underline">Ir a Tarifas</Link>
              </p>
            )}
          </div>
        </Card>
      </div>

      {/* Karat mix + sellers */}
      <div className="grid grid-cols-1 gap-5 xl:grid-cols-2">
        <Card>
          <CardHeader title="Compras por ley" hint="Oro fino comprado, precio promedio por gramo neto y margen frente al mercado." />
          <div className="px-5 pb-5">
            {a.karats.length ? (
              <>
                <HBars
                  data={a.karats}
                  value={(k) => k.fineGrams}
                  label={(k) => k.karatCode}
                  valueLabel={(k) => (
                    <>
                      <b className="text-gold-ink">{grams(k.fineGrams)}</b> fino · {money(k.paid)}
                    </>
                  )}
                  detail={(k) => (
                    <span className="num">
                      {count(k.lines, 'pieza', 'piezas')} · {money(k.paidPerNetGram)}/g neto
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
          <CardHeader title="Vendedores" hint="Quién te vende más. «Nuevo» = no te vendió en los 12 meses anteriores." />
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
                            {s.isNew && <Badge tone="gold">Nuevo</Badge>}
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
          <CardHeader title="¿Cuándo llegan los vendedores?" hint="Compras por día de la semana y hora. Úsalo para planear el personal y la caja." />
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
            <CardHeader title="Por sede" hint="Pesos pagados y oro fino por sede." />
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
          <CardHeader title="Fundición" hint="Lotes creados en el periodo." action={<Link to="/fundicion" className="text-sm font-semibold text-emerald-ink hover:underline">Ver lotes</Link>} />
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
          <CardHeader title="Bóveda" hint="Oro que aún no se ha fundido, por antigüedad." action={<Link to="/boveda" className="text-sm font-semibold text-emerald-ink hover:underline">Ver bóveda</Link>} />
          <div className="px-5 pb-5">
            <div className="mb-4 grid grid-cols-2 gap-2">
              <Metric label="Oro fino" value={grams(vaultFine)} tone="gold" />
              <Metric label="Capital quieto" value={money(vaultCost)} />
            </div>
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
                valueLabel={(v) => `${grams(v.fineGrams)} · ${v.items} pzs`}
              />
            ) : (
              <p className="text-sm text-ink-2">La bóveda está vacía.</p>
            )}
          </div>
        </Card>

        <Card>
          <CardHeader title="Caja" hint="Turnos abiertos ahora y cierres del periodo." action={<Link to="/turno" className="text-sm font-semibold text-emerald-ink hover:underline">Ver turno</Link>} />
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
