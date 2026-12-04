// Base: today's buy price per karat and unit, a calculator for any ley, the market reference and, for the owner,
// calculating and applying a new base. The base never changes on its own: the owner applies it.
import { useEffect, useMemo, useRef, useState } from 'react'
import { useLocation } from 'react-router-dom'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { IconCalculator, IconCheck, IconHistory, IconRefresh, IconSearch, IconX } from '@tabler/icons-react'
import { api } from '../api/client'
import { gramsInPriceUnit, useLatestQuote, useMarket, useRates, useSettings } from '../api/queries'
import type { MarketCheck, Rate, ReferenceQuote } from '../api/types'
import { useSession } from '../app/session'
import { useToast } from '../app/toast'
import { amountError, dateTime, money, number, parseDecimal } from '../lib/format'
import { Badge, Button, Card, CardHeader, cx, ErrorNote, Input, Loading, PageHeader, Segmented, Select } from '../ui/kit'

import { priceFor, purityOf } from '../lib/purity'

type RateRow = NonNullable<ReturnType<typeof useRates>['data']>[number]

/**
 * Reads what the owner typed: a code ("18K"), karats ("20" or "20K"), thousandths ("875") or a fraction ("0,875").
 * Returns the purity in thousandths, or null when it is not a number.
 */
type Filter = 'ALL' | 'CURRENT' | 'EXPIRED' | 'MISSING'
const FILTERS: Record<Filter, string> = { ALL: 'Todas las leyes', CURRENT: 'Vigentes', EXPIRED: 'Vencidas', MISSING: 'Sin base' }

function state(r: RateRow): Filter {
  return !r.rate ? 'MISSING' : r.expired ? 'EXPIRED' : 'CURRENT'
}

function useUnits() {
  const settings = useSettings()
  return [
    ['Gramo', 1],
    ['Castellano', gramsInPriceUnit('CASTELLANO', settings.data)],
    ['Tomín', gramsInPriceUnit('TOMIN', settings.data)],
    ['Real', gramsInPriceUnit('REAL', settings.data)],
    ['Grano', gramsInPriceUnit('GRAIN', settings.data)],
  ] as const
}

function CurrentPrices({ onHistory }: { onHistory: () => void }) {
  const rates = useRates()
  const units = useUnits()
  const [query, setQuery] = useState('')
  const [filter, setFilter] = useState<Filter>('ALL')
  const [weight, setWeight] = useState('')
  const rows = rates.data ?? []
  const q = query.trim().toUpperCase()
  const purity = purityOf(query)
  const result = purity != null ? priceFor(purity, rows) : null
  const byState = rows.filter((r) => filter === 'ALL' || state(r) === filter)
  const matches = q
    ? byState.filter((r) => r.code?.toUpperCase().includes(q) || String(r.purityThousandths).includes(q) || (purity != null && Math.abs((r.purityThousandths ?? 0) - purity) < 0.5))
    : byState
  // A ley that is not in the table still shows the whole base next to its calculation.
  const shown = matches.length || !result ? matches : byState
  const updated = rows.reduce<string | undefined>((last, r) => (r.rate?.effectiveFrom && (!last || r.rate.effectiveFrom > last) ? r.rate.effectiveFrom : last), undefined)
  const grams = parseDecimal(weight)
  return (
    <Card>
      <CardHeader title="Precios vigentes" />
      <ErrorNote error={rates.error} />
      <div className="flex flex-wrap items-center gap-3 px-5 pb-4">
        <label className="relative min-w-52 flex-1">
          <span className="sr-only">Buscar o calcular una ley</span>
          <IconSearch size={17} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-ink-3" />
          <Input value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Buscar por ley o kilataje" className="w-full pl-9" />
        </label>
        <Select aria-label="Mostrar" value={filter} onChange={(e) => setFilter(e.target.value as Filter)} className="w-auto shrink-0">
          {(Object.keys(FILTERS) as Filter[]).map((f) => (
            <option key={f} value={f}>
              {FILTERS[f]}
            </option>
          ))}
        </Select>
        {updated && <span className="text-xs text-ink-3">Actualizada {dateTime(updated)}</span>}
      </div>
      {result && purity != null && (
        <div className="mx-5 mb-4 rounded-xl border border-gold/50 bg-surface-2 px-4 py-3">
          <div className="flex flex-wrap items-center justify-between gap-x-4 gap-y-2">
            <div className="num font-bold">
              Ley {number(purity, Number.isInteger(purity) ? 0 : 1)} · {number((purity * 24) / 1000, 1)}K
              <span className="ml-2 font-sans text-xs font-normal text-ink-3">{result.from}</span>
            </div>
            <div className="flex items-center gap-2 text-sm">
              <Input inputMode="decimal" value={weight} onChange={(e) => setWeight(e.target.value)} placeholder="Peso (g)" aria-label="Peso en gramos" className="num w-28" />
              {grams != null && grams > 0 && <span className="num text-lg font-semibold">{money(Math.round(result.price * grams))}</span>}
            </div>
          </div>
          <div className="mt-3 grid grid-cols-[repeat(auto-fit,minmax(6.5rem,1fr))] gap-3">
            {units.map(([label, size], i) => (
              <div key={label}>
                <div className="text-xs text-ink-3">{label}</div>
                <div className={i === 0 ? 'num text-lg font-semibold text-gold-ink' : 'num font-semibold'}>{money(Math.round(result.price * size))}</div>
              </div>
            ))}
          </div>
        </div>
      )}
      {q && !result && !matches.length && <p className="px-5 pb-4 text-sm text-ink-2">No hay una ley que coincida.</p>}
      <div className="overflow-x-auto border-t border-line">
        <table className="w-full text-sm">
          <thead className="text-left text-xs uppercase tracking-wide text-ink-3">
            <tr>
              <th className="px-5 py-2.5 font-semibold">Ley</th>
              <th className="px-3 py-2.5 font-semibold">Pureza</th>
              {units.map(([label]) => (
                <th key={label} className="px-3 py-2.5 text-right font-semibold last:pr-5">
                  {label}
                </th>
              ))}
            </tr>
          </thead>
          <tbody className="divide-y divide-line">
            {shown.map((r) => {
              const gram = r.rate?.pricePerGram?.rounded
              return (
                <tr key={r.karatId}>
                  <td className="px-5 py-3">
                    <div className="flex items-center gap-2 font-bold whitespace-nowrap">
                      {r.code}
                      {state(r) === 'MISSING' ? <Badge>Sin base</Badge> : state(r) === 'EXPIRED' ? <Badge tone="warn">Vencida</Badge> : null}
                    </div>
                  </td>
                  <td className="num px-3 py-3 text-ink-2">{r.purityThousandths}</td>
                  {units.map(([label, size], i) => (
                    <td key={label} className={i === 0 ? 'num px-3 py-3 text-right font-semibold text-gold-ink last:pr-5' : 'num px-3 py-3 text-right last:pr-5'}>
                      {gram != null ? money(Math.round(gram * size)) : '—'}
                    </td>
                  ))}
                </tr>
              )
            })}
          </tbody>
        </table>
      </div>
      <div className="flex justify-end border-t border-line px-5 py-3 text-sm">
        <button type="button" onClick={onHistory} className="inline-flex items-center gap-1.5 font-semibold text-emerald-ink hover:underline">
          <IconHistory size={17} /> Ver historial de bases
        </button>
      </div>
    </Card>
  )
}

function History({ onClose }: { onClose: () => void }) {
  const rates = useRates()
  const rows = rates.data ?? []
  const [karatId, setKaratId] = useState(rows[0]?.karatId ?? '')
  const history = useQuery({
    queryKey: ['rate-history', karatId],
    queryFn: () => api<Rate[]>('GET', `/api/gold/rates/${karatId}/history?limit=30`),
    enabled: !!karatId,
  })
  useEffect(() => {
    const close = (e: KeyboardEvent) => e.key === 'Escape' && onClose()
    window.addEventListener('keydown', close)
    return () => window.removeEventListener('keydown', close)
  }, [onClose])
  const list = history.data ?? []
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4" onClick={onClose}>
      <div role="dialog" aria-modal="true" aria-label="Historial de bases" className="flex max-h-[85vh] w-full max-w-lg flex-col rounded-2xl border border-line bg-surface shadow-xl" onClick={(e) => e.stopPropagation()}>
        <div className="flex items-center justify-between gap-3 px-5 pt-5 pb-3">
          <h2 className="text-lg font-bold">Historial de bases</h2>
          <div className="flex items-center gap-2">
            <Select aria-label="Ley" value={karatId} onChange={(e) => setKaratId(e.target.value)} className="w-28">
              {rows.map((r) => (
                <option key={r.karatId} value={r.karatId}>
                  {r.code}
                </option>
              ))}
            </Select>
            <button type="button" onClick={onClose} aria-label="Cerrar" className="rounded-lg p-1.5 text-ink-2 hover:bg-surface-2">
              <IconX size={19} />
            </button>
          </div>
        </div>
        <ErrorNote error={history.error} />
        <div className="overflow-y-auto border-t border-line">
          {history.isLoading ? (
            <Loading />
          ) : !list.length ? (
            <p className="px-5 py-4 text-sm text-ink-2">Esta ley aún no tiene base.</p>
          ) : (
            <table className="w-full text-sm">
              <tbody className="divide-y divide-line">
                {list.map((r, i) => {
                  const before = list[i + 1]?.pricePerGram?.rounded
                  const now = r.pricePerGram?.rounded
                  const diff = before != null && now != null ? now - before : null
                  return (
                    <tr key={r.id}>
                      <td className="px-5 py-2.5 text-ink-2 whitespace-nowrap">{dateTime(r.effectiveFrom)}</td>
                      <td className="px-3 py-2.5 text-xs text-ink-3">
                        {r.source?.startsWith('Manual') ? 'Manual' : r.source?.startsWith('Autom') ? 'Automática' : r.source}
                        {r.margin != null && ` · margen ${number(r.margin, 1)} %`}
                      </td>
                      <td className="num px-3 py-2.5 text-right font-semibold text-gold-ink">{money(now)}</td>
                      <td className={diff == null || diff === 0 ? 'num whitespace-nowrap px-5 py-2.5 text-right text-ink-3' : 'num whitespace-nowrap px-5 py-2.5 text-right text-ink-2'}>
                        {diff == null ? '' : diff === 0 ? 'Igual' : `${diff > 0 ? '+' : '−'} ${money(Math.abs(diff))}`}
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          )}
        </div>
      </div>
    </div>
  )
}

function ReferenceCard({ quote }: { quote?: ReferenceQuote | null }) {
  const { isOwner } = useSession()
  const queries = useQueryClient()
  const notify = useToast()
  const refresh = useMutation({
    mutationFn: () => api<MarketCheck>('POST', '/api/gold/market/refresh'),
    onSuccess: (check) => {
      queries.setQueryData(['market'], check)
      // Show the new quote right away: refetching it from a slow server left the old time on screen for a while.
      if (check.quote) queries.setQueryData(['quote-latest'], check.quote)
      queries.invalidateQueries({ queryKey: ['quote-latest'] })
      notify(check.quote ? 'Referencia actualizada' : 'No se pudo actualizar', check.quote ? 'ok' : 'error')
    },
  })
  const manual = quote?.source === 'Manual'
  return (
    <Card className="p-5">
      <div className="flex items-center justify-between gap-2">
        <h2 className="font-bold">Cotización de referencia</h2>
        {quote && <span className={manual ? 'text-xs font-semibold text-gold-ink' : 'text-xs font-semibold text-emerald-ink'}>● {manual ? 'Manual' : 'Automática'}</span>}
      </div>
      {quote ? (
        <>
          {quote.usdPerOunce != null && (
            <div className="mt-3 grid grid-cols-2 gap-3 text-sm">
              <div>
                <div className="text-xs text-ink-3">Oro</div>
                <div className="num font-semibold">USD {number(quote.usdPerOunce, 2)}/oz</div>
              </div>
              <div>
                <div className="text-xs text-ink-3">TRM</div>
                <div className="num font-semibold">{number(quote.trm, 2)}</div>
              </div>
            </div>
          )}
          <div className="mt-3 flex flex-wrap items-end justify-between gap-3">
            <div>
              <div className="text-xs text-ink-3">Gramo de oro fino</div>
              <div className="num text-2xl font-semibold text-gold-ink">{money(quote.fineGramPrice?.amount)}</div>
              <div className="text-xs text-ink-3">Actualizada {dateTime(quote.quotedAt)}</div>
            </div>
            {isOwner && (
              <Button icon={<IconRefresh size={17} />} busy={refresh.isPending} onClick={() => refresh.mutate()}>
                Actualizar referencia
              </Button>
            )}
          </div>
        </>
      ) : (
        <div className="mt-2 flex items-center justify-between gap-3">
          <p className="text-sm text-ink-2">Aún no hay cotización.</p>
          {isOwner && (
            <Button icon={<IconRefresh size={17} />} busy={refresh.isPending} onClick={() => refresh.mutate()}>
              Actualizar referencia
            </Button>
          )}
        </div>
      )}
      <ErrorNote error={refresh.error} />
      {refresh.data?.problem && <div className="mt-3 rounded-lg bg-warn-soft px-3 py-2 text-sm font-semibold text-warn">{refresh.data.problem}</div>}
    </Card>
  )
}

function NewBase({ quote }: { quote?: ReferenceQuote | null }) {
  const settings = useSettings()
  const rates = useRates()
  const queries = useQueryClient()
  const notify = useToast()
  const [margin, setMargin] = useState('')
  const [source, setSource] = useState<'AUTO' | 'MANUAL'>('AUTO')
  // "Automática" must use the last automatic quote, not a manual one registered after it.
  const market = useMarket(true)
  const autoQuote = quote && quote.source !== 'Manual' ? quote : (market.data?.quote ?? null)
  const [price, setPrice] = useState('')
  const [full, setFull] = useState(false)
  const marginValue = margin.trim() ? parseDecimal(margin) : undefined
  const marginProblem =
    marginValue === null ? 'Escribe un porcentaje, por ejemplo 12,5.' : marginValue != null && (marginValue < 0 || marginValue >= 100) ? 'Debe estar entre 0 y 100.' : null
  const priceProblem = amountError(price, 'decimal')

  // "A mano" in the market ribbon links here: switch to a manual quote and focus its field.
  const { hash } = useLocation()
  const box = useRef<HTMLDivElement>(null)
  useEffect(() => {
    if (!box.current || (hash !== '#cotizacion-manual' && hash !== '#calcular-base')) return
    if (hash === '#cotizacion-manual') setSource('MANUAL')
    box.current.scrollIntoView({ behavior: 'smooth', block: 'center' })
    setTimeout(() => box.current?.querySelector<HTMLInputElement>(hash === '#cotizacion-manual' ? 'input[name=fino]' : 'input')?.focus({ preventScroll: true }), 50)
  }, [hash])

  const manual = source === 'MANUAL'
  const fine = manual && !priceProblem ? parseDecimal(price) : null
  // A manual price far from the last quote is probably a typo (82 instead of 412.000).
  const reference = quote?.fineGramPrice?.amount
  const farFromQuote = fine != null && reference ? Math.abs(fine - reference) / reference > 0.3 : false
  const body = { quoteId: autoQuote?.id, margin: marginValue ?? undefined }
  const preview = useQuery({
    queryKey: ['rates-preview', autoQuote?.id, marginValue ?? null],
    queryFn: () => api<Rate[]>('POST', '/api/gold/rates/preview', { body }),
    enabled: !!autoQuote?.id && !marginProblem && !manual,
  })
  // With a typed price the base is calculated here, like the server does, so it shows before registering anything.
  const manualPreview = useMemo(() => {
    if (fine == null || marginProblem) return []
    const m = marginValue ?? settings.data?.buyMargin ?? 0
    const rounding = settings.data?.rateRounding
    const round = (v: number) => {
      const multiple = rounding?.multiple ?? 0
      if (!rounding || rounding.mode === 'NONE' || multiple <= 0) return Math.round(v * 100) / 100
      const steps = v / multiple
      return (rounding.mode === 'UP' ? Math.ceil(steps - 1e-9) : Math.floor(steps + 1e-9)) * multiple
    }
    return (rates.data ?? [])
      .filter((r) => r.purityThousandths)
      .map((r) => ({ karatId: r.karatId, pricePerGram: { rounded: round((fine * r.purityThousandths! * (1 - m / 100)) / 1000) } }) as Rate)
  }, [fine, marginValue, marginProblem, settings.data, rates.data])
  const apply = useMutation({
    mutationFn: async () => {
      let quoteId = autoQuote?.id
      if (manual) {
        const registered = await api<ReferenceQuote>('POST', '/api/gold/quotes', { body: { fineGramPrice: fine, source: 'Manual' } })
        quoteId = registered.id
      }
      return api<Rate[]>('POST', '/api/gold/rates/auto-calculate', { body: { ...body, quoteId } })
    },
    onSuccess: () => {
      notify('Base aplicada')
      setPrice('')
      setConfirming(false)
      queries.invalidateQueries({ queryKey: ['rates'] })
      queries.invalidateQueries({ queryKey: ['quote-latest'] })
      queries.invalidateQueries({ queryKey: ['analytics'] })
    },
  })
  const row = (karatId?: string) => rates.data?.find((r) => r.karatId === karatId)
  // Margin the current base was calculated with, so a different default margin does not surprise the owner.
  const currentMargin = rates.data?.find((r) => r.rate?.margin != null)?.rate?.margin
  const next = [...(manual ? manualPreview : (preview.data ?? []))].sort((a, b) => (row(b.karatId)?.purityThousandths ?? 0) - (row(a.karatId)?.purityThousandths ?? 0))
  const top = next[0]
  const topNow = row(top?.karatId)?.rate?.pricePerGram?.rounded
  const topNew = top?.pricePerGram?.rounded
  const change = topNow != null && topNew != null ? topNew - topNow : null
  // The comparison mixes two things: the gold price and the margin. Show both so the percentage makes sense.
  const usedMargin = marginValue ?? settings.data?.buyMargin
  const topPurity = row(top?.karatId)?.purityThousandths
  const newFine = manual ? fine : autoQuote?.fineGramPrice?.amount
  // A very high margin or a big jump is usually a typo (90 instead of 9): it needs a second click.
  const highMargin = usedMargin != null && usedMargin > 30
  const bigJump = change != null && topNow ? Math.abs(change) / topNow > 0.25 : false
  const risky = highMargin || bigJump
  const [confirming, setConfirming] = useState(false)
  useEffect(() => setConfirming(false), [margin, price, source])
  // Gold price the current base was calculated with, recovered from its 24K price and margin.
  const nowFine = topNow != null && topPurity && currentMargin != null ? topNow / ((topPurity / 1000) * (1 - currentMargin / 100)) : null
  // What a gram is worth at today's gold price, so the gain of both bases is measured the same way.
  const worth = newFine != null && topPurity ? (newFine * topPurity) / 1000 : null
  const gainNow = worth != null && topNow != null ? worth - topNow : null
  const gainNew = worth != null && topNew != null ? worth - topNew : null
  const pct = (a: number, b: number) => number(Math.abs(a / b - 1) * 100, 1)
  const reasons: string[] = []
  if (nowFine != null && newFine != null && Math.abs(newFine / nowFine - 1) >= 0.001)
    reasons.push(`el oro ${newFine > nowFine ? 'subió' : 'bajó'} ${pct(newFine, nowFine)} %`)
  if (currentMargin != null && usedMargin != null && Math.abs(usedMargin - currentMargin) >= 0.05)
    reasons.push(`${usedMargin < currentMargin ? 'bajaste' : 'subiste'} el margen de ${number(currentMargin, 1)} % a ${number(usedMargin, 1)} %`)
  const why =
    change == null || !topNow
      ? null
      : change === 0
        ? 'Pagarás lo mismo por gramo.'
        : `Pagarás ${pct(topNew!, topNow)} % ${change > 0 ? 'más' : 'menos'} por gramo${reasons.length ? `: ${reasons.join(' y ')}` : ''}.`

  return (
    <div id="calcular-base" ref={box}>
      <Card>
        <CardHeader title="Calcular nueva base" />
        <div className="flex flex-col gap-3 px-5 pb-5">
          <div className="flex items-center justify-between gap-3">
            <span className="text-sm font-semibold text-ink-2">
              Margen de compra
              {currentMargin != null && <span className="block text-xs font-normal text-ink-3">Vigente: {number(currentMargin, 1)} %</span>}
            </span>
            <div className="relative w-32">
              <Input inputMode="decimal" value={margin} onChange={(e) => setMargin(e.target.value)} placeholder={number(settings.data?.buyMargin, 1)} aria-label="Margen de compra (%)" className="num w-full pr-8 text-right" />
              <span className="pointer-events-none absolute right-3 top-1/2 -translate-y-1/2 text-ink-2">%</span>
            </div>
          </div>
          {marginProblem && <p className="text-sm text-danger">{marginProblem}</p>}
          <div className="flex items-center justify-between gap-3">
            <span className="text-sm font-semibold text-ink-2">Fuente de cotización</span>
            <Segmented label="Fuente de cotización" value={source} onChange={setSource} options={[{ value: 'AUTO', label: 'Automática' }, { value: 'MANUAL', label: 'Manual' }]} />
          </div>
          {manual && (
            <div className="flex items-center justify-between gap-3">
              <span className="text-sm font-semibold text-ink-2">Gramo de oro fino</span>
              <div className="relative w-44">
                <span className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-ink-2">$</span>
                <Input
                  name="fino"
                  inputMode="decimal"
                  value={price}
                  onChange={(e) => setPrice(e.target.value)}
                  placeholder={reference ? number(reference, 0) : '413.560'}
                  aria-label="Gramo de oro fino (pesos)"
                  className="num w-full pl-7 text-right"
                />
              </div>
            </div>
          )}
          {manual && price && priceProblem && <p className="text-sm text-danger">{priceProblem}</p>}
          {!manual && !autoQuote && !market.isLoading && (
            <p className="rounded-lg bg-warn-soft px-3 py-2 text-sm text-warn">No hay cotización automática. Pulsa «Actualizar referencia» o usa Manual.</p>
          )}
          {farFromQuote && <p className="rounded-lg bg-warn-soft px-3 py-2 text-sm text-warn">Revisa el valor: la última cotización fue {money(reference)} por gramo fino.</p>}
          <ErrorNote error={preview.error ?? apply.error} />
          <div className="rounded-xl bg-surface-2 px-4 py-3 text-sm">
            <div className="grid grid-cols-[minmax(0,1.3fr)_minmax(0,1fr)_minmax(0,1fr)] gap-x-3">
              <span />
              <span className="pb-1.5 text-right text-xs text-ink-2">Hoy</span>
              <span className="pb-1.5 text-right text-xs font-semibold">Con esta base</span>
              <span className="border-t border-line py-2 text-ink-2">Pagas por gramo {row(top?.karatId)?.code ?? ''}</span>
              <span className="num border-t border-line py-2 text-right text-ink-2">{money(topNow)}</span>
              <span className="num border-t border-line py-2 text-right font-semibold text-gold-ink">{money(topNew)}</span>
              <span className="border-t border-line py-2 text-ink-2">Ganas por gramo {row(top?.karatId)?.code ?? ''}</span>
              <span className="num border-t border-line py-2 text-right text-ink-2">{money(gainNow)}</span>
              <span className={cx('num border-t border-line py-2 text-right font-semibold', gainNew != null && gainNew < 0 && 'text-danger')}>
                {money(gainNew)}
              </span>
            </div>
            {why && <p className="mt-1 border-t border-line pt-2 text-ink-2">{why}</p>}
          </div>
          {full && next.length > 0 && (
            <table className="w-full text-sm">
              <thead className="text-left text-xs uppercase tracking-wide text-ink-3">
                <tr>
                  <th className="py-2 font-semibold">Ley</th>
                  <th className="py-2 text-right font-semibold">Vigente</th>
                  <th className="py-2 text-right font-semibold">Nueva</th>
                  <th className="py-2 text-right font-semibold">Cambio</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-line">
                {next.map((r) => {
                  const now = row(r.karatId)?.rate?.pricePerGram?.rounded
                  const nu = r.pricePerGram?.rounded
                  const d = now != null && nu != null ? nu - now : null
                  return (
                    <tr key={r.karatId}>
                      <td className="py-2 font-bold">{row(r.karatId)?.code}</td>
                      <td className="num py-2 text-right text-ink-2">{money(now)}</td>
                      <td className="num py-2 text-right font-semibold text-gold-ink">{money(nu)}</td>
                      <td className={d == null || d === 0 ? 'num py-2 text-right text-ink-3' : 'num py-2 text-right text-ink-2'}>
                        {d == null ? '—' : d === 0 ? 'Igual' : `${d > 0 ? '+' : '−'} ${money(Math.abs(d))}`}
                      </td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          )}
          {risky && next.length > 0 && (
            <p className="rounded-lg bg-warn-soft px-3 py-2 text-sm text-warn" role="alert">
              {highMargin
                ? `Un margen de ${number(usedMargin, 1)} % es muy alto: pagarías ${money(topNew)} por un gramo de ${row(top?.karatId)?.code ?? ''} que vale cerca de ${money(newFine != null && topPurity ? (newFine * topPurity) / 1000 : null)}. Revisa el valor.`
                : `El precio de compra cambia ${number((Math.abs(change!) / topNow!) * 100, 1)} % frente a la base vigente. Revisa antes de aplicar.`}
            </p>
          )}
          <div className="grid grid-cols-2 gap-3">
            <Button disabled={!next.length} onClick={() => setFull((f) => !f)}>
              {full ? 'Ocultar cálculo' : 'Ver cálculo completo'}
            </Button>
            <Button
              variant={confirming ? 'danger' : 'primary'}
              icon={<IconCheck size={17} />}
              busy={apply.isPending}
              disabled={!next.length || !!marginProblem}
              onClick={() => (risky && !confirming ? setConfirming(true) : apply.mutate())}
            >
              {confirming ? 'Sí, aplicar igual' : 'Aplicar esta base'}
            </Button>
          </div>
        </div>
      </Card>
    </div>
  )
}

export default function RatesPage() {
  const { isOwner } = useSession()
  const rates = useRates()
  const quote = useLatestQuote()
  const [history, setHistory] = useState(false)

  return (
    <div className="mx-auto max-w-[1240px]">
      <PageHeader
        title="Base de compra"
        actions={
          isOwner && (
            <Button
              variant="primary"
              icon={<IconCalculator size={18} />}
              onClick={() => {
                const box = document.getElementById('calcular-base')
                box?.scrollIntoView({ behavior: 'smooth', block: 'center' })
                box?.querySelector('input')?.focus({ preventScroll: true })
              }}
            >
              Calcular nueva base
            </Button>
          )
        }
      />
      {rates.isLoading ? (
        <Loading />
      ) : (
        <div className="grid grid-cols-[minmax(0,1fr)] items-start gap-5 xl:grid-cols-[minmax(0,1.55fr)_minmax(0,1fr)]">
          <CurrentPrices onHistory={() => setHistory(true)} />
          <div className="flex flex-col gap-5">
            <ReferenceCard quote={quote.data} />
            {isOwner && <NewBase quote={quote.data} />}
          </div>
        </div>
      )}
      {history && <History onClose={() => setHistory(false)} />}
    </div>
  )
}
