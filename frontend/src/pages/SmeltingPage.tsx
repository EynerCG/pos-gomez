// Smelting: pick bought pieces from the vault, send them to the crucible, weigh the grain, record the assay and
// sell the lot to a refinery or C.I. Each lot keeps the purchases (and sellers) it came from.
import { useEffect, useMemo, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { useMutation, useQueries, useQuery, useQueryClient } from '@tanstack/react-query'
import { IconChevronDown, IconChevronRight, IconFlame, IconFlask, IconScale, IconTruckDelivery, IconX } from '@tabler/icons-react'
import { api } from '../api/client'
import { useLatestQuote, useRates } from '../api/queries'
import type { Lot, Receipt, VaultItem } from '../api/types'
import { useSession } from '../app/session'
import { useToast } from '../app/toast'
import { amountError, dateTime, GOLD_TYPE_LABEL, grams, money, number, parseDecimal, parseMeasure, parsePesos } from '../lib/format'
import { Badge, Button, Card, CardHeader, cx, Empty, ErrorNote, Field, Input, Loading, PageHeader, Stat } from '../ui/kit'

type Status = NonNullable<Lot['status']>

const STATUS: Record<Status, { label: string; tone: 'gold' | 'emerald' | 'ok' | 'neutral' }> = {
  IN_CRUCIBLE: { label: 'En el crisol', tone: 'gold' },
  SMELTED: { label: 'Fundido', tone: 'emerald' },
  ASSAYED: { label: 'Ensayado', tone: 'emerald' },
  SOLD: { label: 'Vendido', tone: 'ok' },
  CANCELLED: { label: 'Anulado', tone: 'neutral' },
}

const STEPS: { status: Status; label: string }[] = [
  { status: 'IN_CRUCIBLE', label: 'Crisol' },
  { status: 'SMELTED', label: 'Fundido' },
  { status: 'ASSAYED', label: 'Ensayo' },
  { status: 'SOLD', label: 'Vendido' },
]

function useRefreshSmelting() {
  const queries = useQueryClient()
  return () => {
    for (const key of ['lots', 'vault', 'vault-items', 'dashboard']) queries.invalidateQueries({ queryKey: [key] })
  }
}

// ---------- Building a lot ----------

function BuildLot({ branchId }: { branchId?: string }) {
  const items = useQuery({
    queryKey: ['vault-items', branchId],
    queryFn: () => api<VaultItem[]>('GET', '/api/smelting/available', { query: { branchId } }),
  })
  const [picked, setPicked] = useState<Set<string>>(new Set())
  const [notes, setNotes] = useState('')
  const notify = useToast()
  const refresh = useRefreshSmelting()
  const list = items.data ?? []
  const chosen = list.filter((i) => i.line?.id && picked.has(i.line.id))
  const totals = chosen.reduce(
    (t, i) => ({ net: t.net + (i.line?.netGrams ?? 0), fine: t.fine + (i.line?.fineGrams ?? 0), cost: t.cost + (i.line?.value ?? 0) }),
    { net: 0, fine: 0, cost: 0 },
  )
  const create = useMutation({
    mutationFn: () => api<Lot>('POST', '/api/smelting/lots', { body: { branchId, purchaseLineIds: [...picked], notes: notes.trim() } }),
    onSuccess: (lot) => {
      notify(`Lote ${lot.number} enviado al crisol`)
      setPicked(new Set())
      setNotes('')
      refresh()
    },
  })
  const toggle = (id: string) =>
    setPicked((s) => {
      const next = new Set(s)
      if (next.has(id)) next.delete(id)
      else next.add(id)
      return next
    })
  const allPicked = list.length > 0 && chosen.length === list.length

  return (
    <Card>
      <CardHeader title="Armar un lote" />
      <ErrorNote error={items.error} />
      {items.isLoading ? (
        <Loading />
      ) : !list.length ? (
        <Empty
          icon={<IconScale size={20} />}
          title="No hay oro en la bóveda para fundir"
          action={
            <Link to="/comprar" className="text-sm font-semibold text-emerald-ink hover:underline">
              Comprar oro
            </Link>
          }
        >
          Lo que compras entra a la bóveda y desde aquí lo juntas en un lote.
        </Empty>
      ) : (
        <>
          <div className="overflow-x-auto border-t border-line">
            <table className="w-full text-sm">
              <thead className="text-left text-xs uppercase tracking-wide text-ink-3">
                <tr>
                  <th className="px-5 py-2.5 w-10">
                    <input
                      type="checkbox"
                      aria-label="Marcar todas"
                      checked={allPicked}
                      onChange={() => setPicked(allPicked ? new Set() : new Set(list.map((i) => i.line?.id ?? '').filter(Boolean)))}
                      className="size-4 accent-[var(--c-primary)]"
                    />
                  </th>
                  <th className="px-2 py-2.5 font-semibold">Comprobante</th>
                  <th className="px-2 py-2.5 font-semibold">Ley</th>
                  <th className="px-2 py-2.5 font-semibold">Tipo</th>
                  <th className="px-2 py-2.5 font-semibold text-right">Neto</th>
                  <th className="px-2 py-2.5 font-semibold text-right">Fino</th>
                  <th className="px-5 py-2.5 font-semibold text-right">Costo</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-line">
                {list.map((i) => {
                  const id = i.line?.id ?? ''
                  return (
                    <tr key={id} className={cx('cursor-pointer', picked.has(id) && 'bg-gold-soft/50')} onClick={() => toggle(id)}>
                      <td className="px-5 py-2.5">
                        <input
                          type="checkbox"
                          aria-label={`Pieza ${i.line?.karatCode} del comprobante ${i.purchaseNumber}`}
                          checked={picked.has(id)}
                          onChange={() => toggle(id)}
                          onClick={(e) => e.stopPropagation()}
                          className="size-4 accent-[var(--c-primary)]"
                        />
                      </td>
                      <td className="num px-2 py-2.5 font-semibold">{i.purchaseNumber}</td>
                      <td className="px-2 py-2.5 font-bold">{i.line?.karatCode}</td>
                      <td className="px-2 py-2.5 text-ink-2">
                        {GOLD_TYPE_LABEL[i.line?.goldType ?? 'LOOSE']}
                        {i.line?.description && i.line.description !== 'Oro' ? ` · ${i.line.description}` : ''}
                      </td>
                      <td className="num px-2 py-2.5 text-right">{grams(i.line?.netGrams)}</td>
                      <td className="num px-2 py-2.5 text-right text-gold-ink">{grams(i.line?.fineGrams)}</td>
                      <td className="num px-5 py-2.5 text-right">{money(i.line?.value)}</td>
                    </tr>
                  )
                })}
              </tbody>
            </table>
          </div>
          <div className="flex flex-wrap items-end gap-4 border-t border-line px-5 py-4">
            <div className="text-sm">
              <div className="text-ink-3 text-xs">Seleccionado</div>
              <div className="num font-semibold">
                {chosen.length} compra{chosen.length === 1 ? '' : 's'} · {grams(totals.net)} · fino {grams(totals.fine)} · {money(totals.cost)}
              </div>
            </div>
            <div className="flex-1 min-w-48">
              <Field label="Nota (opcional)">
                <Input value={notes} onChange={(e) => setNotes(e.target.value)} placeholder="Crisol 2, fundidor Pedro" />
              </Field>
            </div>
            <Button variant="gold" icon={<IconFlame size={18} />} busy={create.isPending} disabled={!chosen.length} onClick={() => create.mutate()}>
              Enviar al crisol
            </Button>
          </div>
          <div className="px-5 pb-4">
            <ErrorNote error={create.error} />
          </div>
        </>
      )}
    </Card>
  )
}

// ---------- Steps of a lot ----------

/** Above this loss (%) the weight must be confirmed: a real melt rarely loses this much (same rule as the server). */
const SUSPICIOUS_LOSS = 10

/**
 * Weighs the grain of a lot: the first time it is smelted, or to fix a weight typed wrong (only the owner, with a
 * reason, before the assay and the sale).
 */
function GrainForm({ lot, correcting }: { lot: Lot; correcting?: boolean }) {
  const [grain, setGrain] = useState('')
  const [reason, setReason] = useState('')
  const [checked, setChecked] = useState(false)
  const notify = useToast()
  const refresh = useRefreshSmelting()
  const problem = amountError(grain, 'measure')
  const value = problem ? null : parseMeasure(grain)
  const loss = value != null && lot.inputGrams ? ((lot.inputGrams - value) / lot.inputGrams) * 100 : null
  const high = loss != null && loss > SUSPICIOUS_LOSS
  const save = useMutation({
    mutationFn: () =>
      correcting
        ? api<Lot>('POST', `/api/smelting/lots/${lot.id}/grain`, { body: { grainGrams: value, reason: reason.trim(), confirmHighLoss: high && checked } })
        : api<Lot>('POST', `/api/smelting/lots/${lot.id}/smelt`, { body: { grainGrams: value, confirmHighLoss: high && checked } }),
    onSuccess: (l) => {
      notify(`${correcting ? 'Grano corregido' : 'Fundido'}: merma ${number(l.lossPercent)} %`, l.lossAboveTolerance ? 'error' : 'ok')
      setGrain('')
      setReason('')
      setChecked(false)
      refresh()
    },
  })
  const blocked = !!problem || (loss != null && loss < 0) || (high && !checked) || (!!correcting && !reason.trim())
  return (
    <form
      className="flex flex-col gap-3"
      noValidate
      onSubmit={(e) => {
        e.preventDefault()
        if (!blocked) save.mutate()
      }}
    >
      <div className="font-bold flex items-center gap-2">
        <IconScale size={18} className="text-emerald-ink" /> {correcting ? 'Corregir el peso del grano' : 'Pesar el grano'}
      </div>
      <Field
        label="Peso del grano o barra (g)"
        error={grain && problem ? problem : null}
        hint={correcting ? `Entraron ${grams(lot.inputGrams)} · registrado ${grams(lot.grainGrams)}` : `Entraron ${grams(lot.inputGrams)}`}
      >
        <Input inputMode="decimal" value={grain} onChange={(e) => setGrain(e.target.value)} className="num" placeholder="0,000" />
      </Field>
      {loss != null && (
        <div className={cx('rounded-lg px-3 py-2 text-sm font-semibold', loss < 0 ? 'bg-danger-soft text-danger' : high ? 'bg-warn-soft text-warn' : 'bg-surface-2 text-ink-2')}>
          {loss < 0 ? 'El grano pesa más de lo que entró: revisa el peso.' : `Merma ${number(loss)} % (${grams((lot.inputGrams ?? 0) - (value ?? 0))})`}
          {high && (
            <label className="mt-2 flex items-start gap-2 font-normal">
              <input type="checkbox" checked={checked} onChange={(e) => setChecked(e.target.checked)} className="mt-0.5 size-4 accent-[var(--c-gold)]" />
              <span>Es una merma muy alta. Revisé la báscula y el peso es correcto.</span>
            </label>
          )}
        </div>
      )}
      {correcting && (
        <Field label="Motivo">
          <Input value={reason} onChange={(e) => setReason(e.target.value)} placeholder="Se escribió mal el peso" />
        </Field>
      )}
      <ErrorNote error={save.error} />
      <Button type="submit" variant="primary" busy={save.isPending} disabled={blocked}>
        {correcting ? 'Guardar corrección' : 'Registrar fundición'}
      </Button>
    </form>
  )
}

function AssayForm({ lot }: { lot: Lot }) {
  const [purity, setPurity] = useState('')
  const [source, setSource] = useState('')
  const notify = useToast()
  const refresh = useRefreshSmelting()
  const value = parseDecimal(purity)
  const problem = !purity.trim()
    ? 'Escribe la ley en milésimas.'
    : value == null || !Number.isInteger(value) || value < 1 || value > 1000
      ? 'Escribe un número entero entre 1 y 1000, por ejemplo 750.'
      : null
  const assay = useMutation({
    mutationFn: () => api<Lot>('POST', `/api/smelting/lots/${lot.id}/assay`, { body: { purityThousandths: value, source: source.trim() } }),
    onSuccess: () => {
      notify('Ensayo registrado')
      refresh()
    },
  })
  return (
    <form
      className="flex flex-col gap-3"
      noValidate
      onSubmit={(e) => {
        e.preventDefault()
        if (!problem) assay.mutate()
      }}
    >
      <div className="font-bold flex items-center gap-2">
        <IconFlask size={18} className="text-emerald-ink" /> Ensayo (opcional)
      </div>
      <div className="grid grid-cols-2 gap-3">
        <Field label="Ley" error={purity && problem ? problem : null}>
          <Input inputMode="numeric" value={purity} onChange={(e) => setPurity(e.target.value)} className="num" placeholder="750" />
        </Field>
        <Field label="Laboratorio o fundidora">
          <Input value={source} onChange={(e) => setSource(e.target.value)} placeholder="Laboratorio X" />
        </Field>
      </div>
      {value != null && !problem && lot.grainGrams != null && (
        <div className="rounded-lg bg-surface-2 px-3 py-2 text-sm text-ink-2">
          Oro fino real: <b className="num text-gold-ink">{grams((lot.grainGrams * value) / 1000)}</b> (estimado {grams(lot.estimatedFineGrams)})
        </div>
      )}
      <ErrorNote error={assay.error} />
      <Button type="submit" busy={assay.isPending} disabled={!!problem}>
        Registrar ensayo
      </Button>
    </form>
  )
}

function SellForm({ lot }: { lot: Lot }) {
  const quote = useLatestQuote()
  const [buyer, setBuyer] = useState('')
  const [taxId, setTaxId] = useState('')
  const [fine, setFine] = useState('')
  const [price, setPrice] = useState('')
  const [deductions, setDeductions] = useState('')
  const [tried, setTried] = useState(false)
  const notify = useToast()
  const refresh = useRefreshSmelting()

  const fineValue = fine.trim() ? parseMeasure(fine) : (lot.fineGrams ?? null)
  const fineProblem = fine.trim() ? amountError(fine, 'measure') : null
  const priceProblem = amountError(price, 'pesos')
  const dedProblem = deductions.trim() ? amountError(deductions, 'pesos', { allowZero: true }) : null
  const buyerProblem = buyer.trim() ? null : 'Escribe a quién se vende.'
  const priceValue = priceProblem ? null : parsePesos(price)
  const dedValue = dedProblem || !deductions.trim() ? 0 : (parsePesos(deductions) ?? 0)
  const received = fineValue != null && priceValue != null ? fineValue * priceValue - dedValue : null
  const profit = received != null ? received - (lot.cost ?? 0) : null
  const invalid = !!(buyerProblem || fineProblem || priceProblem || dedProblem) || (received != null && received < 0)

  const sell = useMutation({
    mutationFn: () =>
      api<Lot>('POST', `/api/smelting/lots/${lot.id}/sell`, {
        body: {
          buyer: buyer.trim(),
          buyerTaxId: taxId.trim(),
          fineGramsSettled: fine.trim() ? fineValue : undefined,
          pricePerFineGram: priceValue,
          deductions: dedValue,
        },
      }),
    onSuccess: (l) => {
      notify(`Lote ${l.number} vendido: ganancia ${money(l.profit)}`)
      refresh()
    },
  })

  return (
    <form
      className="flex flex-col gap-3"
      noValidate
      onSubmit={(e) => {
        e.preventDefault()
        setTried(true)
        if (!invalid) sell.mutate()
      }}
    >
      <div className="font-bold flex items-center gap-2">
        <IconTruckDelivery size={18} className="text-emerald-ink" /> Vender a la fundidora o C.I.
      </div>
      <div className="grid grid-cols-2 gap-3">
        <Field label="Comprador" error={tried ? buyerProblem : null}>
          <Input value={buyer} onChange={(e) => setBuyer(e.target.value)} placeholder="Fundidora Antioquia" />
        </Field>
        <Field label="NIT">
          <Input value={taxId} onChange={(e) => setTaxId(e.target.value)} placeholder="900123456-7" />
        </Field>
        <Field label="Gramos finos liquidados" error={fineProblem} hint={`Si lo dejas vacío: ${grams(lot.fineGrams)}`}>
          <Input inputMode="decimal" value={fine} onChange={(e) => setFine(e.target.value)} className="num" placeholder={number(lot.fineGrams, 3)} />
        </Field>
        <Field
          label="Precio por gramo fino"
          error={(tried || price) && priceProblem ? priceProblem : null}
          hint={quote.data?.fineGramPrice?.amount ? `Mercado hoy ${money(quote.data.fineGramPrice.amount)}` : undefined}
        >
          <Input inputMode="numeric" value={price} onChange={(e) => setPrice(e.target.value)} className="num" placeholder="400.000" />
        </Field>
        <Field label="Descuentos (refinación, fletes)" error={dedProblem}>
          <Input inputMode="numeric" value={deductions} onChange={(e) => setDeductions(e.target.value)} className="num" placeholder="0" />
        </Field>
      </div>
      {received != null && (
        <div className="grid grid-cols-2 gap-3 rounded-xl bg-nav p-4 text-white">
          <div>
            <div className="text-[11px] uppercase tracking-wide text-nav-ink-2">Recibes</div>
            <div className="num text-xl font-semibold text-gold">{money(received)}</div>
          </div>
          <div>
            <div className="text-[11px] uppercase tracking-wide text-nav-ink-2">Ganancia (costo {money(lot.cost)})</div>
            <div className={cx('num text-xl font-semibold', (profit ?? 0) < 0 ? 'text-red-300' : 'text-white')}>{money(profit)}</div>
          </div>
        </div>
      )}
      {received != null && received < 0 && <div className="text-sm font-semibold text-danger">Los descuentos superan el valor del oro.</div>}
      <ErrorNote error={sell.error} />
      <Button type="submit" variant="gold" busy={sell.isPending} disabled={invalid && tried}>
        Registrar venta
      </Button>
    </form>
  )
}

function CancelLot({ lot }: { lot: Lot }) {
  const [open, setOpen] = useState(false)
  const [reason, setReason] = useState('')
  const notify = useToast()
  const refresh = useRefreshSmelting()
  const cancel = useMutation({
    mutationFn: () => api<Lot>('POST', `/api/smelting/lots/${lot.id}/cancel`, { body: { reason: reason.trim() } }),
    onSuccess: () => {
      notify('Lote anulado: el oro volvió a la bóveda')
      refresh()
    },
  })
  if (!open) {
    return (
      <Button variant="ghost" icon={<IconX size={16} />} onClick={() => setOpen(true)}>
        Anular lote
      </Button>
    )
  }
  return (
    <div className="flex flex-col gap-2 rounded-xl border border-danger/30 bg-danger-soft/40 p-3">
      <Field label="Motivo de la anulación">
        <Input value={reason} onChange={(e) => setReason(e.target.value)} placeholder="Se armó con oro equivocado" autoFocus />
      </Field>
      <ErrorNote error={cancel.error} />
      <div className="flex gap-2">
        <Button variant="danger" busy={cancel.isPending} disabled={!reason.trim()} onClick={() => cancel.mutate()}>
          Anular y devolver a la bóveda
        </Button>
        <Button variant="ghost" onClick={() => setOpen(false)}>
          Cancelar
        </Button>
      </div>
    </div>
  )
}

/** Where the gold of the lot came from: each purchase, its seller and what it contributed. */
function Traceability({ lot }: { lot: Lot }) {
  const rates = useRates()
  const purchaseIds = useMemo(() => [...new Set((lot.inputs ?? []).map((i) => i.purchaseId ?? ''))].filter(Boolean), [lot.inputs])
  const receipts = useQueries({
    queries: purchaseIds.map((id) => ({
      queryKey: ['receipt', id],
      queryFn: () => api<Receipt>('GET', `/api/purchases/${id}/receipt`),
      staleTime: Infinity,
    })),
  })
  const byPurchase = new Map(purchaseIds.map((id, i) => [id, receipts[i]?.data]))
  // A purity between karats (an assay, 970) is shown as its number, not as the nearest karat.
  const code = (karatId?: string, purity?: number) => {
    const rate = rates.data?.find((r) => r.karatId === karatId)
    if (purity != null && rate?.purityThousandths !== purity) return String(purity)
    return rate?.code ?? '—'
  }
  return (
    <div className="overflow-x-auto rounded-xl border border-line">
      <table className="w-full text-sm whitespace-nowrap">
        <thead className="text-left text-xs uppercase tracking-wide text-ink-3 bg-surface-2">
          <tr>
            <th className="px-3 py-2 font-semibold">Comprobante</th>
            <th className="px-3 py-2 font-semibold">Vendedor</th>
            <th className="px-3 py-2 font-semibold">Ley</th>
            <th className="px-3 py-2 font-semibold text-right">Neto</th>
            <th className="px-3 py-2 font-semibold text-right">Fino</th>
            <th className="px-3 py-2 font-semibold text-right">Costo</th>
          </tr>
        </thead>
        <tbody className="divide-y divide-line">
          {(lot.inputs ?? []).map((i) => {
            const r = byPurchase.get(i.purchaseId ?? '')
            return (
              <tr key={i.purchaseLineId}>
                <td className="px-3 py-2">
                  <div className="num font-semibold">{r?.purchase?.number ?? '…'}</div>
                  <div className="text-xs text-ink-3">{r?.purchase?.createdAt ? dateTime(r.purchase.createdAt) : ''}</div>
                </td>
                <td className="px-3 py-2">
                  <div>{r?.seller?.name ?? '…'}</div>
                  <div className="text-xs text-ink-3">{r?.seller ? `${r.seller.documentType} ${r.seller.documentNumber}` : ''}</div>
                </td>
                <td className="px-3 py-2 font-bold">{code(i.karatId, i.purityThousandths)}</td>
                <td className="num px-3 py-2 text-right">{grams(i.netGrams)}</td>
                <td className="num px-3 py-2 text-right text-gold-ink">{grams(i.fineGrams)}</td>
                <td className="num px-3 py-2 text-right">{money(i.cost)}</td>
              </tr>
            )
          })}
        </tbody>
      </table>
    </div>
  )
}

function Progress({ status }: { status: Status }) {
  if (status === 'CANCELLED') return <Badge>Anulado</Badge>
  const at = STEPS.findIndex((s) => s.status === status)
  return (
    <ol className="flex items-center gap-1 text-xs font-semibold" aria-label="Avance del lote">
      {STEPS.map((s, i) => (
        <li key={s.status} className="flex items-center gap-1" aria-current={i === at ? 'step' : undefined}>
          <span className={cx('rounded-full px-2 py-0.5', i < at ? 'bg-emerald-soft text-emerald-ink' : i === at ? 'bg-gold text-white' : 'bg-surface-2 text-ink-3')}>{s.label}</span>
          {i < STEPS.length - 1 && <span className="text-ink-3">›</span>}
        </li>
      ))}
    </ol>
  )
}

function LotDetail({ lot }: { lot: Lot }) {
  const status = lot.status ?? 'IN_CRUCIBLE'
  const { isOwner } = useSession()
  return (
    <div className="grid gap-5 border-t border-line bg-surface-2/40 px-5 py-5 2xl:grid-cols-[minmax(0,1.4fr)_minmax(0,1fr)]">
      <div className="flex flex-col gap-4 min-w-0">
        <Progress status={status} />
        <div className="grid grid-cols-2 gap-3 sm:grid-cols-4 text-sm">
          <div>
            <div className="text-xs text-ink-3">Entró</div>
            <div className="num font-semibold">{grams(lot.inputGrams)}</div>
          </div>
          <div>
            <div className="text-xs text-ink-3">Grano</div>
            <div className="num font-semibold">{grams(lot.grainGrams)}</div>
          </div>
          <div>
            <div className="text-xs text-ink-3">Merma</div>
            <div className="num font-semibold">
              {lot.lossPercent != null ? <Badge tone={lot.lossAboveTolerance ? 'danger' : 'ok'}>{number(lot.lossPercent)} %</Badge> : '—'}
            </div>
          </div>
          <div>
            <div className="text-xs text-ink-3">{lot.assayedThousandths ? `Fino (ensayo ${lot.assayedThousandths})` : 'Fino estimado'}</div>
            <div className="num font-semibold text-gold-ink">{grams(lot.fineGrams)}</div>
          </div>
        </div>
        <div>
          <div className="mb-2 text-xs font-semibold uppercase tracking-wide text-ink-3">De dónde salió el oro</div>
          <Traceability lot={lot} />
        </div>
        {lot.notes && <div className="text-sm text-ink-2">Nota: {lot.notes}</div>}
        {lot.cancellation && (
          <div className="text-sm text-ink-2">
            Anulado {dateTime(lot.cancellation.at)}: {lot.cancellation.reason}
          </div>
        )}
      </div>
      <div className="flex flex-col gap-4">
        {status === 'IN_CRUCIBLE' && (
          <>
            <GrainForm lot={lot} />
            <CancelLot lot={lot} />
          </>
        )}
        {status === 'SMELTED' && (
          <>
            {isOwner && <GrainForm lot={lot} correcting />}
            <AssayForm lot={lot} />
            <SellForm lot={lot} />
          </>
        )}
        {status === 'ASSAYED' && <SellForm lot={lot} />}
        {status === 'SOLD' && lot.sale && (
          <div className="flex flex-col gap-2 text-sm">
            <div className="font-bold flex items-center gap-2">
              <IconTruckDelivery size={18} className="text-emerald-ink" /> Venta
            </div>
            <div>
              {lot.sale.buyer}
              {lot.sale.buyerTaxId ? ` · NIT ${lot.sale.buyerTaxId}` : ''}
            </div>
            <div className="text-ink-2">{dateTime(lot.sale.soldAt)}</div>
            <div className="num">
              {grams(lot.sale.fineGramsSettled)} × {money(lot.sale.pricePerFineGram)} − {money(lot.sale.deductions)}
            </div>
            <div className="grid grid-cols-2 gap-3 rounded-xl bg-nav p-4 text-white">
              <div>
                <div className="text-[11px] uppercase tracking-wide text-nav-ink-2">Recibido</div>
                <div className="num text-xl font-semibold text-gold">{money(lot.sale.amountReceived)}</div>
              </div>
              <div>
                <div className="text-[11px] uppercase tracking-wide text-nav-ink-2">Ganancia</div>
                <div className="num text-xl font-semibold">{money(lot.profit)}</div>
              </div>
            </div>
          </div>
        )}
      </div>
    </div>
  )
}

export default function SmeltingPage() {
  const { branchId, branchName } = useSession()
  const lots = useQuery({ queryKey: ['lots', branchId], queryFn: () => api<Lot[]>('GET', '/api/smelting/lots', { query: { branchId, limit: 30 } }) })
  // ?lote=<id> (from the dashboard alert) opens that lot and brings it into view.
  const [params] = useSearchParams()
  const linked = params.get('lote')
  const [openId, setOpenId] = useState<string | null>(linked)
  const list = lots.data ?? []
  useEffect(() => {
    if (!linked || !lots.data) return
    setOpenId(linked)
    document.getElementById(`lote-${linked}`)?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  }, [linked, lots.data])
  const inCrucible = list.filter((l) => l.status === 'IN_CRUCIBLE' || l.status === 'SMELTED' || l.status === 'ASSAYED')
  const sold = list.filter((l) => l.status === 'SOLD')
  const profit = sold.reduce((s, l) => s + (l.profit ?? 0), 0)

  return (
    <div className="mx-auto max-w-[1180px] flex flex-col gap-5">
      <PageHeader title="Fundición" subtitle={branchName} />
      <div className="grid gap-3 sm:grid-cols-3">
        <Stat
          label="Lotes sin vender"
          value={inCrucible.length}
          hint={`${[
            [inCrucible.filter((l) => l.status === 'IN_CRUCIBLE').length, 'en crisol'],
            [inCrucible.filter((l) => l.status === 'SMELTED').length, 'fundidos'],
            [inCrucible.filter((l) => l.status === 'ASSAYED').length, 'ensayados'],
          ]
            .filter(([n]) => n)
            .map(([n, what]) => `${n} ${what}`)
            .join(' · ')}${inCrucible.length ? ' · ' : ''}${grams(inCrucible.reduce((s, l) => s + (l.inputGrams ?? 0), 0))}`}
        />
        <Stat label="Lotes vendidos" value={sold.length} />
        <Stat label="Ganancia de lo vendido" value={money(profit)} tone="gold" />
      </div>
      <BuildLot branchId={branchId} />
      <Card>
        <CardHeader title="Lotes" />
        <ErrorNote error={lots.error} />
        {lots.isLoading ? (
          <Loading />
        ) : list.length ? (
          <div className="border-t border-line divide-y divide-line">
            {list.map((lot) => {
              const status = lot.status ?? 'IN_CRUCIBLE'
              const open = openId === lot.id
              return (
                <div key={lot.id} id={`lote-${lot.id}`} className="scroll-mt-14">
                  <button
                    onClick={() => setOpenId(open ? null : (lot.id ?? null))}
                    aria-expanded={open}
                    aria-label={`Lote ${lot.number}, ${STATUS[status].label}`}
                    className="flex w-full flex-wrap items-center gap-3 px-5 py-3 text-left hover:bg-surface-2/60"
                  >
                    {open ? <IconChevronDown size={18} className="text-ink-3" /> : <IconChevronRight size={18} className="text-ink-3" />}
                    <div className="min-w-32">
                      <div className="num font-bold">{lot.number}</div>
                      <div className="text-xs text-ink-3">{dateTime(lot.createdAt)}</div>
                    </div>
                    <Badge tone={STATUS[status].tone}>{STATUS[status].label}</Badge>
                    <div className="ml-auto flex flex-wrap gap-x-6 gap-y-1 text-sm">
                      <span className="num">{grams(lot.inputGrams)}</span>
                      <span className="num text-ink-2">{money(lot.cost)}</span>
                      {lot.lossPercent != null && <span className={cx('num', lot.lossAboveTolerance ? 'text-danger' : 'text-ink-2')}>merma {number(lot.lossPercent)} %</span>}
                      {lot.profit != null && <span className="num font-semibold text-gold-ink">+{money(lot.profit)}</span>}
                    </div>
                  </button>
                  {open && <LotDetail lot={lot} />}
                </div>
              )
            })}
          </div>
        ) : (
          <Empty icon={<IconFlame size={20} />} title="Todavía no hay lotes">
            Marca arriba el oro de la bóveda que vas a fundir y pulsa «Enviar al crisol».
          </Empty>
        )}
      </Card>
    </div>
  )
}
