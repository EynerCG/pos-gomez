// A purchase being filled in one tab, and the live calculation shown before paying. The server recalculates
// everything when the purchase is registered; this is only the preview the cashier sees while weighing.
import type { CurrentRate, DocumentType, GoldType, PurchaseBody, Settings, WeightUnit } from '../../api/types'
import { gramsPerUnit } from '../../api/queries'
import { parseDecimal, parseMeasure } from '../../lib/format'
import { priceFor, purityOf } from '../../lib/purity'
import type { BaseSnapshot } from './base'

export interface LineDraft {
  key: string
  karatId: string
  /** Purity the cashier writes (750, 0,750 or 18K); empty = not chosen yet. */
  purity: string
  goldType: GoldType
  pieces: string
  unit: WeightUnit
  weight: string
  deduction: string
  /** Price typed by hand; empty = the price of the base. */
  price: string
  /** Why the price is not the base's: required with a typed price that differs from it. */
  priceReason: string
  description: string
}

export interface SellerDraft {
  sellerId?: string
  documentType: DocumentType
  documentNumber: string
  name: string
  phone: string
  dataConsent: boolean
}

export interface PurchaseDraft {
  id: string
  seller: SellerDraft
  lines: LineDraft[]
  purchaseId?: string
  /** Base the purchase was started with: a newer one is only used after the cashier accepts it. */
  base?: BaseSnapshot
}

const newKey = () => crypto.randomUUID()

export function newLine(karatId = '', unit: WeightUnit = 'GRAM'): LineDraft {
  return { key: newKey(), karatId, purity: '', goldType: 'LOOSE', pieces: '', unit, weight: '', deduction: '', price: '', priceReason: '', description: '' }
}

export function newDraft(karatId = ''): PurchaseDraft {
  return {
    id: newKey(),
    seller: { documentType: 'CC', documentNumber: '', name: '', phone: '', dataConsent: false },
    lines: [newLine(karatId)],
  }
}

/**
 * Purity of a line and the karat it goes with. A typed purity that matches a karat is that karat; any other is
 * sent as its exact number with the nearest karat, and the server prices it from the base like here.
 */
export function lineKarat(line: LineDraft, rates: CurrentRate[] | undefined) {
  const typed = line.purity.trim()
  // The cashier always writes the purity: without it there is no price.
  if (!typed) return { karatId: '', purity: null, custom: false, invalid: false }
  const p = purityOf(typed)
  const purity = p == null ? null : Math.round(p)
  if (purity == null || purity < 1 || purity > 1000) return { karatId: line.karatId, purity: null, custom: true, invalid: true }
  const same = rates?.find((r) => r.rate && r.purityThousandths === purity)
  if (same) return { karatId: same.karatId!, purity, custom: false, invalid: false }
  const near = priceFor(purity, rates ?? [])
  return { karatId: near?.nearest ?? line.karatId, purity, custom: true, invalid: false }
}

/** Rate rounding of the settings applied to an interpolated price, like the server does. */
function roundRate(price: number, settings: Settings | undefined) {
  const rounding = settings?.rateRounding
  const multiple = rounding?.multiple ?? 0
  if (!rounding || rounding.mode === 'NONE' || multiple <= 0) return Math.round(price * 100) / 100
  const steps = price / multiple
  return (rounding.mode === 'UP' ? Math.ceil(steps - 1e-9) : Math.floor(steps + 1e-9)) * multiple
}

/** Field an error belongs to, so it is announced next to it. */
export type LineField = 'purity' | 'weight' | 'deduction' | 'price' | 'reason'

export interface LineCalc {
  purity: number | null
  grossGrams: number | null
  discountPercent: number
  deductionGrams: number | null
  netGrams: number | null
  fineGrams: number | null
  ratePrice: number | null
  price: number | null
  value: number | null
  /** The price was typed by hand and differs from the base. */
  manual: boolean
  /** First problem of the line, which keeps it from being paid. */
  error?: string
  errorField?: LineField
  /** Every problem, by field, to show each one next to its field. */
  errors: Partial<Record<LineField, string>>
}

/** Why a typed ley is not valid: out of range or not a ley at all. */
export function purityProblem(text: string) {
  const n = parseDecimal(text.trim().toUpperCase().replace(/K$/, ''))
  if (n != null && (n <= 0 || n > 1000)) return 'La ley debe ser mayor que 0 y máximo 1000.'
  return 'Escribe la ley en milésimas (850), en fracción (0,850) o en kilates (20K).'
}

const round = (value: number, digits: number) => Math.round(value * 10 ** digits) / 10 ** digits

export function calcLine(line: LineDraft, rates: CurrentRate[] | undefined, settings: Settings | undefined): LineCalc {
  const k = lineKarat(line, rates)
  const rate = rates?.find((r) => r.karatId === k.karatId)
  const perUnit = gramsPerUnit(settings)[line.unit]
  const weight = parseMeasure(line.weight)
  const discountPercent = parseMeasure(line.deduction) ?? 0
  const interpolated = k.custom && k.purity != null ? priceFor(k.purity, rates ?? []) : null
  const ratePrice = k.invalid ? null : interpolated ? roundRate(interpolated.price, settings) : (rate?.rate?.pricePerGram?.rounded ?? null)
  // Validate first and calculate only what is valid: an error never shows negative or impossible weights.
  const discountTyped = line.deduction.trim() !== ''
  const typedPrice = parseDecimal(line.price)
  // An unreadable price is an error, never a silent return to the price of the base.
  const price = line.price.trim() ? typedPrice : ratePrice
  const manual = line.price.trim() !== '' && typedPrice != null && typedPrice !== ratePrice
  const errors: Partial<Record<LineField, string>> = {}
  if (k.invalid) errors.purity = purityProblem(line.purity)
  if (line.weight.trim() && weight == null) errors.weight = 'Escribe el peso solo con números.'
  else if (weight != null && weight <= 0) errors.weight = 'El peso debe ser mayor que 0.'
  if (discountTyped && parseMeasure(line.deduction) == null) errors.deduction = 'Escribe el descuento solo con números.'
  else if (discountPercent < 0 || discountPercent >= 100) errors.deduction = 'El descuento debe ser un porcentaje entre 0 y menos de 100.'
  if (line.price.trim() && (typedPrice == null || typedPrice <= 0)) errors.price = 'El precio por gramo debe ser un número mayor que 0.'
  const invalid = Object.keys(errors).length > 0
  const grossGrams = weight == null || invalid ? null : round(weight * perUnit, 3)
  /** Discount as a percentage of the gross weight, rounded like the server does. */
  const deductionGrams = grossGrams == null ? null : round((grossGrams * discountPercent) / 100, 3)
  let netGrams = grossGrams == null || deductionGrams == null ? null : round(grossGrams - deductionGrams, 3)
  if (netGrams != null && netGrams <= 0) {
    errors.deduction = 'El peso neto queda en 0: revisa el peso y el descuento.'
    netGrams = null
  }
  const fineGrams = netGrams == null || k.purity == null ? null : round((netGrams * k.purity) / 1000, 3)
  const value = netGrams == null || price == null || k.purity == null || Object.keys(errors).length ? null : round(netGrams * price, 2)
  // The reason does not hide the amounts: it only keeps the purchase from being paid.
  if (manual && !line.priceReason.trim()) errors.reason = 'Escribe el motivo del precio manual.'
  const order: LineField[] = ['purity', 'weight', 'deduction', 'price', 'reason']
  const errorField = order.find((f) => errors[f])
  return {
    purity: k.purity,
    discountPercent: errors.deduction ? 0 : discountPercent,
    grossGrams,
    deductionGrams,
    netGrams,
    fineGrams,
    ratePrice,
    price,
    value,
    manual,
    error: errorField && errors[errorField],
    errorField,
    errors,
  }
}

/** Total rounding of the settings (none, down or up to a multiple), like the server does. */
export function roundTotal(exact: number, settings: Settings | undefined) {
  const rounding = settings?.totalRounding
  const multiple = rounding?.multiple ?? 0
  if (!rounding || rounding.mode === 'NONE' || multiple <= 0) return exact
  const steps = exact / multiple
  return (rounding.mode === 'UP' ? Math.ceil(steps - 1e-9) : Math.floor(steps + 1e-9)) * multiple
}

/** Colombian mobile: 10 digits starting with 3 (spaces and dashes allowed). Empty is fine: the phone is optional. */
export function phoneProblem(phone: string) {
  const digits = phone.replace(/[\s-]/g, '')
  if (!digits) return null
  return /^3\d{9}$/.test(digits) ? null : 'Debe tener 10 dígitos y empezar por 3.'
}

/** "maria  PEREZ" → "Maria Perez", keeping short connectors in lower case ("de", "del", "la"). */
export function properName(name: string) {
  return name
    .trim()
    .replace(/\s+/g, ' ')
    .toLowerCase()
    .split(' ')
    .map((w, i) => (i > 0 && ['de', 'del', 'la', 'las', 'los', 'y'].includes(w) ? w : w.charAt(0).toUpperCase() + w.slice(1)))
    .join(' ')
}

export type SellerField = 'documentNumber' | 'name' | 'phone' | 'dataConsent'

/** What is missing or wrong in the seller, by field. A seller already registered needs nothing else. */
export function sellerErrors(s: SellerDraft): Partial<Record<SellerField, string>> {
  if (s.sellerId) return {}
  const errors: Partial<Record<SellerField, string>> = {}
  if (!/^[A-Za-z0-9]{3,20}$/.test(s.documentNumber.replace(/[.\s-]/g, ''))) errors.documentNumber = 'Escribe el número de documento.'
  if (!s.name.trim()) errors.name = 'Escribe el nombre del vendedor.'
  else if (/\d/.test(s.name)) errors.name = 'El nombre solo puede tener letras, sin números.'
  const phone = phoneProblem(s.phone)
  if (phone) errors.phone = phone
  if (!s.dataConsent) errors.dataConsent = 'Marca la autorización para poder pagar.'
  return errors
}

/** A line nobody has touched is ignored; any other must be complete to pay. */
const started = (l: LineDraft) => [l.purity, l.weight, l.deduction, l.price].some((v) => v.trim() !== '')

/**
 * The amounts of a purchase and why it cannot be paid yet. The button, Ctrl + Enter and the request all use this,
 * so what is sent is always what the total on screen adds up.
 */
export function checkPurchase(draft: PurchaseDraft, rates: CurrentRate[] | undefined, settings: Settings | undefined, cash: number) {
  const lines = draft.lines.filter(started).map((line) => ({ line, calc: calcLine(line, rates, settings) }))
  const ready = lines.filter((l) => l.calc.value != null)
  const exact = ready.reduce((sum, l) => sum + l.calc.value!, 0)
  const total = roundTotal(exact, settings)
  const missingCash = Math.max(0, total - cash)
  const bad = lines.find((l) => l.calc.value == null || l.calc.error)
  const where = bad && lines.length > 1 ? ` (línea ${draft.lines.indexOf(bad.line) + 1})` : ''
  let problem: string | null = null
  if (!lines.length) problem = 'Escribe la ley y el peso del oro'
  else if (bad)
    problem =
      (bad.calc.error?.replace(/\.$/, '') ??
        (!bad.line.purity.trim() ? 'Escribe la ley del oro' : !bad.line.weight.trim() ? 'Escribe el peso' : 'Esta ley no tiene precio en la base')) + where
  else if (missingCash > 0) problem = 'Se habilita cuando la caja tenga saldo suficiente'
  return { lines, ready, exact, total, missingCash, problem }
}

/** The request to register the purchase. Only for a draft without problems in {@link checkPurchase}. */
export function purchaseBody(draft: PurchaseDraft, branchId: string | undefined, rates: CurrentRate[] | undefined): PurchaseBody {
  const s = draft.seller
  return {
    idempotencyKey: draft.id,
    branchId,
    seller: s.sellerId
      ? { sellerId: s.sellerId }
      : {
          documentType: s.documentType,
          documentNumber: s.documentNumber.replace(/[.\s-]/g, ''),
          name: properName(s.name),
          phone: s.phone.replace(/[\s-]/g, '') || undefined,
          dataConsent: s.dataConsent,
        },
    lines: draft.lines.filter(started).map((l) => {
      const k = lineKarat(l, rates)
      return {
        karatId: k.karatId,
        purityThousandths: k.custom && k.purity != null ? k.purity : undefined,
        goldType: l.goldType,
        weightUnit: l.unit,
        grossWeight: parseMeasure(l.weight)!,
        deductionPercent: parseMeasure(l.deduction) ?? undefined,
        pricePerGram: parseDecimal(l.price) ?? undefined,
        priceReason: l.price.trim() && l.priceReason.trim() ? l.priceReason.trim() : undefined,
        description: l.description.trim() || undefined,
      }
    }),
  }
}

// Drafts carry personal data of the seller: each user has their own, and signing out deletes them.
const STORAGE_KEY = 'pos.purchase-drafts'
const keyOf = (userId: string | undefined) => `${STORAGE_KEY}.${userId ?? ''}`

export function loadDrafts(userId: string | undefined): PurchaseDraft[] {
  try {
    const raw = sessionStorage.getItem(keyOf(userId))
    const drafts = raw ? (JSON.parse(raw) as PurchaseDraft[]) : []
    // Drafts saved before the gold types changed may carry a type that no longer exists.
    for (const l of drafts.flatMap((d) => d.lines ?? [])) {
      if (l.goldType !== 'SMELTED') l.goldType = 'LOOSE'
      l.purity ??= ''
      l.priceReason ??= ''
    }
    return drafts.length ? drafts : [newDraft()]
  } catch {
    return [newDraft()]
  }
}

export function saveDrafts(userId: string | undefined, drafts: PurchaseDraft[]) {
  sessionStorage.setItem(keyOf(userId), JSON.stringify(drafts))
}

/** Every user's drafts in this tab, also those saved by older versions without a user. */
export function clearDrafts() {
  for (const key of Object.keys(sessionStorage)) if (key.startsWith(STORAGE_KEY)) sessionStorage.removeItem(key)
}
