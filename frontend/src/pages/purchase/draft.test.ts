import { describe, expect, it } from 'vitest'
import { calcLine, newLine, purityProblem, type LineDraft } from './draft'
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
