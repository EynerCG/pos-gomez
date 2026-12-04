// Rates and settings shared by the purchase tests: 18K at 292.900 and 24K (ley 999) at 390.200.
import type { CurrentRate, Settings } from '../../api/types'

export function rate(code: string, purity: number, price: number, at = '2026-12-03T16:36:00Z', extra: Record<string, unknown> = {}): CurrentRate {
  const karatId = `k-${code}`
  return {
    karatId,
    code,
    purityThousandths: purity,
    expired: false,
    rate: { id: `r-${code}-${at}`, karatId, effectiveFrom: at, source: 'gold-api.com', margin: 5, quoteId: 'q-1', pricePerGram: { rounded: price, exact: price }, ...extra },
  } as CurrentRate
}

export const RATES: CurrentRate[] = [rate('24K', 999, 390200), rate('22K', 916, 357700), rate('18K', 750, 292900), rate('10K', 417, 162800)]

export const SETTINGS = {
  rateRounding: { mode: 'DOWN', multiple: 100 },
  totalRounding: { mode: 'DOWN', multiple: 100 },
  weights: { castellanoGrams: 4.6, tominGrams: 0.575, realGrams: 0.287, grainGrams: 0.048 },
  maxAdjustment: 3,
} as unknown as Settings
