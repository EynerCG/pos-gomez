import { beforeEach, describe, expect, it } from 'vitest'
import { calcLine, checkPurchase, clearDrafts, loadDrafts, newDraft, newLine, purchaseBody, purityProblem, saveDrafts, sellerErrors, type LineDraft } from './draft'
import { RATES, SETTINGS } from './testRates'

const line = (patch: Partial<LineDraft>) => ({ ...newLine('k-18K'), ...patch })

describe('calcLine', () => {
  it('prices the ley with the active base', () => {
    const c = calcLine(line({ purity: '750', weight: '10' }), RATES, SETTINGS)
    expect(c.ratePrice).toBe(292900)
    expect(c.price).toBe(292900)
    expect(c.netGrams).toBe(10)
    expect(c.fineGrams).toBe(7.5)
    expect(c.value).toBe(2929000)
    expect(c.manual).toBe(false)
    expect(c.error).toBeUndefined()
  })

  it('takes a percentage discount from the gross weight, rounded like the server', () => {
    const c = calcLine(line({ purity: '750', weight: '20', deduction: '2,5' }), RATES, SETTINGS)
    expect(c.deductionGrams).toBe(0.5)
    expect(c.netGrams).toBe(19.5)
  })

  it('prices a ley between karats from the whole base, rounded down to 100', () => {
    // 850 lies between 750 (292.900) and 916 (357.700): 292.900 + 100/166 × 64.800 = 331.936 → 331.900
    expect(calcLine(line({ purity: '850', weight: '1' }), RATES, SETTINGS).ratePrice).toBe(331900)
  })

  it('names the problem of a ley out of range and of text that is not a ley', () => {
    expect(calcLine(line({ purity: '1200', weight: '1' }), RATES, SETTINGS).errors.purity).toBe('La ley debe ser mayor que 0 y máximo 1000.')
    expect(purityProblem('0')).toBe('La ley debe ser mayor que 0 y máximo 1000.')
    expect(purityProblem('abc')).toMatch(/milésimas/)
  })

  it('shows every field error and no amounts', () => {
    const c = calcLine(line({ purity: '1200', weight: '-5', deduction: '150' }), RATES, SETTINGS)
    expect(Object.keys(c.errors).sort()).toEqual(['deduction', 'purity', 'weight'])
    expect(c.errorField).toBe('purity')
    expect([c.grossGrams, c.netGrams, c.fineGrams, c.value]).toEqual([null, null, null, null])
    expect(c.discountPercent).toBe(0)
  })

  it('rejects a discount that leaves no gold and a price of 0', () => {
    expect(calcLine(line({ purity: '750', weight: '0,001', deduction: '99,99' }), RATES, SETTINGS).errors.deduction).toMatch(/peso neto queda en 0/)
    expect(calcLine(line({ purity: '750', weight: '1', price: '0' }), RATES, SETTINGS).errors.price).toMatch(/mayor que 0/)
  })

  it('asks for a reason only when the price differs from the base, without hiding the amounts', () => {
    const same = calcLine(line({ purity: '750', weight: '10', price: '292900' }), RATES, SETTINGS)
    expect(same.manual).toBe(false)
    expect(same.errors.reason).toBeUndefined()

    const manual = calcLine(line({ purity: '750', weight: '10', price: '300000' }), RATES, SETTINGS)
    expect(manual.manual).toBe(true)
    expect(manual.errors.reason).toBe('Escribe el motivo del precio manual.')
    expect(manual.value).toBe(3000000)

    expect(calcLine(line({ purity: '750', weight: '10', price: '300000', priceReason: 'Cliente frecuente' }), RATES, SETTINGS).errors).toEqual({})
  })
})

describe('checkPurchase and purchaseBody', () => {
  const draft = (...lines: Partial<LineDraft>[]) => ({ ...newDraft(), lines: lines.map(line) })
  const good = { purity: '750', weight: '10' }

  it('reads "385.000" as thousands in the preview and in the request', () => {
    const d = draft({ ...good, price: '385.000', priceReason: 'Cliente frecuente' })
    expect(checkPurchase(d, RATES, SETTINGS, 1e9).total).toBe(3850000)
    expect(purchaseBody(d, 'b', RATES).lines[0].pricePerGram).toBe(385000)
  })

  it('reads "12.350" grams as twelve and a bit in both', () => {
    const d = draft({ ...good, weight: '12.350' })
    expect(checkPurchase(d, RATES, SETTINGS, 1e9).ready[0].calc.netGrams).toBe(12.35)
    expect(purchaseBody(d, 'b', RATES).lines[0].grossWeight).toBe(12.35)
  })

  it('does not fall back to the base when the price cannot be read', () => {
    const d = draft({ ...good, price: '38x' })
    expect(calcLine(d.lines[0], RATES, SETTINGS).value).toBeNull()
    expect(checkPurchase(d, RATES, SETTINGS, 1e9).problem).toMatch(/precio por gramo/)
  })

  it('blocks the payment when any started line is not in the total', () => {
    expect(checkPurchase(draft(good, { ...good, deduction: '150' }), RATES, SETTINGS, 1e9).problem).toMatch(/descuento.*línea 2/)
    expect(checkPurchase(draft(good, { purity: '750' }), RATES, SETTINGS, 1e9).problem).toBe('Escribe el peso (línea 2)')
    expect(checkPurchase(draft({}), RATES, SETTINGS, 1e9).problem).toMatch(/ley y el peso/)
  })

  it('ignores untouched lines, also in the request', () => {
    const d = draft(good, {})
    expect(checkPurchase(d, RATES, SETTINGS, 1e9).problem).toBeNull()
    expect(purchaseBody(d, 'b', RATES).lines).toHaveLength(1)
  })

  it('needs enough cash', () => {
    expect(checkPurchase(draft(good), RATES, SETTINGS, 1000).missingCash).toBe(2928000)
    expect(checkPurchase(draft(good), RATES, SETTINGS, 1000).problem).toMatch(/saldo suficiente/)
  })

  it('asks a new seller for document, name and consent, and a known one for nothing', () => {
    const { seller } = newDraft()
    expect(Object.keys(sellerErrors(seller)).sort()).toEqual(['dataConsent', 'documentNumber', 'name'])
    expect(sellerErrors({ ...seller, sellerId: 's-1' })).toEqual({})
    expect(sellerErrors({ ...seller, documentNumber: '1.020.300', name: 'Ana', dataConsent: true })).toEqual({})
  })
})

describe('stored drafts', () => {
  beforeEach(() => sessionStorage.clear())

  it('are only seen by the user who wrote them and disappear on sign out', () => {
    const d = newDraft()
    d.seller.name = 'Ana'
    saveDrafts('u-1', [d])
    expect(loadDrafts('u-1')[0].seller.name).toBe('Ana')
    expect(loadDrafts('u-2')[0].seller.name).toBe('')
    sessionStorage.setItem('pos.purchase-drafts', '[]')
    clearDrafts()
    expect(sessionStorage.length).toBe(0)
  })
})
