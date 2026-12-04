// The purchase base inside "Comprar oro": a compact card with the base in force, the price table in a side panel,
// and, for the owner, calculating and applying a new base. The base never changes on its own: the owner applies it,
// and a purchase already open keeps its prices until the cashier decides.
import { useEffect, useMemo, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { IconAlertTriangle, IconArrowDownRight, IconArrowUpRight, IconCalculator, IconCheck, IconEqual, IconHistory, IconList, IconRefresh, IconSearch } from '@tabler/icons-react'
import { api } from '../../api/client'
import { useLatestQuote, useMarket, useRates, useSettings } from '../../api/queries'
import type { Rate, ReferenceQuote } from '../../api/types'
import { useRefreshMarket } from '../../app/market'
import { useToast } from '../../app/toast'
import { dateTime, money, number, parseDecimal } from '../../lib/format'
import { priceFor, purityOf } from '../../lib/purity'
import { ConfirmDialog, Drawer, Skeleton } from '../../ui/Drawer'
import { Badge, Button, cx, ErrorNote, Input, Segmented, Select } from '../../ui/kit'
import { activeBase, changeSummary, compareBases, priceOf, priceRows, PRICE_FILTERS, quoteIsNewer, sourceLabel, type BaseChange, type PriceFilter } from './base'

/** "Hoy, 10:42", "ayer, 16:05" or the date. */
function when(iso: string | undefined) {
  if (!iso) return '—'
  const at = new Date(iso)
  const day = (d: Date) => d.toLocaleDateString('es-CO')
  const time = at.toLocaleTimeString('es-CO', { hour: '2-digit', minute: '2-digit' })
  const now = new Date()
  if (day(at) === day(now)) return `Hoy, ${time}`
  if (day(at) === day(new Date(now.getTime() - 86_400_000))) return `Ayer, ${time}`
  return dateTime(iso)
}

function Change({ diff }: { diff: number | null }) {
  // Neutral color: the direction is told by the word and the icon, never by red or green.
  if (diff == null) return <span className="text-ink-3">—</span>
  if (diff === 0)
    return (
      <span className="inline-flex items-center gap-1 text-ink-3">
        <IconEqual size={14} aria-hidden /> Igual
      </span>
    )
  const up = diff > 0
  return (
    <span className="inline-flex items-center gap-1 whitespace-nowrap text-ink">
      {up ? <IconArrowUpRight size={15} aria-hidden /> : <IconArrowDownRight size={15} aria-hidden />}
      <span className="sr-only">{up ? 'Sube' : 'Baja'}</span>
      {up ? '+' : '−'} {money(Math.abs(diff))}
    </span>
  )
}

// ---------- Active base card ----------

export function ActiveBaseCard({ canSetBase, onPrices, onNewBase }: { canSetBase: boolean; onPrices: () => void; onNewBase: () => void }) {
  const rates = useRates()
  const quote = useLatestQuote()
  const base = activeBase(rates.data)
  const newer = quoteIsNewer(base, quote.data)

  if (rates.isLoading)
    return (
      <section aria-label="Base de compra activa" aria-busy="true" className="flex flex-wrap items-center gap-4 rounded-2xl border border-line bg-surface px-4 py-3">
        <Skeleton className="h-10 w-44" />
        <Skeleton className="h-10 w-60" />
        <Skeleton className="ml-auto h-10 w-32" />
      </section>
    )
  if (rates.error)
    return (
      <section aria-label="Base de compra activa" className="flex flex-wrap items-center gap-3 rounded-2xl border border-danger/30 bg-danger-soft px-4 py-3 text-sm text-danger" role="alert">
        <IconAlertTriangle size={18} /> No se pudo cargar la base de compra.
        <Button className="h-11" onClick={() => rates.refetch()} icon={<IconRefresh size={16} />}>
          Reintentar
        </Button>
      </section>
    )

  const status = !base ? 'Sin base' : base.missing ? 'Falta precio en alguna ley' : base.expired ? 'Vencida' : 'Vigente'
  return (
    <section aria-label="Base de compra activa" className="rounded-2xl border border-line bg-surface">
      <div className="flex flex-wrap items-center gap-x-5 gap-y-3 px-4 py-3">
        <div className="min-w-0">
          <div className="flex items-center gap-2 text-sm font-bold text-ink">
            <span aria-hidden className={cx('size-2.5 rounded-full', status === 'Vigente' ? 'bg-ok' : 'bg-warn')} />
            Base de compra activa
            <span className="sr-only">: {status}</span>
            {status !== 'Vigente' && <Badge tone="warn">{status}</Badge>}
          </div>
          {base && (
            <div className="mt-0.5 text-xs text-ink-2">
              {base.source}
              {base.margin != null && <> · Margen {number(base.margin, 1)} %</>} · {when(base.stamp)}
            </div>
          )}
        </div>
        {base && (
          <dl className="flex gap-5">
            {['18K', '22K', '24K'].map((code) => (
              <div key={code}>
                <dt className="text-[11px] font-semibold uppercase tracking-wide text-ink-3">{code}</dt>
                <dd className="num font-semibold text-gold-ink">{money(priceOf(rates.data, code))}</dd>
              </div>
            ))}
          </dl>
        )}
        <div className={cx('grid w-full gap-2 sm:ml-auto sm:flex sm:w-auto', canSetBase && 'grid-cols-2')}>
          <Button className="h-11" icon={<IconList size={17} />} onClick={onPrices} disabled={!base}>
            Ver precios
          </Button>
          {canSetBase && (
            <Button className="h-11 px-3" variant="primary" icon={<IconCalculator size={17} />} onClick={onNewBase}>
              <span className="sm:hidden">Nueva base</span>
              <span className="max-sm:hidden">Calcular nueva base</span>
            </Button>
          )}
        </div>
      </div>
      {newer && quote.data && (
        <div className="flex flex-wrap items-start gap-x-3 gap-y-1 border-t border-line bg-warn-soft px-4 py-2 text-sm text-warn sm:items-center" role="status">
          <IconAlertTriangle size={17} className="mt-0.5 shrink-0 sm:mt-0" />
          <span className="min-w-0 flex-1">
            <b>Hay una cotización más reciente</b> ({when(quote.data.quotedAt)}).{' '}
            {canSetBase ? 'La base no cambia hasta que la apliques.' : 'La base no cambia hasta que el dueño la aplique.'}
          </span>
          {canSetBase && (
            <button type="button" onClick={onNewBase} className="ml-auto min-h-11 font-semibold underline underline-offset-2">
              Revisar base
            </button>
          )}
        </div>
      )}
    </section>
  )
}

// ---------- "Ver precios" ----------

function roundRate(v: number, rounding: { mode?: string; multiple?: number } | undefined) {
  const multiple = rounding?.multiple ?? 0
  if (!rounding || rounding.mode === 'NONE' || multiple <= 0) return Math.round(v * 100) / 100
  const steps = v / multiple
  return (rounding.mode === 'UP' ? Math.ceil(steps - 1e-9) : Math.floor(steps + 1e-9)) * multiple
}


export function PricesDrawer({ open, onClose, inUse }: { open: boolean; onClose: () => void; inUse: number | null }) {
  const rates = useRates()
  const settings = useSettings()
  const base = activeBase(rates.data)
  const [query, setQuery] = useState('')
  const [filter, setFilter] = useState<PriceFilter>('ALL')
  const [other, setOther] = useState('')
  const [history, setHistory] = useState(false)
  const rows = priceRows(rates.data, query, filter)
  const otherPurity = other.trim() ? purityOf(other) : null
  const otherInvalid = other.trim() !== '' && (otherPurity == null || otherPurity <= 0 || otherPurity > 1000)
  const between = otherPurity != null && !otherInvalid ? priceFor(otherPurity, rates.data ?? []) : null
  // Rounded like the base and the purchase, so it is the price the cashier would see.
  const otherPrice = between && { ...between, price: roundRate(between.price, settings.data?.rateRounding) }

  return (
    <Drawer
      open={open}
      onClose={onClose}
      title={history ? 'Historial de bases' : 'Precios de la base'}
      subtitle={base ? `${base.source}${base.margin != null ? ` · margen ${number(base.margin, 1)} %` : ''} · ${when(base.stamp)}` : undefined}
      footer={
        <div className="flex flex-wrap justify-between gap-2">
          <Button className="h-11" variant="ghost" icon={<IconHistory size={17} />} onClick={() => setHistory((h) => !h)}>
            {history ? 'Ver precios' : 'Ver historial de bases'}
          </Button>
          <Button className="h-11" onClick={onClose}>
            Cerrar
          </Button>
        </div>
      }
    >
      {history ? (
        <BaseHistory />
      ) : (
        <div className="flex flex-col gap-4 px-5 py-4">
          <div className="flex flex-col gap-3">
            <label className="relative">
              <span className="sr-only">Buscar por ley o kilataje</span>
              <IconSearch size={17} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-ink-3" />
              <Input data-autofocus value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Buscar por ley o kilataje" className="h-11 w-full pl-9" />
            </label>
            <Segmented label="Mostrar" value={filter} onChange={setFilter} options={PRICE_FILTERS} />
          </div>
          <ErrorNote error={rates.error} />
          {rates.isLoading ? (
            <div className="flex flex-col gap-2" aria-busy="true">
              {[0, 1, 2, 3].map((i) => (
                <Skeleton key={i} className="h-9 w-full" />
              ))}
            </div>
          ) : !rows.length ? (
            <p className="text-sm text-ink-2">No hay una ley que coincida.</p>
          ) : (
            <table className="w-full text-sm">
              <caption className="sr-only">Precio por gramo de cada ley con la base activa</caption>
              <thead className="text-left text-xs uppercase tracking-wide text-ink-3">
                <tr>
                  <th scope="col" className="py-2 font-semibold">
                    Ley
                  </th>
                  <th scope="col" className="py-2 font-semibold">
                    Pureza
                  </th>
                  <th scope="col" className="py-2 text-right font-semibold">
                    Precio
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-line">
                {rows.map((r) => (
                  <tr key={r.karatId}>
                    <th scope="row" className="py-2.5 text-left font-bold">
                      <span className="flex flex-wrap items-center gap-2">
                        {r.code}
                        {inUse != null && r.purityThousandths === inUse && <Badge tone="gold">En uso</Badge>}
                        {!r.rate ? <Badge>Sin base</Badge> : r.expired ? <Badge tone="warn">Vencida</Badge> : null}
                      </span>
                    </th>
                    <td className="num py-2.5 text-ink-2">{r.purityThousandths}</td>
                    <td className="num py-2.5 text-right font-semibold text-gold-ink">{r.rate?.pricePerGram?.rounded != null ? `${money(r.rate.pricePerGram.rounded)} / g` : '—'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
          <div className="rounded-xl border border-line bg-surface-2 px-4 py-3">
            <label className="flex flex-wrap items-center justify-between gap-3">
              <span className="text-sm font-semibold text-ink">Calcular otra ley</span>
              <Input
                inputMode="decimal"
                value={other}
                onChange={(e) => setOther(e.target.value)}
                placeholder="970"
                aria-invalid={otherInvalid || undefined}
                aria-describedby="otra-ley-ayuda"
                className="num h-11 w-28 text-right"
              />
            </label>
            <div id="otra-ley-ayuda" aria-live="polite" className="mt-2 text-sm">
              {otherInvalid ? (
                <span className="font-semibold text-danger">La ley debe ser mayor que 0 y máximo 1000.</span>
              ) : otherPrice && otherPurity != null ? (
                <>
                  <span className="num text-lg font-bold text-gold-ink">{money(otherPrice.price)} / g</span>
                  <span className="block text-xs text-ink-3">
                    Ley {number(otherPurity, Number.isInteger(otherPurity) ? 0 : 1)} · Precio calculado con la base activa ({otherPrice.from}). Solo informativo.
                  </span>
                </>
              ) : (
                <span className="text-xs text-ink-3">Escribe una ley para ver su precio por gramo.</span>
              )}
            </div>
          </div>
        </div>
      )}
    </Drawer>
  )
}

function BaseHistory() {
  const rates = useRates()
  const rows = rates.data ?? []
  const [karatId, setKaratId] = useState('')
  const id = karatId || rows.find((r) => r.code === '18K')?.karatId || rows[0]?.karatId || ''
  const history = useQuery({
    queryKey: ['rate-history', id],
    queryFn: () => api<Rate[]>('GET', `/api/gold/rates/${id}/history?limit=30`),
    enabled: !!id,
  })
  const list = history.data ?? []
  return (
    <div className="flex flex-col gap-3 px-5 py-4">
      <label className="flex items-center justify-between gap-3 text-sm font-semibold text-ink-2">
        Ley
        <Select data-autofocus value={id} onChange={(e) => setKaratId(e.target.value)} className="h-11 w-32">
          {rows.map((r) => (
            <option key={r.karatId} value={r.karatId}>
              {r.code}
            </option>
          ))}
        </Select>
      </label>
      {history.error ? (
        <div className="flex flex-wrap items-center gap-2">
          <ErrorNote error={history.error} />
          <Button className="h-11" onClick={() => history.refetch()} icon={<IconRefresh size={16} />}>
            Reintentar
          </Button>
        </div>
      ) : history.isLoading ? (
        [0, 1, 2].map((i) => <Skeleton key={i} className="h-9 w-full" />)
      ) : !list.length ? (
        <p className="text-sm text-ink-2">Esta ley aún no tiene base.</p>
      ) : (
        <table className="w-full text-sm">
          <caption className="sr-only">Bases anteriores de la ley, de la más reciente a la más antigua</caption>
          <tbody className="divide-y divide-line">
            {list.map((r, i) => (
              <tr key={r.id}>
                <td className="py-2.5 pr-2 text-ink-2">
                  {when(r.effectiveFrom)}
                  <span className="block text-xs text-ink-3">
                    {sourceLabel(r.source)}
                    {r.margin != null && ` · margen ${number(r.margin, 1)} %`}
                  </span>
                </td>
                <td className="num py-2.5 text-right font-semibold text-gold-ink">{money(r.pricePerGram?.rounded)}</td>
                <td className="num py-2.5 pl-3 text-right">
                  <Change diff={list[i + 1]?.pricePerGram?.rounded != null && r.pricePerGram?.rounded != null ? r.pricePerGram.rounded - list[i + 1].pricePerGram!.rounded! : null} />
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  )
}

// ---------- "Calcular nueva base" (owner) ----------

export function NewBaseDrawer({ open, onClose }: { open: boolean; onClose: () => void }) {
  const settings = useSettings()
  const rates = useRates()
  const latest = useLatestQuote()
  const market = useMarket(open)
  const refresh = useRefreshMarket()
  const queries = useQueryClient()
  const notify = useToast()
  const [margin, setMargin] = useState('')
  const [source, setSource] = useState<'AUTO' | 'MANUAL'>('AUTO')
  const [price, setPrice] = useState('')
  const [full, setFull] = useState(false)
  const [confirming, setConfirming] = useState(false)
  useEffect(() => {
    if (!open) {
      setConfirming(false)
      setFull(false)
    }
  }, [open])

  const base = activeBase(rates.data)
  // "Automática" uses the last automatic quote, not a manual one registered after it.
  const quote: ReferenceQuote | null = latest.data && latest.data.source !== 'Manual' ? latest.data : (market.data?.quote ?? null)
  const marginValue = margin.trim() ? parseDecimal(margin) : (base?.margin ?? settings.data?.buyMargin ?? null)
  const marginProblem = margin.trim() && (marginValue == null || marginValue < 0 || marginValue >= 100) ? 'Escribe un porcentaje entre 0 y menos de 100, por ejemplo 9,5.' : null
  const manual = source === 'MANUAL'
  const fine = manual ? parseDecimal(price) : null
  const priceProblem = manual && price.trim() && (fine == null || fine <= 0) ? 'Escribe el precio del gramo de oro fino en pesos, por ejemplo 425.000.' : null
  const reference = latest.data?.fineGramPrice?.amount
  const farFromQuote = fine != null && fine > 0 && reference ? Math.abs(fine - reference) / reference > 0.3 : false

  const preview = useQuery({
    queryKey: ['rates-preview', quote?.id, marginValue ?? null],
    queryFn: () => api<Rate[]>('POST', '/api/gold/rates/preview', { body: { quoteId: quote?.id, margin: marginValue ?? undefined } }),
    enabled: open && !manual && !!quote?.id && !marginProblem,
  })
  // With a typed price the base is calculated here, like the server does, so it shows before registering anything.
  const manualPreview = useMemo(() => {
    if (fine == null || fine <= 0 || marginProblem || marginValue == null) return []
    return (rates.data ?? [])
      .filter((r) => r.purityThousandths)
      .map((r) => ({ karatId: r.karatId, pricePerGram: { rounded: roundRate((fine * r.purityThousandths! * (1 - marginValue / 100)) / 1000, settings.data?.rateRounding) } }) as Rate)
  }, [fine, marginValue, marginProblem, settings.data, rates.data])
  const changes: BaseChange[] = compareBases(rates.data, manual ? manualPreview : (preview.data ?? []))
  const summary = changeSummary(changes)
  const fineUsed = manual ? fine : quote?.fineGramPrice?.amount
  const ready = changes.length > 0 && !marginProblem && !priceProblem

  const apply = useMutation({
    mutationFn: async () => {
      let quoteId = quote?.id
      if (manual) quoteId = (await api<ReferenceQuote>('POST', '/api/gold/quotes', { body: { fineGramPrice: fine, source: 'Manual' } })).id
      return api<Rate[]>('POST', '/api/gold/rates/auto-calculate', { body: { quoteId, margin: marginValue ?? undefined } })
    },
    onSuccess: () => {
      notify('Base aplicada. Las compras nuevas usan estos precios.')
      setPrice('')
      setMargin('')
      setConfirming(false)
      queries.invalidateQueries({ queryKey: ['rates'] })
      queries.invalidateQueries({ queryKey: ['quote-latest'] })
      queries.invalidateQueries({ queryKey: ['analytics'] })
      onClose()
    },
  })

  return (
    <>
      <Drawer
        open={open}
        onClose={onClose}
        title="Calcular nueva base"
        subtitle="Revisa los precios antes de aplicarla. La base vigente no cambia hasta que confirmes."
        footer={
          <div className="flex flex-wrap justify-end gap-2">
            <Button className="h-11" disabled={!changes.length} onClick={() => setFull((f) => !f)} aria-expanded={full}>
              {full ? 'Ocultar cálculo' : 'Ver cálculo completo'}
            </Button>
            <Button className="h-11" variant="ghost" onClick={onClose}>
              Cancelar
            </Button>
            <Button className="h-11" variant="primary" icon={<IconCheck size={17} />} disabled={!ready} onClick={() => setConfirming(true)}>
              Aplicar nueva base
            </Button>
          </div>
        }
      >
        <div className="flex flex-col gap-4 px-5 py-4">
          <section aria-labelledby="ref-titulo" className="rounded-xl border border-line bg-surface-2 px-4 py-3">
            <div className="flex flex-wrap items-start justify-between gap-2">
              <div>
                <h3 id="ref-titulo" className="text-xs font-semibold uppercase tracking-wide text-ink-3">
                  Cotización de referencia
                </h3>
                {latest.isLoading ? (
                  <Skeleton className="mt-1 h-6 w-40" />
                ) : quote ? (
                  <>
                    <div className="num text-lg font-bold text-gold-ink">{money(quote.fineGramPrice?.amount)} / g fino</div>
                    <div className="text-xs text-ink-2">
                      {quote.usdPerOunce != null && <>USD {number(quote.usdPerOunce, 2)}/oz · </>}
                      {quote.trm != null && <>TRM ${number(quote.trm, 2)} · </>}
                      {when(quote.quotedAt)}
                    </div>
                  </>
                ) : (
                  <div className="text-sm text-ink-2">No hay cotización automática.</div>
                )}
              </div>
              <Button className="h-11" icon={<IconRefresh size={16} className={refresh.isPending ? 'animate-spin' : undefined} />} busy={refresh.isPending} onClick={() => refresh.mutate()}>
                Actualizar referencia
              </Button>
            </div>
          </section>

          <div className="flex flex-wrap items-center justify-between gap-3">
            <span className="text-sm font-semibold text-ink">Fuente</span>
            <Segmented label="Fuente de la cotización" value={source} onChange={setSource} options={[{ value: 'AUTO', label: 'Automática' }, { value: 'MANUAL', label: 'Manual' }]} />
          </div>
          {manual && (
            <label className="flex flex-col gap-1.5 text-sm">
              <span className="font-semibold text-ink">Gramo de oro fino (pesos)</span>
              <Input
                data-autofocus
                inputMode="decimal"
                value={price}
                onChange={(e) => setPrice(e.target.value)}
                placeholder={reference ? number(reference, 0) : '425.000'}
                aria-invalid={!!priceProblem || undefined}
                aria-describedby="fino-ayuda"
                className="num h-11 text-right"
              />
              <span id="fino-ayuda" className={priceProblem ? 'text-xs font-semibold text-danger' : 'text-xs text-ink-3'}>
                {priceProblem ?? (farFromQuote ? `Revisa el valor: la última cotización fue ${money(reference)} por gramo fino.` : 'Precio de un gramo de oro de 24K puro.')}
              </span>
            </label>
          )}
          <label className="flex flex-col gap-1.5 text-sm">
            <span className="font-semibold text-ink">Margen</span>
            <span className="relative block">
              <Input
                inputMode="decimal"
                value={margin}
                onChange={(e) => setMargin(e.target.value)}
                placeholder={marginValue != null ? number(marginValue, 1) : ''}
                aria-invalid={!!marginProblem || undefined}
                aria-describedby="margen-ayuda"
                className="num h-11 w-full pr-9 text-right"
              />
              <span className="pointer-events-none absolute right-3 top-1/2 -translate-y-1/2 text-ink-2">%</span>
            </span>
            <span id="margen-ayuda" className={marginProblem ? 'text-xs font-semibold text-danger' : 'text-xs text-ink-3'}>
              {marginProblem ?? `Porcentaje descontado del valor de mercado.${base?.margin != null ? ` Vigente: ${number(base.margin, 1)} %.` : ''}`}
            </span>
          </label>

          <ErrorNote error={preview.error ?? apply.error} />
          {preview.isFetching && !changes.length ? (
            <div className="flex flex-col gap-2" aria-busy="true">
              {[0, 1, 2, 3].map((i) => (
                <Skeleton key={i} className="h-9 w-full" />
              ))}
            </div>
          ) : changes.length > 0 ? (
            <table className="w-full text-sm">
              <caption className="sr-only">Precio por gramo actual y con la nueva base</caption>
              <thead className="text-left text-xs uppercase tracking-wide text-ink-3">
                <tr>
                  <th scope="col" className="py-2 font-semibold">
                    Ley
                  </th>
                  <th scope="col" className="py-2 text-right font-semibold">
                    Base actual
                  </th>
                  <th scope="col" className="py-2 text-right font-semibold">
                    Nueva base
                  </th>
                  <th scope="col" className="py-2 text-right font-semibold">
                    Cambio
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-line">
                {changes.map((c) => (
                  <tr key={c.karatId}>
                    <th scope="row" className="py-2 text-left font-bold">
                      {c.code}
                    </th>
                    <td className="num py-2 text-right text-ink-2">{money(c.now)}</td>
                    <td className="num py-2 text-right font-semibold text-gold-ink">{money(c.next)}</td>
                    <td className="num py-2 text-right">
                      <Change diff={c.diff} />
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          ) : (
            <p className="text-sm text-ink-2">{manual ? 'Escribe el precio del gramo fino para ver la nueva base.' : 'Actualiza la referencia o usa una cotización manual.'}</p>
          )}
          {full && fineUsed != null && marginValue != null && (
            <div className="rounded-xl bg-surface-2 px-4 py-3 text-sm text-ink-2">
              <p className="font-semibold text-ink">Cómo se calcula</p>
              <p className="mt-1">
                {!manual && quote?.usdPerOunce != null && quote.trm != null && (
                  <>
                    Gramo fino = USD {number(quote.usdPerOunce, 2)} × TRM ${number(quote.trm, 2)} ÷ 31,1035 = <b className="num text-ink">{money(fineUsed)}</b>.{' '}
                  </>
                )}
                Precio de cada ley = gramo fino × ley ÷ 1000 × (1 − {number(marginValue, 2)} %), redondeado
                {settings.data?.rateRounding?.mode === 'UP' ? ' hacia arriba' : ' hacia abajo'}
                {settings.data?.rateRounding?.multiple ? ` a múltiplos de ${money(settings.data.rateRounding.multiple)}` : ''}.
              </p>
              {changes[0] && (
                <p className="num mt-1">
                  {changes[0].code}: {money(fineUsed)} × {changes[0].purity} ÷ 1000 × {number(1 - marginValue / 100, 4)} = {money((fineUsed * changes[0].purity * (1 - marginValue / 100)) / 1000)} →{' '}
                  <b className="text-ink">{money(changes[0].next)}</b>
                </p>
              )}
            </div>
          )}
        </div>
      </Drawer>

      <ConfirmDialog
        open={confirming}
        onClose={() => setConfirming(false)}
        title="¿Aplicar la nueva base?"
        actions={
          <>
            <Button className="h-11" onClick={() => setConfirming(false)} data-autofocus>
              Volver
            </Button>
            <Button className="h-11" variant="primary" icon={<IconCheck size={17} />} busy={apply.isPending} onClick={() => apply.mutate()}>
              Sí, aplicar
            </Button>
          </>
        }
      >
        <dl className="grid grid-cols-[auto_minmax(0,1fr)] gap-x-4 gap-y-1.5">
          <dt>Cotización</dt>
          <dd className="num text-right font-semibold text-ink">
            {money(fineUsed)} / g fino · {manual ? 'Manual' : 'Automática'}
          </dd>
          <dt>Margen</dt>
          <dd className="num text-right font-semibold text-ink">{marginValue != null ? `${number(marginValue, 2)} %` : '—'}</dd>
          <dt>Precios que cambian</dt>
          <dd className="num text-right font-semibold text-ink">
            {summary.changed} de {changes.length}
          </dd>
          <dt>Mayor diferencia</dt>
          <dd className="text-right font-semibold text-ink">{summary.largest ? <>{summary.largest.code} <Change diff={summary.largest.diff} /></> : 'Ninguna'}</dd>
          <dt>Rige desde</dt>
          <dd className="text-right font-semibold text-ink">Ahora, al confirmar</dd>
        </dl>
        <p className="mt-3 rounded-lg bg-surface-2 px-3 py-2">La compra actual conservará sus precios. Esta base se aplicará a compras nuevas.</p>
        <ErrorNote error={apply.error} />
      </ConfirmDialog>
    </>
  )
}
