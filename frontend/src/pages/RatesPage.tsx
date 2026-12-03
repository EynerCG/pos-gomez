// Rates: today's buy price per karat, the market reference (automatic or by hand) and, for the owner,
// reviewing and applying new rates. Rates never change on their own: the owner applies them.
import { useEffect, useRef, useState } from 'react'
import { useLocation } from 'react-router-dom'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { IconCheck, IconRefresh, IconWorld } from '@tabler/icons-react'
import { api } from '../api/client'
import { useLatestQuote, useMarket, useRates, useSettings } from '../api/queries'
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
        hint="Oro internacional y TRM oficial, consultados por el sistema."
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
  const [usd, setUsd] = useState('')
  const [trm, setTrm] = useState('')
  const [tried, setTried] = useState(false)
  const queries = useQueryClient()
  const notify = useToast()
  const usdProblem = amountError(usd, 'decimal')
  const trmProblem = amountError(trm, 'decimal')
  // "A mano" in the market ribbon links here: bring the form into view and focus the first field.
  const { hash } = useLocation()
  const box = useRef<HTMLDivElement>(null)
  useEffect(() => {
    if (hash !== '#cotizacion-manual' || !box.current) return
    box.current.scrollIntoView({ behavior: 'smooth', block: 'center' })
    box.current.querySelector('input')?.focus({ preventScroll: true })
  }, [hash])
  const save = useMutation({
    mutationFn: () => api<ReferenceQuote>('POST', '/api/gold/quotes', { body: { usdPerOunce: parseDecimal(usd), trm: parseDecimal(trm), source: 'Manual' } }),
    onSuccess: () => {
      notify('Cotización registrada')
      setUsd('')
      setTrm('')
      setTried(false)
      queries.invalidateQueries({ queryKey: ['quote-latest'] })
    },
  })
  return (
    <div id="cotizacion-manual" ref={box}>
      <Card>
        <CardHeader title="Cotización a mano" hint="Si la consulta automática falla o quieres otro valor." />
      <form
        className="grid grid-cols-2 gap-3 px-5 pb-5"
        noValidate
        onSubmit={(e) => {
          e.preventDefault()
          setTried(true)
          if (!usdProblem && !trmProblem) save.mutate()
        }}
      >
        <Field label="USD por onza" error={(tried || usd) && usdProblem ? usdProblem : null}>
          <Input inputMode="decimal" value={usd} onChange={(e) => setUsd(e.target.value)} className="num" placeholder="3.651,93" />
        </Field>
        <Field label="TRM" error={(tried || trm) && trmProblem ? trmProblem : null}>
          <Input inputMode="decimal" value={trm} onChange={(e) => setTrm(e.target.value)} className="num" placeholder="3.468,37" />
        </Field>
        <div className="col-span-2">
          <ErrorNote error={save.error} />
        </div>
        <Button type="submit" className="col-span-2" busy={save.isPending} disabled={!!usdProblem || !!trmProblem}>
          Registrar cotización
        </Button>
      </form>
      </Card>
    </div>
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
      <PageHeader title="Tarifas" subtitle="Precio de compra por gramo según la ley." />
      {rates.isLoading ? (
        <Loading />
      ) : (
        <div className="grid gap-5 lg:grid-cols-[minmax(0,1.3fr)_minmax(0,1fr)] items-start">
          <div className="flex flex-col gap-5">
            <Card>
              <CardHeader title="Tarifas vigentes" />
              <ErrorNote error={rates.error} />
              <div className="overflow-x-auto border-t border-line">
                <table className="w-full text-sm">
                  <thead className="text-left text-xs uppercase tracking-wide text-ink-3">
                    <tr>
                      <th className="px-5 py-2.5 font-semibold">Ley</th>
                      <th className="px-5 py-2.5 font-semibold text-right">Gramo</th>
                      <th className="px-5 py-2.5 font-semibold text-right">Castellano</th>
                      <th className="px-5 py-2.5 font-semibold text-right">Tomín</th>
                      <th className="px-5 py-2.5 font-semibold">Estado</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-line">
                    {(rates.data ?? []).map((r) => (
                      <tr key={r.karatId}>
                        <td className="px-5 py-3">
                          <div className="font-bold">{r.code}</div>
                          <div className="text-xs text-ink-3">{r.purityThousandths} milésimas</div>
                        </td>
                        <td className="num px-5 py-3 text-right font-semibold text-gold-ink">{money(r.rate?.pricePerGram?.rounded)}</td>
                        <td className="num px-5 py-3 text-right">{money(r.pricePerCastellano)}</td>
                        <td className="num px-5 py-3 text-right">{money(r.pricePerTomin)}</td>
                        <td className="px-5 py-3">
                          {!r.rate ? <Badge>Sin tarifa</Badge> : r.expired ? <Badge tone="warn">Vencida</Badge> : <Badge tone="ok">Vigente</Badge>}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </Card>
            {isOwner && quote.data && <ApplyRates quote={quote.data} />}
          </div>
          <div className="flex flex-col gap-5">
            <Card className="p-5">
              <div className="flex items-center gap-2 font-bold">
                <IconWorld size={19} className="text-emerald-ink" /> Cotización de referencia
              </div>
              {quote.data ? (
                <div className="mt-3 grid grid-cols-2 gap-3 text-sm">
                  <div>
                    <div className="text-xs text-ink-3">Oro</div>
                    <div className="num font-semibold">USD {number(quote.data.usdPerOunce, 2)}/oz</div>
                  </div>
                  <div>
                    <div className="text-xs text-ink-3">TRM</div>
                    <div className="num font-semibold">{number(quote.data.trm, 2)}</div>
                  </div>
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
