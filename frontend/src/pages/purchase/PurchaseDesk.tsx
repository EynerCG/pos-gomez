// Buying gold: several purchases open in tabs (one seller waits while another one's gold is weighed), a
// large weight field in grams, castellanos or tomines, and the amount to pay always in sight.
import { useEffect, useMemo, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { IconAlertTriangle, IconCash, IconCashRegister, IconCircleCheckFilled, IconLock, IconMapPin, IconPlus, IconScale, IconTrash, IconUserSearch, IconX } from '@tabler/icons-react'
import { api } from '../../api/client'
import { useCurrentShift, useRates, useSettings } from '../../api/queries'
import type { CurrentRate, DocumentType, GoldType, Purchase, PurchaseBody, Seller, WeightUnit } from '../../api/types'
import { useSession } from '../../app/session'
import { useToast } from '../../app/toast'
import { GOLD_TYPE_LABEL, grams, money, number, UNIT_LABEL, UNIT_NAME } from '../../lib/format'
import { Badge, Button, Card, cx, Empty, ErrorNote, Field, Input, Loading, Segmented, Select } from '../../ui/kit'
import ReceiptCard from './ReceiptCard'
import { calcLine, lineKarat, loadDrafts, newDraft, newLine, roundTotal, saveDrafts, type LineDraft, type PurchaseDraft } from './draft'

const UNITS: WeightUnit[] = ['GRAM', 'CASTELLANO', 'TOMIN', 'REAL', 'GRAIN']
const GOLD_TYPES: GoldType[] = ['LOOSE', 'SMELTED']
const DOCUMENTS: { value: DocumentType; label: string }[] = [
  { value: 'CC', label: 'Cédula' },
  { value: 'CE', label: 'Cédula de extranjería' },
  { value: 'PPT', label: 'PPT' },
  { value: 'PASSPORT', label: 'Pasaporte' },
  { value: 'NIT', label: 'NIT' },
]

function LineEditor({
  line,
  index,
  rates,
  onChange,
  onRemove,
  canRemove,
  autoFocus,
}: {
  line: LineDraft
  index: number
  rates: CurrentRate[]
  onChange: (patch: Partial<LineDraft>) => void
  onRemove: () => void
  canRemove: boolean
  autoFocus: boolean
}) {
  const { data: settings } = useSettings()
  const calc = calcLine(line, rates, settings)
  const k = lineKarat(line, rates)
  const rate = rates.find((r) => r.karatId === k.karatId)
  const breakdown = useMemo(() => {
    if (calc.netGrams == null || calc.netGrams <= 0) return null
    const castellano = settings?.weights?.castellanoGrams ?? 4.6
    const tomin = settings?.weights?.tominGrams ?? 0.575
    const c = Math.floor(calc.netGrams / castellano + 1e-9)
    const rest = calc.netGrams - c * castellano
    const t = Math.floor(rest / tomin + 1e-9)
    const g = rest - t * tomin
    const units = [c ? `${c} castellano${c > 1 ? 's' : ''}` : '', t ? (t > 1 ? `${t} tomines` : '1 tomín') : ''].filter(Boolean).join(' ')
    const grams = g >= 0.0005 ? `${number(g, 3)} g` : ''
    return [units, grams].filter(Boolean).join(' + ')
  }, [calc.netGrams, settings])

  return (
    <div className="rounded-2xl border border-line bg-surface p-4">
      <div className="flex flex-wrap items-center justify-between gap-2 mb-2">
        <div className="flex items-center gap-2">
          <span className="grid place-items-center size-7 rounded-lg bg-emerald-soft text-emerald-ink text-sm font-bold">{index + 1}</span>
          <span className="text-xs font-semibold uppercase tracking-wide text-ink-3">Pureza</span>
        </div>
        <div className="flex items-center gap-1">
          <Segmented label="Tipo de oro" value={line.goldType} onChange={(goldType) => onChange({ goldType })} options={GOLD_TYPES.map((g) => ({ value: g, label: GOLD_TYPE_LABEL[g] }))} />
          {canRemove && (
            <Button variant="ghost" className="h-8 px-2" onClick={onRemove} aria-label="Quitar línea">
              <IconTrash size={17} />
            </Button>
          )}
        </div>
      </div>
      <div className="flex flex-wrap items-stretch gap-2 mb-3">
        {rates.map((r) => {
          const on = !k.custom && k.karatId === r.karatId
          return (
            <button
              key={r.karatId}
              type="button"
              title={r.code}
              onClick={() => onChange({ karatId: r.karatId!, purity: '', price: '' })}
              className={cx(
                'rounded-xl border px-3.5 py-1.5 text-left transition',
                on ? 'border-primary bg-primary text-on-primary' : 'border-line-strong bg-surface hover:border-gold',
              )}
            >
              <div className="num text-sm font-bold">{r.purityThousandths}</div>
              <div className={cx('num text-xs', on ? 'opacity-85' : 'text-ink-2')}>
                {r.rate ? money(r.rate.pricePerGram?.rounded) : 'sin base'}
              </div>
            </button>
          )
        })}
        <label
          className={cx(
            'flex flex-col justify-center rounded-xl border px-3.5 py-1.5 transition focus-within:border-gold',
            k.invalid ? 'border-danger' : k.custom ? 'border-primary ring-2 ring-primary/20' : 'border-dashed border-line-strong',
          )}
        >
          <input
            inputMode="decimal"
            placeholder="Otra pureza"
            value={line.purity}
            onChange={(e) => onChange({ purity: e.target.value, price: '' })}
            className="num w-24 bg-transparent text-sm font-bold text-ink outline-none placeholder:font-normal placeholder:text-ink-3"
            aria-label="Otra pureza"
          />
          <span className="num text-xs text-ink-2">{k.custom && !k.invalid && calc.ratePrice != null ? money(calc.ratePrice) : ' '}</span>
        </label>
      </div>

      <div className="@container">
      <div className="grid gap-4 @xl:grid-cols-[minmax(0,1.4fr)_minmax(0,1fr)]">
        <div>
          <div className="mb-2 flex flex-wrap items-center justify-between gap-2">
            <span className="text-xs font-semibold uppercase tracking-wide text-ink-3">Peso bruto</span>
            <Segmented label="Unidad" value={line.unit} onChange={(unit) => onChange({ unit })} options={UNITS.map((u) => ({ value: u, label: UNIT_NAME[u] }))} />
          </div>
          <div className="flex items-baseline gap-2 rounded-2xl border-2 border-gold/70 bg-surface-2 px-4 focus-within:border-gold focus-within:ring-4 focus-within:ring-gold/15">
            <input
              autoFocus={autoFocus}
              inputMode="decimal"
              placeholder="0,000"
              value={line.weight}
              onChange={(e) => onChange({ weight: e.target.value })}
              className="num w-full bg-transparent py-1.5 text-3xl font-semibold text-ink outline-none focus-visible:outline-none placeholder:text-ink-3/50"
              aria-label="Peso bruto"
            />
            <span className="text-ink-2 font-semibold">{UNIT_LABEL[line.unit]}</span>
          </div>
          {calc.error && <div className="mt-2 text-sm text-danger">{calc.error}</div>}
        </div>
        <div className="grid grid-cols-2 gap-3 content-start">
          <Field label={`Descuento (${UNIT_LABEL[line.unit]})`}>
            <Input inputMode="decimal" placeholder="0,000" value={line.deduction} onChange={(e) => onChange({ deduction: e.target.value })} className="num" />
          </Field>
          <Field label="Precio por gramo" hint={!rate?.rate ? 'Sin base' : line.price.trim() ? `Base ${money(calc.ratePrice)}` : undefined}>
            <Input inputMode="decimal" placeholder={calc.ratePrice != null ? money(calc.ratePrice) : ''} value={line.price} onChange={(e) => onChange({ price: e.target.value })} className="num" />
          </Field>
          <div className="col-span-2">
            <Field label="Descripción">
              <Input placeholder="Opcional" value={line.description} onChange={(e) => onChange({ description: e.target.value })} />
            </Field>
          </div>
        </div>
      </div>
      </div>

      <div className="mt-3 grid grid-cols-3 divide-x divide-line rounded-xl bg-surface-2 px-1 py-2">
        <div className="px-4" title={breakdown ?? undefined}>
          <div className="text-xs text-ink-2">Peso neto</div>
          <div className="num font-bold">{calc.netGrams != null && calc.netGrams > 0 ? grams(calc.netGrams) : '—'}</div>
        </div>
        <div className="px-4">
          <div className="text-xs text-ink-2">Oro fino</div>
          <div className="num font-bold text-gold-ink">{calc.fineGrams != null && calc.fineGrams > 0 ? grams(calc.fineGrams) : '—'}</div>
        </div>
        <div className="px-4">
          <div className="text-xs text-ink-2">Subtotal</div>
          <div className="num font-bold">{calc.value != null ? money(calc.value) : '—'}</div>
        </div>
      </div>
    </div>
  )
}

/** Colombian mobile: 10 digits starting with 3 (spaces and dashes allowed). Empty is fine: the phone is optional. */
function phoneProblem(phone: string) {
  const digits = phone.replace(/[\s-]/g, '')
  if (!digits) return null
  return /^3\d{9}$/.test(digits) ? null : 'Debe tener 10 dígitos y empezar por 3.'
}

/** "maria  PEREZ" → "Maria Perez", keeping short connectors in lower case ("de", "del", "la"). */
function properName(name: string) {
  return name
    .trim()
    .replace(/\s+/g, ' ')
    .toLowerCase()
    .split(' ')
    .map((w, i) => (i > 0 && ['de', 'del', 'la', 'las', 'los', 'y'].includes(w) ? w : w.charAt(0).toUpperCase() + w.slice(1)))
    .join(' ')
}

function SellerPanel({ draft, update, tried }: { draft: PurchaseDraft; update: (patch: Partial<PurchaseDraft['seller']>) => void; tried: boolean }) {
  const [looking, setLooking] = useState(false)
  const [found, setFound] = useState<'yes' | 'no' | null>(draft.seller.sellerId ? 'yes' : null)
  const s = draft.seller

  async function lookUp() {
    if (s.documentNumber.trim().length < 4) return
    setLooking(true)
    try {
      const seller = await api<Seller | null>('GET', '/api/sellers', {
        query: { documentType: s.documentType, documentNumber: s.documentNumber.trim() },
        missingIsNull: true,
      })
      if (seller) {
        update({ sellerId: seller.id, name: seller.name ?? '', phone: seller.phone ?? '', dataConsent: true })
        setFound('yes')
      } else {
        update({ sellerId: undefined })
        setFound('no')
      }
    } catch {
      setFound(null)
    } finally {
      setLooking(false)
    }
  }

  return (
    <Card className="@container p-4">
      <div className="flex items-center justify-between mb-2">
        <h2 className="font-bold flex items-center gap-2">
          <IconUserSearch size={19} className="text-emerald-ink" /> Vendedor
        </h2>
        {found === 'yes' && (
          <Badge tone="emerald">
            <IconCircleCheckFilled size={15} className="-ml-0.5 mr-1 inline align-[-3px] text-ok" />
            Vendedor encontrado
          </Badge>
        )}
        {found === 'no' && <Badge tone="gold">Vendedor nuevo</Badge>}
      </div>
      <div className="grid gap-3 @3xl:grid-cols-[minmax(0,0.85fr)_minmax(0,1.15fr)]">
      <div className="grid gap-3 sm:grid-cols-[150px_minmax(0,1fr)]">
        <Field label="Documento">
          <Select value={s.documentType} onChange={(e) => update({ documentType: e.target.value as DocumentType, sellerId: undefined })}>
            {DOCUMENTS.map((d) => (
              <option key={d.value} value={d.value}>
                {d.label}
              </option>
            ))}
          </Select>
        </Field>
        <Field label="Número" hint={looking ? 'Buscando…' : undefined}>
          <Input
            inputMode="numeric"
            value={s.documentNumber}
            onChange={(e) => {
              update({ documentNumber: e.target.value, sellerId: undefined })
              setFound(null)
            }}
            onBlur={lookUp}
            onKeyDown={(e) => e.key === 'Enter' && lookUp()}
            className="num"
          />
        </Field>
      </div>
      <div className="grid gap-3 sm:grid-cols-[minmax(0,1fr)_170px]">
        <Field label="Nombre completo">
          <Input value={s.name} onChange={(e) => update({ name: e.target.value })} onBlur={() => s.name.trim() && update({ name: properName(s.name) })} disabled={!!s.sellerId} />
        </Field>
        <Field label="Celular" error={!s.sellerId && (tried || s.phone.replace(/\D/g, '').length >= 10) ? phoneProblem(s.phone) : null}>
          <Input inputMode="tel" value={s.phone} onChange={(e) => update({ phone: e.target.value })} className="num" disabled={!!s.sellerId} />
        </Field>
      </div>
      </div>
      {!s.sellerId && (
        <label className="mt-3 flex items-start gap-2.5 text-sm text-ink-2">
          <input type="checkbox" checked={s.dataConsent} onChange={(e) => update({ dataConsent: e.target.checked })} className="mt-0.5 size-4 accent-[var(--c-primary)]" />
          El vendedor autoriza el tratamiento de sus datos personales (Ley 1581 de 2012).
        </label>
      )}
      {!s.sellerId && tried && !s.dataConsent && <p className="mt-1.5 text-sm font-semibold text-danger">Marca la autorización para poder pagar.</p>}
    </Card>
  )
}

function Summary({ draft, rates, onPay, paying, cash }: { draft: PurchaseDraft; rates: CurrentRate[]; onPay: () => void; paying: boolean; cash: number }) {
  const { data: settings } = useSettings()
  const calcs = draft.lines.map((l) => ({ line: l, calc: calcLine(l, rates, settings) }))
  const ready = calcs.filter((c) => c.calc.value != null)
  const net = ready.reduce((sum, c) => sum + (c.calc.netGrams ?? 0), 0)
  const fine = ready.reduce((sum, c) => sum + (c.calc.fineGrams ?? 0), 0)
  const exact = ready.reduce((sum, c) => sum + (c.calc.value ?? 0), 0)
  const total = roundTotal(exact, settings)
  const missing = total - cash

  return (
    <div className="lg:sticky lg:top-0 flex flex-col gap-4">
      <Card className="p-4">
        <h2 className="mb-2 text-lg font-bold">Liquidación</h2>
        <div className="flex flex-col gap-2 text-sm">
          {calcs.map(({ line, calc }, i) => (
            <div key={line.key} className="flex justify-between gap-3">
              <span>
                {i + 1}. {calc.purity ?? '—'} · {calc.netGrams != null && calc.netGrams > 0 ? grams(calc.netGrams) : 'sin peso'}
              </span>
              <span className="num">{money(calc.value)}</span>
            </div>
          ))}
        </div>
        <div className="my-3 border-t border-line" />
        <div className="grid grid-cols-2 divide-x divide-line text-sm">
          <div className="pr-4">
            <div className="text-ink-2 text-xs">Peso neto</div>
            <div className="num font-bold">{grams(net)}</div>
          </div>
          <div className="pl-4">
            <div className="text-ink-2 text-xs">Oro fino</div>
            <div className="num font-bold text-gold-ink">{grams(fine)}</div>
          </div>
        </div>
        <div className="mt-3 rounded-xl bg-nav px-4 py-3 text-nav-ink">
          <div className="text-xs uppercase tracking-wide text-nav-ink-2 font-semibold">Total de la compra</div>
          <div className="num mt-1 text-[28px] font-semibold leading-none text-white">{money(total)}</div>
          {Math.abs(total - exact) >= 0.5 && <div className="num mt-1.5 text-xs text-nav-ink-2">Exacto {money(exact)}</div>}
        </div>
      </Card>

      <Card className="p-4">
        <h2 className="mb-2 flex items-center gap-2 text-lg font-bold">
          <IconCash size={20} className="text-emerald-ink" /> Caja del turno
        </h2>
        <div className="flex flex-col gap-1.5 text-sm">
          <div className="flex justify-between gap-3">
            <span>Disponible actualmente</span>
            <span className="num font-bold">{money(cash)}</span>
          </div>
          <div className="flex justify-between gap-3">
            <span>Esta compra</span>
            <span className="num">− {money(total)}</span>
          </div>
        </div>
        <div className="my-3 border-t border-line" />
        {missing > 0 ? (
          <>
            <div className="flex justify-between gap-3 font-bold text-danger">
              <span>Faltante para pagar</span>
              <span className="num text-lg">{money(missing)}</span>
            </div>
            <div className="mt-2 flex items-start gap-2 rounded-lg bg-warn-soft px-3 py-2 text-sm text-warn" role="alert">
              <IconAlertTriangle size={18} className="mt-px shrink-0" />
              No hay efectivo suficiente para completar la compra.
            </div>
            <Link to="/turno" className="mt-3 flex h-11 w-full items-center justify-center rounded-lg bg-primary text-base font-semibold text-on-primary hover:bg-primary-hover">
              Ir a Turno y caja
            </Link>
            <p className="mt-1 text-center text-xs text-ink-2">Registra una entrada de efectivo para continuar.</p>
            <Button variant="secondary" className="mt-3 h-11 w-full text-base" disabled>
              <IconLock size={17} /> Pagar y registrar
            </Button>
            <p className="mt-1 text-center text-xs text-ink-2">Se habilitará cuando la caja tenga saldo suficiente.</p>
          </>
        ) : (
          <>
            <div className="flex justify-between gap-3 font-bold">
              <span>Queda en caja</span>
              <span className="num text-lg">{money(-missing)}</span>
            </div>
            <Button variant="gold" className="mt-3 h-11 w-full text-base" busy={paying} onClick={onPay} disabled={!ready.length} title="Atajo: Ctrl + Enter">
              Pagar y registrar
            </Button>
          </>
        )}
      </Card>
    </div>
  )
}

export default function PurchaseDesk() {
  const { branchId, branchName } = useSession()
  const rates = useRates()
  const settings = useSettings()
  const shift = useCurrentShift(branchId)
  const queries = useQueryClient()
  const notify = useToast()
  const [drafts, setDrafts] = useState<PurchaseDraft[]>(loadDrafts)
  const [activeId, setActiveId] = useState(() => drafts[0].id)
  const [focusLine, setFocusLine] = useState<string | null>(null)
  const draft = drafts.find((d) => d.id === activeId) ?? drafts[0]
  const activeRates = useMemo(() => (rates.data ?? []).filter((r) => r.rate), [rates.data])
  const defaultKarat = activeRates[0]?.karatId ?? ''

  useEffect(() => saveDrafts(drafts), [drafts])
  // First load: lines without a karat get the first one with a rate.
  useEffect(() => {
    if (!defaultKarat) return
    setDrafts((list) => list.map((d) => ({ ...d, lines: d.lines.map((l) => (l.karatId ? l : { ...l, karatId: defaultKarat })) })))
  }, [defaultKarat])

  const change = (patch: (d: PurchaseDraft) => PurchaseDraft) => setDrafts((list) => list.map((d) => (d.id === draft.id ? patch(d) : d)))

  function addLine() {
    const line = newLine(defaultKarat, draft.lines.at(-1)?.unit)
    change((d) => ({ ...d, lines: [...d.lines, line] }))
    setFocusLine(line.key)
  }

  function openTab() {
    const d = newDraft(defaultKarat)
    setDrafts((list) => [...list, d])
    setActiveId(d.id)
  }

  function closeTab(id: string) {
    setDrafts((list) => {
      const rest = list.filter((d) => d.id !== id)
      const next = rest.length ? rest : [newDraft(defaultKarat)]
      if (id === activeId) setActiveId(next[Math.max(0, list.findIndex((d) => d.id === id) - 1)]?.id ?? next[0].id)
      return next
    })
  }

  const pay = useMutation({
    mutationFn: () => {
      const s = draft.seller
      const body: PurchaseBody = {
        idempotencyKey: draft.id,
        branchId,
        seller: s.sellerId
          ? { sellerId: s.sellerId }
          : { documentType: s.documentType, documentNumber: s.documentNumber.trim(), name: properName(s.name), phone: s.phone.replace(/[\s-]/g, '') || undefined, dataConsent: s.dataConsent },
        lines: draft.lines
          .filter((l) => l.weight.trim())
          .map((l) => ({
            ...(() => {
              const k = lineKarat(l, rates.data)
              return { karatId: k.karatId, purityThousandths: k.custom && k.purity != null ? k.purity : undefined }
            })(),
            goldType: l.goldType,
            weightUnit: l.unit,
            grossWeight: Number(l.weight.replace(',', '.')),
            deductionWeight: l.deduction.trim() ? Number(l.deduction.replace(',', '.')) : undefined,
            pricePerGram: l.price.trim() ? Number(l.price.replace(',', '.')) : undefined,
            pieces: undefined,
            description: l.description.trim() || undefined,
          })),
      }
      return api<Purchase>('POST', '/api/purchases', { body })
    },
    onSuccess: (purchase) => {
      change((d) => ({ ...d, purchaseId: purchase.id }))
      notify(`Compra ${purchase.number} registrada`)
      queries.invalidateQueries({ queryKey: ['shift'] })
      queries.invalidateQueries({ queryKey: ['dashboard'] })
      queries.invalidateQueries({ queryKey: ['vault'] })
    },
  })

  // After a payment attempt the seller panel shows what is missing next to each field.
  const [tried, setTried] = useState(false)
  useEffect(() => setTried(false), [draft.id])
  const payRef = useRef(() => pay.mutate())
  payRef.current = () => {
    if (draft.purchaseId || pay.isPending) return
    const s = draft.seller
    if (!s.sellerId && (!s.dataConsent || phoneProblem(s.phone))) {
      setTried(true)
      return
    }
    pay.mutate()
  }
  const addRef = useRef(addLine)
  addRef.current = addLine
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'F2') {
        e.preventDefault()
        addRef.current()
      }
      if (e.key === 'Enter' && (e.ctrlKey || e.metaKey)) {
        e.preventDefault()
        payRef.current()
      }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [])
  useEffect(() => pay.reset(), [activeId]) // eslint-disable-line react-hooks/exhaustive-deps

  if (rates.isLoading || shift.isLoading || settings.isLoading) return <Loading />
  if (rates.error) return <ErrorNote error={rates.error} />

  const tabTitle = (d: PurchaseDraft, i: number) => d.seller.name.trim().split(' ').slice(0, 2).join(' ') || `Compra ${i + 1}`

  return (
    <div className="mx-auto max-w-[1280px]">
      <h1 className="sr-only">Comprar oro</h1>
      <div className="mb-3 flex flex-wrap items-center gap-3">
      <div className="inline-flex max-w-full flex-wrap items-center gap-x-5 gap-y-2 rounded-xl border border-line bg-surface px-4 py-1.5 text-sm">
        {branchName && (
          <span className="flex items-center gap-1.5">
            <IconMapPin size={17} className="text-ink-2" /> {branchName}
          </span>
        )}
        <span className="flex items-center gap-1.5">
          <span className={cx('size-2 rounded-full', shift.data ? 'bg-ok' : 'bg-ink-3')} />
          {shift.data ? 'Turno abierto' : 'Sin turno abierto'}
        </span>
        {shift.data && (
          <>
            <span className="flex items-center gap-2">
              <IconCash size={17} className="text-ink-2" /> Caja disponible
              <span className="num rounded-lg border border-ok/30 bg-ok-soft px-2.5 py-0.5 text-base font-bold text-ok">{money(shift.data.expectedCash)}</span>
            </span>
            <Link to="/turno" className="font-semibold text-emerald-ink underline underline-offset-2 hover:text-primary">
              Ver movimientos
            </Link>
          </>
        )}
      </div>
      {shift.data && activeRates.length > 0 && (
          <div className="flex min-w-0 items-center gap-2 overflow-x-auto">
            {drafts.map((d, i) => (
              <div
                key={d.id}
                className={cx(
                  'group flex items-center gap-2 rounded-xl border px-4 h-9 text-sm font-semibold cursor-pointer whitespace-nowrap',
                  d.id === draft.id ? 'bg-surface border-line text-ink shadow-sm' : 'border-transparent text-ink-2 hover:text-ink',
                )}
                onClick={() => setActiveId(d.id)}
              >
                {d.purchaseId && <span className="size-2 rounded-full bg-ok" />}
                {tabTitle(d, i)}
                <button
                  type="button"
                  aria-label="Cerrar compra"
                  onClick={(e) => {
                    e.stopPropagation()
                    closeTab(d.id)
                  }}
                  className="grid place-items-center size-5 rounded text-ink-3 hover:bg-surface-2 hover:text-ink"
                >
                  <IconX size={14} />
                </button>
              </div>
            ))}
            <button type="button" onClick={openTab} className="grid place-items-center size-9 rounded-lg text-emerald-ink hover:bg-emerald-soft" aria-label="Nueva compra" title="Nueva compra">
              <IconPlus size={18} />
            </button>
          </div>
      )}
      </div>

      {!shift.data ? (
        <Card className="max-w-lg">
          <Empty icon={<IconCashRegister size={24} />} title="Abre el turno para empezar a comprar">
            Las compras se pagan con el efectivo del turno. Ábrelo con la base de caja del día.
            <div className="mt-4">
              <Link to="/turno" className="inline-flex h-10 items-center rounded-lg bg-primary px-4 font-semibold text-on-primary hover:bg-primary-hover">
                Abrir turno
              </Link>
            </div>
          </Empty>
        </Card>
      ) : !activeRates.length ? (
        <Card className="max-w-lg">
          <Empty icon={<IconScale size={24} />} title="No hay base de compra">
            El dueño debe registrar la cotización y aplicar la base antes de comprar.
          </Empty>
        </Card>
      ) : (
        <>
          {draft.purchaseId ? (
            <ReceiptCard purchaseId={draft.purchaseId} onNew={() => closeTab(draft.id)} />
          ) : (
            <div className="grid gap-4 lg:grid-cols-[minmax(0,1fr)_340px] items-start">
              <div className="flex flex-col gap-3">
                <SellerPanel draft={draft} tried={tried} update={(patch) => change((d) => ({ ...d, seller: { ...d.seller, ...patch } }))} />
                {draft.lines.map((line, i) => (
                  <LineEditor
                    key={line.key}
                    line={line}
                    index={i}
                    rates={activeRates}
                    autoFocus={focusLine === line.key}
                    canRemove={draft.lines.length > 1}
                    onRemove={() => change((d) => ({ ...d, lines: d.lines.filter((l) => l.key !== line.key) }))}
                    onChange={(patch) => change((d) => ({ ...d, lines: d.lines.map((l) => (l.key === line.key ? { ...l, ...patch } : l)) }))}
                  />
                ))}
                <button
                  type="button"
                  onClick={addLine}
                  title="Atajo: F2"
                  className="flex h-10 items-center justify-center gap-2 rounded-xl border border-dashed border-gold/60 bg-surface text-sm font-semibold text-ink hover:border-gold hover:bg-gold/5"
                >
                  <IconPlus size={18} /> Agregar otra línea
                </button>
                <ErrorNote error={pay.error} />
              </div>
              <Summary draft={draft} rates={activeRates} onPay={() => payRef.current()} paying={pay.isPending} cash={shift.data?.expectedCash ?? 0} />
            </div>
          )}
        </>
      )}
    </div>
  )
}
