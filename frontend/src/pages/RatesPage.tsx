// Rates: today's buy price per karat, the market reference (automatic or by hand) and, for the owner,
// reviewing and applying new rates. Rates never change on their own: the owner applies them.
import { useEffect, useRef, useState } from 'react'
import { useLocation } from 'react-router-dom'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { IconCheck, IconRefresh, IconSearch, IconWorld } from '@tabler/icons-react'
import { api } from '../api/client'
import { gramsInPriceUnit, useLatestQuote, useMarket, useRates, useSettings } from '../api/queries'
import type { MarketCheck, Rate, ReferenceQuote } from '../api/types'
import { useSession } from '../app/session'
import { useToast } from '../app/toast'
import { amountError, dateTime, money, number, parseDecimal } from '../lib/format'
import { Badge, Button, Card, CardHeader, ErrorNote, Field, Input, Loading, PageHeader } from '../ui/kit'

function MarketCard() {
  const market = useMarket(true)
  const queries = useQueryClient()
  const notify = useToast()
  const refresh = useMutation({
    mutationFn: () => api<MarketCheck>('POST', '/api/gold/market/refresh'),
    onSuccess: (check) => {
      queries.setQueryData(['market'], check)
      queries.invalidateQueries({ queryKey: ['quote-latest'] })
      notify(check.quote ? 'Precio del mercado actualizado' : 'No se registró: revisa el detalle', check.quote ? 'ok' : 'error')
    },
  })
  const m = refresh.data ?? market.data
  return (
    <Card>
      <CardHeader
        title="Precio del mercado"
       
        action={
          <Button icon={<IconRefresh size={17} />} busy={refresh.isPending} onClick={() => refresh.mutate()}>
            Consultar ahora
          </Button>
        }
      />
      <div className="px-5 pb-5 text-sm">
        <ErrorNote error={refresh.error} />
        {m ? (
          <div className="flex flex-col gap-2">
            {m.problem && <div className="rounded-lg bg-warn-soft px-3 py-2 text-warn font-semibold">{m.problem}</div>}
            {m.gold.map((g) => (
              <div key={g.source} className="flex justify-between">
                <span className="text-ink-2">{g.source}</span>
                <span className="num">{g.value != null ? `USD ${number(g.value, 2)}/oz` : <span className="text-danger">{g.error}</span>}</span>
              </div>
            ))}
            <div className="flex justify-between">
              <span className="text-ink-2">TRM · {m.trm.source}</span>
              <span className="num">{m.trm.value != null ? number(m.trm.value, 2) : <span className="text-danger">{m.trm.error}</span>}</span>
            </div>
            <div className="text-xs text-ink-3">Consultado {dateTime(m.at)}</div>
          </div>
        ) : (
          <p className="text-ink-2">Todavía no se ha consultado desde que arrancó el servidor.</p>
        )}
      </div>
    </Card>
  )
}

function ManualQuote() {
  const [price, setPrice] = useState('')
  const [tried, setTried] = useState(false)
  const queries = useQueryClient()
  const notify = useToast()
  const problem = amountError(price, 'decimal')
  // "A mano" in the market ribbon links here: bring the form into view and focus the field.
  const { hash } = useLocation()
  const box = useRef<HTMLDivElement>(null)
  useEffect(() => {
    if (hash !== '#cotizacion-manual' || !box.current) return
    box.current.scrollIntoView({ behavior: 'smooth', block: 'center' })
    box.current.querySelector('input')?.focus({ preventScroll: true })
  }, [hash])
  const save = useMutation({
    mutationFn: () => api<ReferenceQuote>('POST', '/api/gold/quotes', { body: { fineGramPrice: parseDecimal(price), source: 'Manual' } }),
    onSuccess: () => {
      notify('Cotización registrada')
      setPrice('')
      setTried(false)
      queries.invalidateQueries({ queryKey: ['quote-latest'] })
      queries.invalidateQueries({ queryKey: ['analytics'] })
    },
  })
  return (
    <div id="cotizacion-manual" ref={box}>
      <Card>
        <CardHeader title="Cotización a mano" />
        <form
          className="flex flex-col gap-3 px-5 pb-5"
          noValidate
          onSubmit={(e) => {
            e.preventDefault()
            setTried(true)
            if (!problem) save.mutate()
          }}
        >
          <Field label="Gramo de oro fino (pesos)" error={(tried || price) && problem ? problem : null}>
            <Input inputMode="decimal" value={price} onChange={(e) => setPrice(e.target.value)} className="num" placeholder="416.332" />
          </Field>
          <ErrorNote error={save.error} />
          <Button type="submit" busy={save.isPending} disabled={!!problem}>
            Registrar cotización
          </Button>
        </form>
      </Card>
    </div>
  )
}

type RateRow = NonNullable<ReturnType<typeof useRates>['data']>[number]

/**
 * Reads what the owner typed: a code ("18K"), karats ("20" or "20K"), thousandths ("875") or a fraction ("0,875").
 * Returns the purity in thousandths, or null when it is not a number.
 */
function purityOf(text: string): number | null {
  const t = text.trim().toUpperCase().replace(/\s/g, '')
  if (!t) return null
  const karats = /^(\d+(?:[.,]\d+)?)K$/.exec(t)
  if (karats) return (parseFloat(karats[1].replace(',', '.')) * 1000) / 24
  const n = parseDecimal(t)
  if (n == null || n <= 0) return null
  if (n <= 1) return n * 1000
  if (n <= 24) return (n * 1000) / 24
  return n <= 1000 ? n : null
}

/**
 * Price per gram for any purity from the base table: between two karats it follows the straight line between
 * their prices, outside them it keeps the price per fine gram of the nearest one. Exact on the karats themselves.
 */
function priceFor(purity: number, rows: RateRow[]) {
  const priced = rows
    .filter((r) => r.rate?.pricePerGram?.rounded != null && r.purityThousandths)
    .map((r) => ({ code: r.code, purity: r.purityThousandths!, price: r.rate!.pricePerGram!.rounded! }))
    .sort((a, b) => a.purity - b.purity)
  if (!priced.length) return null
  const exact = priced.find((r) => Math.abs(r.purity - purity) < 0.5)
  if (exact) return { price: exact.price, from: exact.code }
  const above = priced.find((r) => r.purity > purity)
  const below = [...priced].reverse().find((r) => r.purity < purity)
  if (above && below) {
    const t = (purity - below.purity) / (above.purity - below.purity)
    return { price: below.price + t * (above.price - below.price), from: `entre ${below.code} y ${above.code}` }
  }
  const near = (above ?? below)!
  return { price: (near.price / near.purity) * purity, from: `proporcional a ${near.code}` }
}

function BaseTable() {
  const rates = useRates()
  const settings = useSettings()
  const [query, setQuery] = useState('')
  const [weight, setWeight] = useState('')
  const rows = rates.data ?? []
  const q = query.trim().toUpperCase()
  const purity = purityOf(query)
  const result = purity != null ? priceFor(purity, rows) : null
  const matches = q ? rows.filter((r) => r.code?.toUpperCase().includes(q) || String(r.purityThousandths).includes(q) || (purity != null && Math.abs((r.purityThousandths ?? 0) - purity) < 0.5)) : rows
  // A ley that is not in the table still shows the whole base next to its calculation.
  const shown = matches.length ? matches : rows
  const castellano = gramsInPriceUnit('CASTELLANO', settings.data)
  const tomin = gramsInPriceUnit('TOMIN', settings.data)
  const real = gramsInPriceUnit('REAL', settings.data)
  const grain = gramsInPriceUnit('GRAIN', settings.data)
  const grams = parseDecimal(weight)
  return (
    <Card>
      <CardHeader title="Base" />
      <ErrorNote error={rates.error} />
      <div className="flex flex-wrap items-end gap-3 px-5 pb-4">
        <label className="relative min-w-56 flex-1">
          <span className="sr-only">Buscar o calcular una ley</span>
          <IconSearch size={17} className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-ink-3" />
          <Input value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Ley: 18K, 20, 875 o 0,875" className="w-full pl-9" />
        </label>
        {result && (
          <label className="w-32">
            <span className="sr-only">Peso en gramos</span>
            <Input inputMode="decimal" value={weight} onChange={(e) => setWeight(e.target.value)} placeholder="Peso (g)" className="num w-full" />
          </label>
        )}
      </div>
      {result && purity != null && (
        <div className="mx-5 mb-4 rounded-xl border border-gold/50 bg-surface-2 px-4 py-3">
          <div className="flex flex-wrap items-baseline justify-between gap-x-4 gap-y-1">
            <div className="num font-bold">
              {number(purity, 1)} milésimas · {number((purity * 24) / 1000, 1)}K
              <span className="ml-2 font-sans text-xs font-normal text-ink-3">{result.from}</span>
            </div>
            {grams != null && grams > 0 && (
              <div className="text-sm">
                <span className="text-ink-3">A pagar por {number(grams, 3)} g: </span>
                <span className="num text-lg font-semibold">{money(Math.round(result.price * grams))}</span>
              </div>
            )}
          </div>
          <div className="mt-3 grid grid-cols-[repeat(auto-fit,minmax(6.5rem,1fr))] gap-3">
            {(
              [
                ['Gramo', 1],
                ['Castellano', castellano],
                ['Tomín', tomin],
                ['Real', real],
                ['Grano', grain],
              ] as const
            ).map(([label, size], i) => (
              <div key={label}>
                <div className="text-xs text-ink-3">{label}</div>
                <div className={i === 0 ? 'num text-lg font-semibold text-gold-ink' : 'num font-semibold'}>{money(Math.round(result.price * size))}</div>
              </div>
            ))}
          </div>
        </div>
      )}
      {query && purity == null && !matches.length && <p className="px-5 pb-4 text-sm text-ink-2">No hay una ley que coincida.</p>}
      <div className="overflow-x-auto border-t border-line">
        <table className="w-full text-sm">
          <thead className="text-left text-xs uppercase tracking-wide text-ink-3">
            <tr>
              <th className="px-5 py-2.5 font-semibold">Ley</th>
              <th className="px-3 py-2.5 font-semibold text-right last:pr-5">Gramo</th>
              <th className="px-3 py-2.5 font-semibold text-right last:pr-5">Castellano</th>
              <th className="px-3 py-2.5 font-semibold text-right last:pr-5">Tomín</th>
              <th className="px-3 py-2.5 font-semibold text-right last:pr-5">Real</th>
              <th className="px-3 py-2.5 font-semibold text-right last:pr-5">Grano</th>
                          </tr>
          </thead>
          <tbody className="divide-y divide-line">
            {shown.map((r) => (
              <tr key={r.karatId}>
                <td className="px-5 py-3">
                  <div className="flex items-center gap-2 font-bold">
                    {r.code}
                    {!r.rate ? <Badge>Sin base</Badge> : r.expired ? <Badge tone="warn">Vencida</Badge> : null}
                  </div>
                  <div className="text-xs text-ink-3">{r.purityThousandths} milésimas</div>
                </td>
                <td className="num px-3 py-3 text-right last:pr-5 font-semibold text-gold-ink">{money(r.rate?.pricePerGram?.rounded)}</td>
                <td className="num px-3 py-3 text-right last:pr-5">{money(r.pricePerCastellano)}</td>
                <td className="num px-3 py-3 text-right last:pr-5">{money(r.pricePerTomin)}</td>
                <td className="num px-3 py-3 text-right last:pr-5">{r.rate?.pricePerGram?.rounded != null ? money(Math.round(r.rate.pricePerGram.rounded * real)) : '—'}</td>
                <td className="num px-3 py-3 text-right last:pr-5">{r.rate?.pricePerGram?.rounded != null ? money(Math.round(r.rate.pricePerGram.rounded * grain)) : '—'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </Card>
  )
}

function ApplyRates({ quote }: { quote: ReferenceQuote }) {
  const settings = useSettings()
  const rates = useRates()
  const [margin, setMargin] = useState('')
  const queries = useQueryClient()
  const notify = useToast()
  const marginValue = margin.trim() ? parseDecimal(margin) : undefined
  const marginProblem =
    marginValue === null ? 'Escribe un porcentaje, por ejemplo 12,5.' : marginValue != null && (marginValue < 0 || marginValue >= 100) ? 'Debe estar entre 0 y 100.' : null
  const body = () => ({ quoteId: quote.id, margin: marginValue ?? undefined })
  const preview = useMutation({ mutationFn: () => api<Rate[]>('POST', '/api/gold/rates/preview', { body: body() }) })
  const apply = useMutation({
    mutationFn: () => api<Rate[]>('POST', '/api/gold/rates/auto-calculate', { body: body() }),
    onSuccess: () => {
      notify('Tarifas aplicadas')
      preview.reset()
      queries.invalidateQueries({ queryKey: ['rates'] })
    },
  })
  const code = (karatId?: string) => rates.data?.find((r) => r.karatId === karatId)?.code
  const current = (karatId?: string) => rates.data?.find((r) => r.karatId === karatId)?.rate?.pricePerGram?.rounded
  return (
    <Card>
      <CardHeader title="Calcular tarifas con esta cotización" hint={`Gramo fino ${money(quote.fineGramPrice?.amount)} · ${quote.source ?? ''}`} />
      <div className="flex flex-col gap-3 px-5 pb-5">
        <div className="flex items-end gap-3">
          <Field label="Margen de compra (%)" error={marginProblem} hint={`Por defecto ${number(settings.data?.buyMargin, 2)} %`}>
            <Input inputMode="decimal" value={margin} onChange={(e) => setMargin(e.target.value)} placeholder={String(settings.data?.buyMargin ?? '')} className="num w-36" />
          </Field>
          <Button busy={preview.isPending} disabled={!!marginProblem} onClick={() => preview.mutate()}>
            Ver cálculo
          </Button>
        </div>
        <ErrorNote error={preview.error ?? apply.error} />
        {preview.data && (
          <>
            <table className="w-full text-sm">
              <thead className="text-left text-xs uppercase tracking-wide text-ink-3">
                <tr>
                  <th className="py-2 font-semibold">Ley</th>
                  <th className="py-2 font-semibold text-right">Actual</th>
                  <th className="py-2 font-semibold text-right">Nueva</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-line">
                {preview.data.map((r) => (
                  <tr key={r.karatId}>
                    <td className="py-2 font-bold">{code(r.karatId)}</td>
                    <td className="num py-2 text-right text-ink-2">{money(current(r.karatId))}</td>
                    <td className="num py-2 text-right font-semibold text-gold-ink">{money(r.pricePerGram?.rounded)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
            <Button variant="primary" icon={<IconCheck size={17} />} busy={apply.isPending} onClick={() => apply.mutate()}>
              Aplicar estas tarifas
            </Button>
          </>
        )}
      </div>
    </Card>
  )
}

export default function RatesPage() {
  const { isOwner } = useSession()
  const rates = useRates()
  const quote = useLatestQuote()

  return (
    <div className="mx-auto max-w-[1180px]">
      <PageHeader title="Tarifas" />
      {rates.isLoading ? (
        <Loading />
      ) : (
        <div className="grid gap-5 lg:grid-cols-[minmax(0,1.3fr)_minmax(0,1fr)] items-start">
          <div className="flex flex-col gap-5">
            <BaseTable />
            {isOwner && quote.data && <ApplyRates quote={quote.data} />}
          </div>
          <div className="flex flex-col gap-5">
            <Card className="p-5">
              <div className="flex items-center gap-2 font-bold">
                <IconWorld size={19} className="text-emerald-ink" /> Cotización de referencia
              </div>
              {quote.data ? (
                <div className="mt-3 grid grid-cols-2 gap-3 text-sm">
                  {quote.data.usdPerOunce != null && (
                    <>
                  <div>
                    <div className="text-xs text-ink-3">Oro</div>
                    <div className="num font-semibold">USD {number(quote.data.usdPerOunce, 2)}/oz</div>
                  </div>
                  <div>
                    <div className="text-xs text-ink-3">TRM</div>
                    <div className="num font-semibold">{number(quote.data.trm, 2)}</div>
                  </div>
                    </>
                  )}
                  <div className="col-span-2">
                    <div className="text-xs text-ink-3">Gramo de oro fino</div>
                    <div className="num text-2xl font-semibold text-gold-ink">{money(quote.data.fineGramPrice?.amount)}</div>
                    <div className="text-xs text-ink-3 mt-1">
                      {quote.data.source} · {dateTime(quote.data.quotedAt)}
                    </div>
                  </div>
                </div>
              ) : (
                <p className="mt-2 text-sm text-ink-2">Aún no hay cotización.</p>
              )}
            </Card>
            {isOwner && (
              <>
                <MarketCard />
                <ManualQuote />
              </>
            )}
          </div>
        </div>
      )}
    </div>
  )
}
