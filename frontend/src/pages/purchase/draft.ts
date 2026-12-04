// A purchase being filled in one tab, and the live calculation shown before paying. The server recalculates
// everything when the purchase is registered; this is only the preview the cashier sees while weighing.
import type { CurrentRate, DocumentType, GoldType, Settings, WeightUnit } from '../../api/types'
import { gramsPerUnit } from '../../api/queries'
import { parseAmount } from '../../lib/format'

export interface LineDraft {
  key: string
  karatId: string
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
  return { key: newKey(), karatId, goldType: 'LOOSE', pieces: '', unit, weight: '', deduction: '', price: '', description: '' }
}

export function newDraft(karatId = ''): PurchaseDraft {
  return {
    id: newKey(),
    seller: { documentType: 'CC', documentNumber: '', name: '', phone: '', dataConsent: false },
    lines: [newLine(karatId)],
  }
}

export interface LineCalc {
  grossGrams: number | null
  deductionGrams: number
  netGrams: number | null
  fineGrams: number | null
  ratePrice: number | null
  price: number | null
  value: number | null
  error?: string
}

const round = (value: number, digits: number) => Math.round(value * 10 ** digits) / 10 ** digits

export function calcLine(line: LineDraft, rates: CurrentRate[] | undefined, settings: Settings | undefined): LineCalc {
  const rate = rates?.find((r) => r.karatId === line.karatId)
  const perUnit = gramsPerUnit(settings)[line.unit]
  const weight = parseAmount(line.weight)
  const deduction = parseAmount(line.deduction) ?? 0
  const ratePrice = rate?.rate?.pricePerGram?.rounded ?? null
  const price = parseAmount(line.price) ?? ratePrice
  const grossGrams = weight == null ? null : round(weight * perUnit, 3)
  const deductionGrams = round(deduction * perUnit, 3)
  const netGrams = grossGrams == null ? null : round(grossGrams - deductionGrams, 3)
  let error: string | undefined
  if (netGrams != null && netGrams <= 0) error = 'El descuento no puede ser igual o mayor que el peso.'
  const fineGrams = netGrams == null || !rate ? null : round((netGrams * (rate.purityThousandths ?? 0)) / 1000, 3)
  const value = netGrams == null || price == null || error ? null : round(netGrams * price, 2)
  return { grossGrams, deductionGrams, netGrams, fineGrams, ratePrice, price, value, error }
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
    return drafts.length ? drafts : [newDraft()]
  } catch {
    return [newDraft()]
  }
}

export function saveDrafts(drafts: PurchaseDraft[]) {
  sessionStorage.setItem(STORAGE_KEY, JSON.stringify(drafts))
}
