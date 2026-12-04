// Buying gold: several purchases open in tabs (one seller waits while another one's gold is weighed), a
// large weight field in grams, castellanos or tomines, and the amount to pay always in sight.
import { useEffect, useMemo, useRef, useState, type ReactNode } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { IconAlertTriangle, IconArrowBackUp, IconCashRegister, IconCircleCheckFilled, IconCoins, IconLock, IconPencil, IconPlus, IconReceipt, IconRefresh, IconScale, IconTrash, IconUserSearch, IconX } from '@tabler/icons-react'
import { api } from '../../api/client'
import { useCurrentShift, useRates, useSettings } from '../../api/queries'
import type { CurrentRate, DocumentType, GoldType, Purchase, PurchaseBody, Seller, WeightUnit } from '../../api/types'
import { useSession } from '../../app/session'
import { useToast } from '../../app/toast'
import { dateTime, GOLD_TYPE_LABEL, grams, money, number, UNIT_LABEL, UNIT_NAME } from '../../lib/format'
import { ConfirmDialog, Skeleton } from '../../ui/Drawer'
import { Badge, Button, Card, cx, Empty, ErrorNote, Field, Input, Segmented, Select } from '../../ui/kit'
import { ratesOf, snapshotOf, type BaseSnapshot } from './base'
import { ActiveBaseCard, NewBaseDrawer, PricesDrawer } from './BasePanels'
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
  showTotals,
}: {
  line: LineDraft
  index: number
  rates: CurrentRate[]
  onChange: (patch: Partial<LineDraft>) => void
  onRemove: () => void
  canRemove: boolean
  autoFocus: boolean
  /** With several lines each one shows its own totals; with one, the settlement already does. */
  showTotals: boolean
}) {
  const { data: settings } = useSettings()
  const { isOwner } = useSession()
  const calc = calcLine(line, rates, settings)
  const k = lineKarat(line, rates)
  // Open while the cashier edits, and whenever the line carries a price of its own (also one kept from an earlier base).
  const [open, setEditing] = useState(false)
  const editing = open || line.price.trim() !== ''
  const priceInput = useRef<HTMLInputElement>(null)
  const errorId = (field: string) => `${line.key}-${field}`
  const errorOf = (field: keyof typeof calc.errors) => calc.errors[field] ?? null
  const adjustment = calc.manual && calc.price != null && calc.ratePrice ? ((calc.price - calc.ratePrice) / calc.ratePrice) * 100 : null
  const limit = settings?.maxAdjustment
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
                onChange={(e) => {
                  onChange({ purity: e.target.value, price: '', priceReason: '' })
                  setEditing(false)
                }}
                className={cx(
                  'num h-11 w-32 rounded-lg border-2 bg-surface-2 px-3 text-lg font-bold text-ink outline-none placeholder:font-normal placeholder:text-ink-3/60 focus:border-gold focus:ring-4 focus:ring-gold/15',
                  k.invalid ? 'border-danger' : 'border-gold/70',
                )}
                aria-label="Ley del oro"
                aria-invalid={k.invalid || undefined}
                aria-describedby={errorOf('purity') ? errorId('purity') : undefined}
              />
            </span>
          </label>
          {k.purity != null && !k.invalid && <span className="num text-sm text-ink-2">{number((k.purity * 24) / 1000, 1)}K</span>}
        </div>
        <Segmented label="Tipo de oro" value={line.goldType} onChange={(goldType) => onChange({ goldType })} options={GOLD_TYPES.map((g) => ({ value: g, label: GOLD_TYPE_LABEL[g] }))} />
      </div>
      {errorOf('purity') && (
        <p id={errorId('purity')} className="-mt-1 mb-3 text-sm font-semibold text-danger">
          {errorOf('purity')}
        </p>
      )}

      <div className="grid gap-3 @md:grid-cols-2 @md:items-start @2xl:grid-cols-[minmax(0,1.5fr)_130px_minmax(0,1fr)_minmax(0,1.2fr)]">
        <label className="flex flex-col gap-1.5 text-sm">
          <span className="font-semibold text-ink-2">Peso bruto</span>
          <span
            className={cx(
              'flex items-baseline gap-2 rounded-lg border-2 bg-surface-2 px-3 focus-within:border-gold focus-within:ring-4 focus-within:ring-gold/15',
              errorOf('weight') ? 'border-danger' : 'border-gold/70',
            )}
          >
            <input
              autoFocus={autoFocus}
              inputMode="decimal"
              placeholder="0,000"
              value={line.weight}
              onChange={(e) => onChange({ weight: e.target.value })}
              className="num h-11 w-full bg-transparent text-2xl font-semibold text-ink outline-none focus-visible:outline-none placeholder:text-ink-3/50"
              aria-label="Peso bruto"
              aria-invalid={!!errorOf('weight') || undefined}
              aria-describedby={errorOf('weight') ? errorId('weight') : undefined}
            />
            <span className="font-semibold text-ink-2">{UNIT_LABEL[line.unit]}</span>
          </span>
          {errorOf('weight') && (
            <span id={errorId('weight')} className="text-xs font-semibold text-danger">
              {errorOf('weight')}
            </span>
          )}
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
        <label className="flex flex-col gap-1.5 text-sm">
          <span className="font-semibold text-ink-2">Descuento</span>
          <span className="relative block">
            <Input
              inputMode="decimal"
              placeholder="0"
              value={line.deduction}
              onChange={(e) => onChange({ deduction: e.target.value })}
              className="num h-11 w-full pr-8"
              aria-invalid={!!errorOf('deduction') || undefined}
              aria-describedby={errorId('deduction')}
            />
            <span className="pointer-events-none absolute right-3 top-1/2 -translate-y-1/2 text-ink-2">%</span>
          </span>
          {errorOf('deduction') ? (
            <span id={errorId('deduction')} className="text-xs font-semibold text-danger">
              {errorOf('deduction')}
            </span>
          ) : (
            calc.deductionGrams != null &&
            calc.deductionGrams > 0 && (
              <span id={errorId('deduction')} className="text-xs text-ink-3">
                {grams(calc.deductionGrams)} menos
              </span>
            )
          )}
        </label>
        <div className="flex flex-col gap-1.5 text-sm">
          <span className="flex items-center justify-between gap-2">
            <span id={errorId('price-label')} className="font-semibold text-ink-2">
              Precio por gramo
            </span>
            {calc.ratePrice != null && (calc.manual ? <Badge tone="warn">Precio manual</Badge> : <Badge tone="emerald">Base activa</Badge>)}
          </span>
          {editing ? (
            <Input
              ref={priceInput}
              inputMode="decimal"
              value={line.price}
              onChange={(e) => onChange({ price: e.target.value })}
              className="num h-11"
              aria-labelledby={errorId('price-label')}
              aria-invalid={!!errorOf('price') || undefined}
              aria-describedby={errorId('price')}
            />
          ) : (
            <span className="flex h-11 items-center justify-between rounded-lg border border-line bg-surface-2 pl-3">
              <span className="num text-base font-semibold text-gold-ink" aria-live="polite" aria-labelledby={errorId('price-label')}>
                {calc.ratePrice != null ? money(calc.ratePrice) : k.invalid || k.purity == null ? '—' : 'Sin base'}
              </span>
              {calc.ratePrice != null && (
                <button
                  type="button"
                  aria-label="Cambiar el precio por gramo"
                  title="Cambiar el precio por gramo"
                  onClick={() => {
                    onChange({ price: String(calc.ratePrice) })
                    setEditing(true)
                    setTimeout(() => {
                      priceInput.current?.focus()
                      priceInput.current?.select()
                    }, 0)
                  }}
                  className="grid size-11 place-items-center rounded-lg text-ink-2 hover:bg-surface hover:text-ink"
                >
                  <IconPencil size={18} />
                </button>
              )}
            </span>
          )}
          {(errorOf('price') || (editing && calc.ratePrice != null)) && (
            <span id={errorId('price')} className={errorOf('price') ? 'text-xs font-semibold text-danger' : 'text-xs text-ink-3'}>
              {errorOf('price') ??
                `Base ${money(calc.ratePrice)}${adjustment != null ? ` · ${adjustment > 0 ? '+' : '−'}${number(Math.abs(adjustment), 2)} %` : ''}${!isOwner && limit != null ? ` · sin el dueño hasta ${number(limit, 1)} %` : ''}`}
            </span>
          )}
        </div>
      </div>
      {editing && (
        <div className="mt-3 grid gap-3 @2xl:grid-cols-[minmax(0,1fr)_auto] @2xl:items-start">
          <Field label={calc.manual ? 'Motivo del precio manual (obligatorio)' : 'Motivo del precio manual'} error={errorOf('reason')} hint={!calc.manual ? 'Solo se pide si el precio es distinto al de la base.' : undefined}>
            <Input value={line.priceReason} maxLength={200} onChange={(e) => onChange({ priceReason: e.target.value })} placeholder="Ej.: cliente frecuente, oro de mina con prueba" className="h-11" />
          </Field>
          <Button
            variant="ghost"
            className="h-11 @2xl:mt-6"
            icon={<IconArrowBackUp size={17} />}
            onClick={() => {
              onChange({ price: '', priceReason: '' })
              setEditing(false)
            }}
          >
            Usar el precio de la base
          </Button>
        </div>
      )}

      {showTotals && (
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
      )}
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

function Row({ label, value, strong, tone }: { label: ReactNode; value: string; strong?: boolean; tone?: string }) {
  return (
    <div className="flex items-baseline justify-between gap-3">
      <span className={strong ? 'font-semibold' : 'text-ink-2'}>{label}</span>
      <span className={cx('num whitespace-nowrap', strong && 'font-bold', tone)}>{value}</span>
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
  pending,
}: {
  draft: PurchaseDraft
  rates: CurrentRate[]
  onPay: () => void
  onSave: () => void
  paying: boolean
  cash: number
  /** A newer base is waiting for the cashier to decide: paying waits too. */
  pending: boolean
}) {
  const { data: settings } = useSettings()
  const calcs = draft.lines.map((l) => ({ line: l, calc: calcLine(l, rates, settings) }))
  const ready = calcs.filter((c) => c.calc.value != null)
  const sum = (pick: (c: (typeof calcs)[number]) => number | null | undefined) => ready.reduce((total, c) => total + (pick(c) ?? 0), 0)
  const exact = sum((c) => c.calc.value)
  const total = roundTotal(exact, settings)
  const missing = total - cash
  const reasonMissing = calcs.some((c) => !!c.calc.errors.reason)
  const blocked = pending || reasonMissing || !ready.length || calcs.some((c) => c.line.weight.trim() && c.calc.value == null)
  const why = pending
    ? 'Primero decide si actualizas la compra a la base nueva o conservas los precios'
    : reasonMissing
      ? 'Escribe el motivo del precio manual'
      : missing > 0
        ? 'Se habilita cuando la caja tenga saldo suficiente'
        : 'Atajo: Ctrl + Enter'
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
              {one.discountPercent > 0 && (
                <>
                  <Row label="Peso bruto" value={grams(one.grossGrams)} />
                  <Row label={`Descuento (${number(one.discountPercent, 2)} %)`} value={grams(one.deductionGrams)} />
                </>
              )}
              <Row label="Peso neto" value={grams(one.netGrams)} strong />
              <Row label="Oro fino" value={grams(one.fineGrams)} strong tone="text-gold-ink" />
              <Row
                label={
                  <span className="flex flex-wrap items-center gap-x-2">
                    Precio por gramo
                    {one.price != null && <Badge tone={one.manual ? 'warn' : 'emerald'}>{one.manual ? 'Manual' : 'Base activa'}</Badge>}
                  </span>
                }
                value={one.price != null ? money(one.price) : '—'}
                strong
              />
            </>
          ) : (
            <>
              {calcs.map(({ line, calc }, i) => (
                <Row
                  key={line.key}
                  label={`${i + 1}. ${calc.purity != null ? `ley ${calc.purity}` : 'sin ley'} · ${calc.netGrams != null && calc.netGrams > 0 ? grams(calc.netGrams) : 'sin peso'}${calc.manual ? ' · precio manual' : ''}`}
                  value={calc.value != null ? money(calc.value) : '—'}
                />
              ))}
              <div className="my-1 border-t border-line" />
              <Row label="Peso neto" value={grams(sum((c) => c.calc.netGrams))} strong />
              <Row label="Oro fino" value={grams(sum((c) => c.calc.fineGrams))} strong tone="text-gold-ink" />
            </>
          )}
          <div className="my-1 border-t border-line" />
          <Row label="Subtotal" value={ready.length ? money(exact) : '—'} strong />
        </div>
        <div className="mt-3 flex flex-wrap items-center justify-between gap-x-3 rounded-xl bg-nav px-4 py-3 text-nav-ink">
          <span className="whitespace-nowrap font-semibold text-white">Total a pagar</span>
          <span className="num min-w-0 break-all text-right text-2xl font-semibold text-white" aria-live="polite" aria-atomic="true">
            {ready.length ? money(total) : '—'}
          </span>
        </div>
        <div className="mt-2.5 flex flex-col gap-1 text-sm">
          <Row
            label={
              <span className="flex items-center gap-1.5">
                <IconCashRegister size={16} aria-hidden /> Disponible en caja
              </span>
            }
            value={money(cash)}
          />
          {missing > 0 ? <Row label="Faltante para pagar" value={money(missing)} strong tone="text-danger" /> : <Row label="Queda en caja" value={money(-missing)} strong />}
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
          title={why}
          aria-describedby={pending || reasonMissing ? 'pagar-motivo' : undefined}
        >
          {missing > 0 && <IconLock size={17} />}
          Pagar {total > 0 ? money(total) : ''}
        </Button>
      </div>
      {(pending || reasonMissing) && (
        <p id="pagar-motivo" className="text-center text-xs text-ink-2">
          {why}.
        </p>
      )}
    </div>
  )
}

function DeskSkeleton() {
  return (
    <div className="mx-auto flex max-w-[1280px] flex-col gap-4" aria-busy="true" aria-label="Preparando la compra">
      <span className="sr-only" role="status">
        Preparando la compra…
      </span>
      <Skeleton className="h-16 w-full rounded-2xl" />
      <div className="grid items-start gap-4 lg:grid-cols-[minmax(0,1fr)_340px]">
        <div className="flex flex-col gap-3">
          <Skeleton className="h-40 w-full rounded-2xl" />
          <Skeleton className="h-64 w-full rounded-2xl" />
        </div>
        <Skeleton className="h-96 w-full rounded-2xl" />
      </div>
    </div>
  )
}

function QueryProblem({ what, error, onRetry }: { what: string; error: unknown; onRetry: () => void }) {
  return (
    <Card className="max-w-lg">
      <div className="flex flex-col gap-3 p-5">
        <p className="font-bold text-ink">No se pudo cargar {what}.</p>
        <ErrorNote error={error} />
        <Button className="h-11 self-start" icon={<IconRefresh size={16} />} onClick={onRetry}>
          Reintentar
        </Button>
      </div>
    </Card>
  )
}

/** A newer base arrived while this purchase was open: the cashier decides, and sees what changes first. */
function NewerBaseNotice({
  draft,
  base,
  current,
  rates,
  onUpdate,
  onKeep,
}: {
  draft: PurchaseDraft
  base: BaseSnapshot
  current: CurrentRate[]
  rates: CurrentRate[]
  onUpdate: () => void
  onKeep: () => void
}) {
  const { data: settings } = useSettings()
  const [confirm, setConfirm] = useState(false)
  const rows = draft.lines
    .map((l, i) => ({ i, before: calcLine(l, rates, settings), after: calcLine(l, current, settings), line: l }))
    .filter((r) => r.line.weight.trim() || r.line.purity.trim())
  const total = (pick: 'before' | 'after') => roundTotal(rows.reduce((t, r) => t + (r[pick].value ?? 0), 0), settings)
  return (
    <div role="status" className="flex flex-wrap items-center gap-x-4 gap-y-2 rounded-2xl border border-warn/40 bg-warn-soft px-4 py-3 text-sm text-warn">
      <IconAlertTriangle size={19} className="shrink-0" />
      <span className="min-w-[14rem] flex-1">
        <b>Hay una base más reciente.</b> Esta compra sigue con los precios de la base del {dateTime(base.stamp)} hasta que decidas.
      </span>
      <span className="flex flex-wrap gap-2">
        <Button className="h-11" variant="primary" onClick={() => setConfirm(true)}>
          Actualizar esta compra
        </Button>
        <Button className="h-11" onClick={onKeep}>
          Conservar precios actuales
        </Button>
      </span>
      <ConfirmDialog
        open={confirm}
        onClose={() => setConfirm(false)}
        title="¿Actualizar esta compra a la base nueva?"
        actions={
          <>
            <Button className="h-11" onClick={() => setConfirm(false)} data-autofocus>
              Volver
            </Button>
            <Button
              className="h-11"
              variant="primary"
              onClick={() => {
                setConfirm(false)
                onUpdate()
              }}
            >
              Sí, actualizar
            </Button>
          </>
        }
      >
        <table className="w-full text-sm">
          <caption className="sr-only">Precio por gramo de cada línea con la base anterior y con la nueva</caption>
          <thead className="text-left text-xs uppercase tracking-wide text-ink-3">
            <tr>
              <th scope="col" className="py-1.5 font-semibold">
                Línea
              </th>
              <th scope="col" className="py-1.5 text-right font-semibold">
                Ahora
              </th>
              <th scope="col" className="py-1.5 text-right font-semibold">
                Con la nueva
              </th>
            </tr>
          </thead>
          <tbody className="divide-y divide-line">
            {rows.map((r) => (
              <tr key={r.line.key}>
                <th scope="row" className="py-1.5 text-left font-semibold text-ink">
                  {r.i + 1}. {r.before.purity != null ? `Ley ${r.before.purity}` : 'Sin ley'}
                  {r.before.manual && <span className="block text-xs font-normal text-ink-3">Precio manual: no cambia</span>}
                </th>
                <td className="num py-1.5 text-right">{money(r.before.price)}</td>
                <td className="num py-1.5 text-right font-semibold text-ink">{money(r.after.price)}</td>
              </tr>
            ))}
            <tr>
              <th scope="row" className="py-1.5 text-left font-semibold text-ink">
                Total a pagar
              </th>
              <td className="num py-1.5 text-right">{money(total('before'))}</td>
              <td className="num py-1.5 text-right font-bold text-ink">{money(total('after'))}</td>
            </tr>
          </tbody>
        </table>
      </ConfirmDialog>
    </div>
  )
}

export default function PurchaseDesk() {
  const { branchId, isOwner } = useSession()
  const [params, setParams] = useSearchParams()
  const panel = params.get('panel')
  const openPanel = (name: 'precios' | 'nueva-base') => setParams({ panel: name })
  const closePanel = () => setParams({}, { replace: true })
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
  const current = useMemo(() => snapshotOf(rates.data), [rates.data])
  // A purchase keeps the base it was started with. One with nothing weighed yet just takes the new base.
  useEffect(() => {
    if (!current) return
    setDrafts((list) =>
      list.map((d) => (!d.purchaseId && (!d.base || (d.base.stamp !== current.stamp && !d.lines.some((l) => l.weight.trim()))) ? { ...d, base: current } : d)),
    )
  }, [current])
  const pending = !!current && !!draft.base && !draft.purchaseId && draft.base.stamp !== current.stamp
  const pricing = useMemo(() => (pending && draft.base ? ratesOf(draft.base) : activeRates), [pending, draft.base, activeRates])

  function acceptNewBase() {
    change((d) => ({ ...d, base: current }))
  }

  /** Keeps the prices of the earlier base as manual prices, with the reason written for the record. */
  function keepPrices() {
    if (!draft.base || !current) return
    const old = ratesOf(draft.base)
    const reason = `Precio de la base del ${dateTime(draft.base.stamp)}`
    change((d) => ({
      ...d,
      base: current,
      lines: d.lines.map((l) => {
        if (l.price.trim()) return l
        const before = calcLine(l, old, settings.data).ratePrice
        return before == null ? l : { ...l, price: String(before), priceReason: reason }
      }),
    }))
  }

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
            priceReason: l.price.trim() && l.priceReason.trim() ? l.priceReason.trim() : undefined,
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

  if (rates.isLoading || shift.isLoading || settings.isLoading) return <DeskSkeleton />
  if (rates.error) return <QueryProblem what="la base de compra" error={rates.error} onRetry={() => rates.refetch()} />
  if (shift.error) return <QueryProblem what="el turno de caja" error={shift.error} onRetry={() => shift.refetch()} />
  if (settings.error) return <QueryProblem what="la configuración" error={settings.error} onRetry={() => settings.refetch()} />
  const inUse = (() => {
    const first = draft.lines.find((l) => l.purity.trim())
    return first ? lineKarat(first, activeRates).purity : null
  })()

  const tabTitle = (d: PurchaseDraft, i: number) => d.seller.name.trim().split(' ').slice(0, 2).join(' ') || `Compra ${i + 1}`

  return (
    <div className="mx-auto max-w-[1280px]">
      <h1 className="sr-only">Comprar oro</h1>
      <div className="mb-3">
        <ActiveBaseCard canSetBase={isOwner} onPrices={() => openPanel('precios')} onNewBase={() => openPanel('nueva-base')} />
      </div>
      <PricesDrawer open={panel === 'precios'} onClose={closePanel} inUse={inUse} />
      {isOwner && <NewBaseDrawer open={panel === 'nueva-base'} onClose={closePanel} />}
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
          <Empty
            icon={<IconScale size={24} />}
            title="No hay base de compra"
            action={
              isOwner ? (
                <Button className="h-11" variant="primary" onClick={() => openPanel('nueva-base')}>
                  Calcular nueva base
                </Button>
              ) : undefined
            }
          >
            {isOwner ? 'Calcula y aplica la base antes de comprar.' : 'El dueño debe aplicar la base antes de comprar.'}
          </Empty>
        </Card>
      ) : (
        <>
          {draft.purchaseId ? (
            <ReceiptCard purchaseId={draft.purchaseId} onNew={() => closeTab(draft.id)} />
          ) : (
            <div className="grid gap-4 lg:grid-cols-[minmax(0,1fr)_340px] items-start">
              <div className="flex flex-col gap-3">
                {pending && draft.base && <NewerBaseNotice draft={draft} base={draft.base} rates={pricing} current={activeRates} onUpdate={acceptNewBase} onKeep={keepPrices} />}
                <SellerPanel draft={draft} tried={tried} update={(patch) => change((d) => ({ ...d, seller: { ...d.seller, ...patch } }))} />
                {draft.lines.map((line, i) => (
                  <LineEditor
                    key={line.key}
                    line={line}
                    index={i}
                    rates={pricing}
                    autoFocus={focusLine === line.key}
                    canRemove={draft.lines.length > 1}
                    showTotals={draft.lines.length > 1}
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
              <Summary draft={draft} rates={pricing} pending={pending} onPay={() => payRef.current()} onSave={openTab} paying={pay.isPending} cash={shift.data?.expectedCash ?? 0} />
            </div>
          )}
        </>
      )}
    </div>
  )
}
