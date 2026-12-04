// Buying gold: several purchases open in tabs (one seller waits while another one's gold is weighed), a
// large weight field in grams, castellanos or tomines, and the amount to pay always in sight.
import { useEffect, useMemo, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { IconAlertTriangle, IconCashRegister, IconCircleCheckFilled, IconCoins, IconLock, IconPlus, IconReceipt, IconScale, IconTrash, IconUserSearch, IconX } from '@tabler/icons-react'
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
    <Card className="@container p-4">
      <div className="mb-3 flex items-center justify-between gap-2">
        <h2 className="flex items-center gap-2 text-lg font-bold">
          <IconCoins size={21} className="text-gold-ink" /> Detalle del oro{index > 0 || canRemove ? ` ${index + 1}` : ''}
        </h2>
        {canRemove && (
          <Button variant="ghost" className="h-8 px-2" onClick={onRemove} aria-label="Quitar línea">
            <IconTrash size={17} />
          </Button>
        )}
      </div>

      <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
        <div className="flex flex-wrap items-center gap-3">
          <label className="flex items-center gap-3">
            <span className="text-sm font-semibold text-ink-2">Ley del oro</span>
            <span className="relative">
              <input
                inputMode="decimal"
                placeholder="750"
                value={line.purity}
                onChange={(e) => onChange({ purity: e.target.value, price: '' })}
                className={cx(
                  'num h-11 w-32 rounded-lg border-2 bg-surface-2 px-3 text-lg font-bold text-ink outline-none placeholder:font-normal placeholder:text-ink-3/60 focus:border-gold focus:ring-4 focus:ring-gold/15',
                  k.invalid ? 'border-danger' : 'border-gold/70',
                )}
                aria-label="Ley del oro"
              />
            </span>
          </label>
          {k.purity != null && !k.invalid && (
            <span className="num text-sm text-ink-2">
              {number((k.purity * 24) / 1000, 1)}K · <b className="text-gold-ink">{calc.ratePrice != null ? `${money(calc.ratePrice)} / g` : 'sin base'}</b>
            </span>
          )}
        </div>
        <Segmented label="Tipo de oro" value={line.goldType} onChange={(goldType) => onChange({ goldType })} options={GOLD_TYPES.map((g) => ({ value: g, label: GOLD_TYPE_LABEL[g] }))} />
      </div>

      <div className="grid gap-3 @2xl:grid-cols-[minmax(0,1.5fr)_130px_minmax(0,1fr)_minmax(0,1fr)] @2xl:items-end">
        <label className="flex flex-col gap-1.5 text-sm">
          <span className="font-semibold text-ink-2">Peso bruto</span>
          <span className="flex items-baseline gap-2 rounded-lg border-2 border-gold/70 bg-surface-2 px-3 focus-within:border-gold focus-within:ring-4 focus-within:ring-gold/15">
            <input
              autoFocus={autoFocus}
              inputMode="decimal"
              placeholder="0,000"
              value={line.weight}
              onChange={(e) => onChange({ weight: e.target.value })}
              className="num h-11 w-full bg-transparent text-2xl font-semibold text-ink outline-none focus-visible:outline-none placeholder:text-ink-3/50"
              aria-label="Peso bruto"
            />
            <span className="font-semibold text-ink-2">{UNIT_LABEL[line.unit]}</span>
          </span>
        </label>
        <Field label="Unidad">
          <Select value={line.unit} onChange={(e) => onChange({ unit: e.target.value as WeightUnit })}>
            {UNITS.map((u) => (
              <option key={u} value={u}>
                {UNIT_NAME[u]}
              </option>
            ))}
          </Select>
        </Field>
        <Field label="Descuento" hint={calc.deductionGrams != null && calc.deductionGrams > 0 ? `${grams(calc.deductionGrams)} menos` : undefined}>
          <span className="relative block">
            <Input inputMode="decimal" placeholder="0" value={line.deduction} onChange={(e) => onChange({ deduction: e.target.value })} className="num w-full pr-8" />
            <span className="pointer-events-none absolute right-3 top-1/2 -translate-y-1/2 text-ink-2">%</span>
          </span>
        </Field>
        <Field label="Precio por gramo" hint={line.price.trim() && calc.ratePrice != null ? `Base ${money(calc.ratePrice)}` : undefined}>
          <Input inputMode="decimal" placeholder={calc.ratePrice != null ? money(calc.ratePrice) : ''} value={line.price} onChange={(e) => onChange({ price: e.target.value })} className="num" />
        </Field>
      </div>
      {calc.error && <div className="mt-2 text-sm text-danger">{calc.error}</div>}

      <div className="mt-3 grid grid-cols-3 divide-x divide-line rounded-xl bg-surface-2 px-1 py-2.5">
        <div className="px-4" title={breakdown ?? undefined}>
          <div className="text-xs text-ink-2">Peso neto</div>
          <div className="num text-lg font-bold">{calc.netGrams != null && calc.netGrams > 0 ? grams(calc.netGrams) : '—'}</div>
        </div>
        <div className="px-4">
          <div className="text-xs text-ink-2">Oro fino</div>
          <div className="num text-lg font-bold text-gold-ink">{calc.fineGrams != null && calc.fineGrams > 0 ? grams(calc.fineGrams) : '—'}</div>
        </div>
        <div className="px-4">
          <div className="text-xs text-ink-2">Subtotal</div>
          <div className="num text-lg font-bold">{calc.value != null ? money(calc.value) : '—'}</div>
        </div>
      </div>
    </Card>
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
        <h2 className="text-lg font-bold flex items-center gap-2">
          <IconUserSearch size={21} className="text-emerald-ink" /> Datos del vendedor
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
        <Field label="Nombre completo" error={!s.sellerId && /\d/.test(s.name) ? 'El nombre solo puede tener letras, sin números.' : null}>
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

function Row({ label, value, strong, tone }: { label: string; value: string; strong?: boolean; tone?: string }) {
  return (
    <div className="flex justify-between gap-3">
      <span className={strong ? 'font-semibold' : 'text-ink-2'}>{label}</span>
      <span className={cx('num', strong && 'font-bold', tone)}>{value}</span>
    </div>
  )
}

function Summary({
  draft,
  rates,
  onPay,
  onSave,
  paying,
  cash,
}: {
  draft: PurchaseDraft
  rates: CurrentRate[]
  onPay: () => void
  onSave: () => void
  paying: boolean
  cash: number
}) {
  const { data: settings } = useSettings()
  const calcs = draft.lines.map((l) => ({ line: l, calc: calcLine(l, rates, settings) }))
  const ready = calcs.filter((c) => c.calc.value != null)
  const sum = (pick: (c: (typeof calcs)[number]) => number | null | undefined) => ready.reduce((total, c) => total + (pick(c) ?? 0), 0)
  const exact = sum((c) => c.calc.value)
  const total = roundTotal(exact, settings)
  const missing = total - cash
  const blocked = !ready.length || calcs.some((c) => c.line.weight.trim() && c.calc.value == null)
  const one = calcs.length === 1 ? calcs[0].calc : null

  return (
    <div className="lg:sticky lg:top-0 flex flex-col gap-3">
      <Card className="p-4">
        <h2 className="mb-3 flex items-center gap-2 text-lg font-bold">
          <IconReceipt size={21} className="text-emerald-ink" /> Liquidación
        </h2>
        <div className="flex flex-col gap-1.5 text-sm">
          {one ? (
            <>
              <Row label="Peso bruto" value={grams(one.grossGrams)} />
              <Row label={`Descuento${one.discountPercent ? ` (${number(one.discountPercent, 2)} %)` : ''}`} value={grams(one.deductionGrams)} />
              <div className="my-1 border-t border-line" />
              <Row label="Peso neto" value={grams(one.netGrams)} strong />
              <Row label="Ley del oro" value={one.purity != null ? String(one.purity) : '—'} strong />
              <Row label="Oro fino" value={grams(one.fineGrams)} strong tone="text-gold-ink" />
              <Row label="Precio por gramo" value={money(one.price)} strong />
            </>
          ) : (
            <>
              {calcs.map(({ line, calc }, i) => (
                <Row key={line.key} label={`${i + 1}. ${calc.purity != null ? `ley ${calc.purity}` : 'sin ley'} · ${calc.netGrams != null && calc.netGrams > 0 ? grams(calc.netGrams) : 'sin peso'}`} value={money(calc.value)} />
              ))}
              <div className="my-1 border-t border-line" />
              <Row label="Peso neto" value={grams(sum((c) => c.calc.netGrams))} strong />
              <Row label="Oro fino" value={grams(sum((c) => c.calc.fineGrams))} strong tone="text-gold-ink" />
            </>
          )}
          <div className="my-1 border-t border-line" />
          <Row label="Subtotal" value={ready.length ? money(exact) : '—'} strong />
        </div>
        <div className="mt-3 flex items-center justify-between gap-3 rounded-xl bg-nav px-4 py-3 text-nav-ink">
          <span className="font-semibold text-white">Total a pagar</span>
          <span className="num text-2xl font-semibold text-white">{ready.length ? money(total) : '—'}</span>
        </div>
      </Card>

      <Card className="p-4">
        <h2 className="mb-3 flex items-center gap-2 text-lg font-bold">
          <IconCashRegister size={21} className="text-emerald-ink" /> Caja del turno
        </h2>
        <div className="flex flex-col gap-1.5 text-sm">
          <Row label="Disponible" value={money(cash)} strong />
          {missing > 0 ? (
            <Row label="Faltante para pagar" value={money(missing)} strong tone="text-danger" />
          ) : (
            <div className="flex justify-between gap-3">
              <span className="font-semibold">Queda en caja</span>
              <span className="num text-lg font-bold">{money(-missing)}</span>
            </div>
          )}
        </div>
        {missing > 0 && (
          <div className="mt-3 flex items-start gap-2 rounded-lg bg-warn-soft px-3 py-2 text-sm text-warn" role="alert">
            <IconAlertTriangle size={18} className="mt-px shrink-0" />
            <span>
              No hay efectivo suficiente.{' '}
              <Link to="/turno" className="font-semibold underline underline-offset-2">
                Registra una entrada en Turno y caja
              </Link>
              .
            </span>
          </div>
        )}
      </Card>

      <div className="grid grid-cols-[auto_minmax(0,1fr)] gap-2">
        <Button className="h-12 px-4" onClick={onSave} title="Deja esta compra guardada y empieza otra">
          Guardar borrador
        </Button>
        <Button
          variant="primary"
          className="h-12 text-base"
          busy={paying}
          onClick={onPay}
          disabled={blocked || missing > 0}
          title={missing > 0 ? 'Se habilita cuando la caja tenga saldo suficiente' : 'Atajo: Ctrl + Enter'}
        >
          {missing > 0 && <IconLock size={17} />}
          Pagar {total > 0 ? money(total) : ''}
        </Button>
      </div>
    </div>
  )
}

export default function PurchaseDesk() {
  const { branchId } = useSession()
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
            deductionPercent: l.deduction.trim() ? Number(l.deduction.replace(',', '.')) : undefined,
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

  if (rates.isLoading || shift.isLoading || settings.isLoading)
    return (
      <Loading
        label="Preparando la compra…"
        onRetry={() => {
          rates.refetch()
          shift.refetch()
          settings.refetch()
        }}
      />
    )
  if (rates.error) return <ErrorNote error={rates.error} />

  const tabTitle = (d: PurchaseDraft, i: number) => d.seller.name.trim().split(' ').slice(0, 2).join(' ') || `Compra ${i + 1}`

  return (
    <div className="mx-auto max-w-[1280px]">
      <h1 className="sr-only">Comprar oro</h1>
      {shift.data && activeRates.length > 0 && drafts.length > 1 && (
        <div className="mb-3 flex min-w-0 items-center gap-2 overflow-x-auto">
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
        </div>
      )}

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
                  className="flex h-11 items-center justify-center gap-2 rounded-xl border border-dashed border-gold/60 bg-surface text-sm font-semibold text-emerald-ink hover:border-gold hover:bg-gold/5"
                >
                  <IconPlus size={18} /> Agregar otra línea
                </button>
                <ErrorNote error={pay.error} />
              </div>
              <Summary draft={draft} rates={activeRates} onPay={() => payRef.current()} onSave={openTab} paying={pay.isPending} cash={shift.data?.expectedCash ?? 0} />
            </div>
          )}
        </>
      )}
    </div>
  )
}
