// The active purchase base seen from the purchase desk: which one it is, whether the market moved after it, and the
// rows of its price table. Pure functions so they can be tested without a server.
import type { CurrentRate, ReferenceQuote } from '../../api/types'
import { purityOf } from '../../lib/purity'

export interface ActiveBase {
  /** When the newest price of the base took effect: identifies the base. */
  stamp: string
  source: 'Automática' | 'Manual'
  /** Percent discounted from the market; null for prices set by hand. */
  margin: number | null
  quoteId: string | null
  /** Some ley has a price older than allowed. */
  expired: boolean
  /** Some active ley has no price. */
  missing: boolean
}

export function sourceLabel(source: string | undefined | null): 'Automática' | 'Manual' {
  return source?.startsWith('Manual') ? 'Manual' : 'Automática'
}

/** The base in force: the newest price of all the leyes and what it came from. Null if there is no price at all. */
export function activeBase(rates: CurrentRate[] | undefined): ActiveBase | null {
  const priced = (rates ?? []).filter((r) => r.rate?.effectiveFrom)
  if (!priced.length) return null
  const newest = priced.reduce((a, b) => (b.rate!.effectiveFrom! > a.rate!.effectiveFrom! ? b : a))
  return {
    stamp: newest.rate!.effectiveFrom!,
    source: sourceLabel(newest.rate!.source),
    margin: newest.rate!.margin ?? null,
    quoteId: newest.rate!.quoteId ?? null,
    expired: priced.some((r) => r.expired),
    missing: (rates ?? []).some((r) => !r.rate),
  }
}

/** The market was checked after the base was applied: the owner may want to review it. */
export function quoteIsNewer(base: ActiveBase | null, quote: ReferenceQuote | null | undefined) {
  if (!base || !quote?.quotedAt || quote.id === base.quoteId) return false
  return new Date(quote.quotedAt).getTime() > new Date(base.stamp).getTime()
}

/** Price per gram of a karat ("18K") in the base. */
export function priceOf(rates: CurrentRate[] | undefined, code: string) {
  return rates?.find((r) => r.code?.toUpperCase() === code)?.rate?.pricePerGram?.rounded ?? null
}

export type PriceFilter = 'ALL' | 'KARATS' | 'LEY'
export const PRICE_FILTERS: { value: PriceFilter; label: string }[] = [
  { value: 'ALL', label: 'Todos' },
  { value: 'KARATS', label: 'Kilates' },
  { value: 'LEY', label: 'Ley' },
]

const isKarat = (r: CurrentRate) => /K$/i.test(r.code ?? '')

/** Rows of the price table, highest purity first, by filter and by what was typed (a code, karats or a ley). */
export function priceRows(rates: CurrentRate[] | undefined, query: string, filter: PriceFilter) {
  const rows = [...(rates ?? [])]
    .filter((r) => filter === 'ALL' || (filter === 'KARATS') === isKarat(r))
    .sort((a, b) => (b.purityThousandths ?? 0) - (a.purityThousandths ?? 0))
  const q = query.trim().toUpperCase()
  if (!q) return rows
  const purity = purityOf(q)
  return rows.filter(
    (r) => r.code?.toUpperCase().includes(q) || String(r.purityThousandths).includes(q) || (purity != null && Math.abs((r.purityThousandths ?? 0) - purity) < 0.5),
  )
}

export interface BaseChange {
  karatId: string
  code: string
  purity: number
  now: number | null
  next: number | null
  diff: number | null
}

/** Current price against the new one for every ley, highest purity first. */
export function compareBases(rates: CurrentRate[] | undefined, next: { karatId?: string; pricePerGram?: { rounded?: number } }[]): BaseChange[] {
  return next
    .map((n) => {
      const row = rates?.find((r) => r.karatId === n.karatId)
      const now = row?.rate?.pricePerGram?.rounded ?? null
      const nu = n.pricePerGram?.rounded ?? null
      return { karatId: n.karatId ?? '', code: row?.code ?? '', purity: row?.purityThousandths ?? 0, now, next: nu, diff: now != null && nu != null ? nu - now : null }
    })
    .sort((a, b) => b.purity - a.purity)
}

/** What the confirmation shows: how many prices change and the largest change. */
export function changeSummary(changes: BaseChange[]) {
  const changed = changes.filter((c) => c.diff != null && c.diff !== 0)
  const largest = changed.reduce<BaseChange | null>((max, c) => (!max || Math.abs(c.diff!) > Math.abs(max.diff!) ? c : max), null)
  return { changed: changed.length, largest }
}

/** The base a purchase was started with, kept in the draft so a newer base never changes it unnoticed. */
export interface BaseSnapshot {
  stamp: string
  rates: { karatId: string; code: string; purityThousandths: number; price: number }[]
}

export function snapshotOf(rates: CurrentRate[] | undefined): BaseSnapshot | undefined {
  const base = activeBase(rates)
  if (!base) return undefined
  return {
    stamp: base.stamp,
    rates: (rates ?? [])
      .filter((r) => r.rate?.pricePerGram?.rounded != null)
      .map((r) => ({ karatId: r.karatId!, code: r.code ?? '', purityThousandths: r.purityThousandths ?? 0, price: r.rate!.pricePerGram!.rounded! })),
  }
}

/** The snapshot as rates, to price a line with the base it was started with. */
export function ratesOf(snapshot: BaseSnapshot): CurrentRate[] {
  return snapshot.rates.map((r) => ({
    karatId: r.karatId,
    code: r.code,
    purityThousandths: r.purityThousandths,
    rate: { karatId: r.karatId, effectiveFrom: snapshot.stamp, pricePerGram: { rounded: r.price } },
    expired: false,
  })) as CurrentRate[]
}
