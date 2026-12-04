// Gold purity typed by hand and its price from the base, shared by the Base page and the purchase desk.
// The server prices a purchase the same way (PurityPricing), so the preview matches what gets registered.
import type { CurrentRate } from '../api/types'
import { parseDecimal } from './format'

/** Purity in thousandths from what the cashier types: 850, 0,850, 20K or 20 (karats). Null if it is not one. */
export function purityOf(text: string): number | null {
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
 * Price per gram for any purity from the base: between two karats it follows the straight line between their
 * prices, outside them it keeps the price per fine gram of the nearest one. Exact on the karats themselves.
 */
export function priceFor(purity: number, rates: CurrentRate[]) {
  const priced = rates
    .filter((r) => r.rate?.pricePerGram?.rounded != null && r.purityThousandths)
    .map((r) => ({ id: r.karatId!, code: r.code, purity: r.purityThousandths!, price: r.rate!.pricePerGram!.rounded! }))
    .sort((a, b) => a.purity - b.purity)
  if (!priced.length) return null
  const exact = priced.find((r) => Math.abs(r.purity - purity) < 0.5)
  if (exact) return { price: exact.price, from: exact.code, nearest: exact.id }
  const above = priced.find((r) => r.purity > purity)
  const below = [...priced].reverse().find((r) => r.purity < purity)
  const nearest = [above, below].filter((r) => r != null).sort((a, b) => Math.abs(a.purity - purity) - Math.abs(b.purity - purity))[0].id
  if (above && below) {
    const t = (purity - below.purity) / (above.purity - below.purity)
    return { price: below.price + t * (above.price - below.price), from: `entre ${below.code} y ${above.code}`, nearest }
  }
  const near = (above ?? below)!
  return { price: (near.price / near.purity) * purity, from: `proporcional a ${near.code}`, nearest }
}
