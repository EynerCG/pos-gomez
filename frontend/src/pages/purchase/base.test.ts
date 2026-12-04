import { describe, expect, it } from 'vitest'
import type { ReferenceQuote } from '../../api/types'
import { calcLine, newLine } from './draft'
import { activeBase, changeSummary, compareBases, priceRows, quoteIsNewer, ratesOf, snapshotOf, sourceLabel } from './base'
import { rate, RATES, SETTINGS } from './testRates'

describe('activeBase', () => {
  it('is the newest price of the leyes, with its source and margin', () => {
    const rates = [...RATES.slice(1), rate('24K', 999, 395000, '2026-12-04T15:00:00Z', { source: 'Manual', margin: null, quoteId: 'q-2' })]
    const base = activeBase(rates)!
    expect(base.stamp).toBe('2026-12-04T15:00:00Z')
    expect(base.source).toBe('Manual')
    expect(base.margin).toBeNull()
    expect(base.quoteId).toBe('q-2')
  })

  it('tells a missing or an expired price, and is null without prices', () => {
    expect(activeBase([...RATES, { karatId: 'k-MINA', code: 'MINA', purityThousandths: 900, expired: false }])!.missing).toBe(true)
    expect(activeBase([{ ...RATES[0], expired: true }])!.expired).toBe(true)
    expect(activeBase([])).toBeNull()
  })

  it('labels the source', () => {
    expect(sourceLabel('Manual')).toBe('Manual')
    expect(sourceLabel('gold-api.com y TRM datos.gov.co')).toBe('Automática')
  })
})

describe('quoteIsNewer', () => {
  const base = activeBase(RATES)
  const quote = (id: string, at: string) => ({ id, quotedAt: at }) as ReferenceQuote
  it('is true only for another quote taken after the base', () => {
    expect(quoteIsNewer(base, quote('q-9', '2026-12-04T17:00:00Z'))).toBe(true)
    expect(quoteIsNewer(base, quote('q-1', '2026-12-04T17:00:00Z'))).toBe(false)
    expect(quoteIsNewer(base, quote('q-9', '2026-12-03T10:00:00Z'))).toBe(false)
    expect(quoteIsNewer(null, quote('q-9', '2026-12-04T17:00:00Z'))).toBe(false)
  })
})

describe('priceRows', () => {
  const rates = [...RATES, { ...rate('970', 970, 378800), code: '970' }]
  it('filters karats and leyes, highest purity first', () => {
    expect(priceRows(rates, '', 'KARATS').map((r) => r.code)).toEqual(['24K', '22K', '18K', '10K'])
    expect(priceRows(rates, '', 'LEY').map((r) => r.code)).toEqual(['970'])
    expect(priceRows(rates, '', 'ALL')[0].code).toBe('24K')
  })
  it('finds by code, by purity and by karats typed', () => {
    expect(priceRows(rates, '18k', 'ALL').map((r) => r.code)).toEqual(['18K'])
    expect(priceRows(rates, '916', 'ALL').map((r) => r.code)).toEqual(['22K'])
    expect(priceRows(rates, '22', 'ALL').map((r) => r.code)).toContain('22K')
  })
})

describe('compareBases', () => {
  it('pairs each ley with its new price and sums up the changes', () => {
    const next = [
      { karatId: 'k-18K', pricePerGram: { rounded: 303600 } },
      { karatId: 'k-24K', pricePerGram: { rounded: 404400 } },
      { karatId: 'k-10K', pricePerGram: { rounded: 162800 } },
    ]
    const changes = compareBases(RATES, next)
    expect(changes.map((c) => [c.code, c.diff])).toEqual([
      ['24K', 14200],
      ['18K', 10700],
      ['10K', 0],
    ])
    const summary = changeSummary(changes)
    expect(summary.changed).toBe(2)
    expect(summary.largest?.code).toBe('24K')
  })
})

describe('base snapshot of an open purchase', () => {
  it('prices the line with the base it was started with', () => {
    const snapshot = snapshotOf(RATES)!
    const newer = RATES.map((r) => rate(r.code!, r.purityThousandths!, r.rate!.pricePerGram!.rounded! + 4000, '2026-12-04T18:00:00Z'))
    const l = { ...newLine('k-18K'), purity: '750', weight: '10' }
    expect(calcLine(l, ratesOf(snapshot), SETTINGS).ratePrice).toBe(292900)
    expect(calcLine(l, newer, SETTINGS).ratePrice).toBe(296900)
    expect(snapshotOf(newer)!.stamp).not.toBe(snapshot.stamp)
  })
})
