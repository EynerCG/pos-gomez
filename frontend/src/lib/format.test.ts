import { describe, expect, it } from 'vitest'
import { amountError, parseDecimal, parseMeasure } from './format'

describe('parseDecimal (money)', () => {
  it.each([
    ['385.000', 385000],
    ['$ 5.000.000', 5000000],
    ['3.651,93', 3651.93],
    ['3651.93', 3651.93],
    ['1,234.5', 1234.5],
    ['0.850', 0.85],
    ['292900', 292900],
  ])('%s → %d', (text, value) => expect(parseDecimal(text)).toBe(value))
  it.each(['', 'abc', '12,3,4', '1.23,4', '38x'])('rejects "%s"', (text) => expect(parseDecimal(text)).toBeNull())
})

describe('parseMeasure (weights and percentages)', () => {
  it.each([
    ['12.350', 12.35],
    ['12,350', 12.35],
    ['1.234', 1.234],
    ['1.234,5', 1234.5],
    ['9,5', 9.5],
  ])('%s → %d', (text, value) => expect(parseMeasure(text)).toBe(value))
  it.each(['', '1.2.3', 'x'])('rejects "%s"', (text) => expect(parseMeasure(text)).toBeNull())
})

it('amountError explains each kind of number', () => {
  expect(amountError('12.350', 'measure')).toBeNull()
  expect(amountError('x', 'measure')).toMatch(/12,35/)
  expect(amountError('0', 'pesos')).toMatch(/mayor que cero/)
})
