// A purchase being filled in one tab, and the live calculation shown before paying. The server recalculates
// everything when the purchase is registered; this is only the preview the cashier sees while weighing.
import type { CurrentRate, DocumentType, GoldType, Settings, WeightUnit } from '../../api/types'
import { gramsPerUnit } from '../../api/queries'
import { parseAmount } from '../../lib/format'
import { priceFor, purityOf } from '../../lib/purity'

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
  price: string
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
}

const newKey = () => crypto.randomUUID()

export function newLine(karatId = '', unit: WeightUnit = 'GRAM'): LineDraft {
  return { key: newKey(), karatId, purity: '', goldType: 'LOOSE', pieces: '', unit, weight: '', deduction: '', price: '', description: '' }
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
  error?: string
}

const round = (value: number, digits: number) => Math.round(value * 10 ** digits) / 10 ** digits

export function calcLine(line: LineDraft, rates: CurrentRate[] | undefined, settings: Settings | undefined): LineCalc {
  const k = lineKarat(line, rates)
  const rate = rates?.find((r) => r.karatId === k.karatId)
  const perUnit = gramsPerUnit(settings)[line.unit]
  const weight = parseAmount(line.weight)
  const discountPercent = parseAmount(line.deduction) ?? 0
  const interpolated = k.custom && k.purity != null ? priceFor(k.purity, rates ?? []) : null
  const ratePrice = k.invalid ? null : interpolated ? roundRate(interpolated.price, settings) : (rate?.rate?.pricePerGram?.rounded ?? null)
  const price = parseAmount(line.price) ?? ratePrice
  // Validate first and calculate only what is valid: an error never shows negative or impossible weights.
  const discountTyped = line.deduction.trim() !== ''
  let error: string | undefined
  if (k.invalid) error = 'Escriba la ley en milésimas (850), en fracción (0,850) o en kilates (20K).'
  else if (line.weight.trim() && weight == null) error = 'Escribe el peso solo con números.'
  else if (weight != null && weight <= 0) error = 'El peso debe ser mayor que 0.'
  else if (discountTyped && parseAmount(line.deduction) == null) error = 'Escribe el descuento solo con números.'
  else if (discountPercent < 0 || discountPercent >= 100) error = 'El descuento debe ser un porcentaje entre 0 y menos de 100.'
  else if (line.price.trim() && (parseAmount(line.price) == null || (parseAmount(line.price) ?? 0) <= 0))
    error = 'El precio por gramo debe ser un número mayor que 0.'
  const grossGrams = weight == null || error ? null : round(weight * perUnit, 3)
  /** Discount as a percentage of the gross weight, rounded like the server does. */
  const deductionGrams = grossGrams == null ? null : round((grossGrams * discountPercent) / 100, 3)
  let netGrams = grossGrams == null || deductionGrams == null ? null : round(grossGrams - deductionGrams, 3)
  if (netGrams != null && netGrams <= 0) {
    error = 'El peso neto queda en 0: revisa el peso y el descuento.'
    netGrams = null
  }
  const fineGrams = netGrams == null || k.purity == null ? null : round((netGrams * k.purity) / 1000, 3)
  const value = netGrams == null || price == null || k.purity == null || error ? null : round(netGrams * price, 2)
  return { purity: k.purity, discountPercent, grossGrams, deductionGrams, netGrams, fineGrams, ratePrice, price, value, error }
}

/** Total rounding of the settings (none, down or up to a multiple), like the server does. */
export function roundTotal(exact: number, settings: Settings | undefined) {
  const rounding = settings?.totalRounding
  const multiple = rounding?.multiple ?? 0
  if (!rounding || rounding.mode === 'NONE' || multiple <= 0) return exact
  const steps = exact / multiple
  return (rounding.mode === 'UP' ? Math.ceil(steps - 1e-9) : Math.floor(steps + 1e-9)) * multiple
}

const STORAGE_KEY = 'pos.purchase-drafts'

export function loadDrafts(): PurchaseDraft[] {
  try {
    const raw = sessionStorage.getItem(STORAGE_KEY)
    const drafts = raw ? (JSON.parse(raw) as PurchaseDraft[]) : []
    // Drafts saved before the gold types changed may carry a type that no longer exists.
    for (const d of drafts) for (const l of d.lines ?? []) if (l.goldType !== 'SMELTED') l.goldType = 'LOOSE'
    for (const d of drafts) for (const l of d.lines ?? []) l.purity ??= ''
    return drafts.length ? drafts : [newDraft()]
  } catch {
    return [newDraft()]
  }
}

export function saveDrafts(drafts: PurchaseDraft[]) {
  sessionStorage.setItem(STORAGE_KEY, JSON.stringify(drafts))
}
