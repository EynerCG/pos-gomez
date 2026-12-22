// Colombian formats: pesos without decimals by default, grams with three decimals, dates in Bogotá time.
import type { WeightUnit } from '../api/types'

const pesos = new Intl.NumberFormat('es-CO', { style: 'currency', currency: 'COP', maximumFractionDigits: 0 })
const pesosExact = new Intl.NumberFormat('es-CO', { style: 'currency', currency: 'COP', minimumFractionDigits: 2 })
const decimal = (digits: number) =>
  new Intl.NumberFormat('es-CO', { minimumFractionDigits: digits, maximumFractionDigits: digits })

export const money = (value?: number | null) => (value == null ? '—' : pesos.format(value))
export const moneyExact = (value?: number | null) => (value == null ? '—' : pesosExact.format(value))
export const grams = (value?: number | null, digits = 3) => (value == null ? '—' : `${decimal(digits).format(value)} g`)
export const number = (value?: number | null, digits = 2) => (value == null ? '—' : decimal(digits).format(value))

const zone = 'America/Bogota'
export const dateTime = (iso?: string | null) =>
  iso
    ? new Date(iso).toLocaleString('es-CO', { timeZone: zone, dateStyle: 'medium', timeStyle: 'short' })
    : '—'
export const time = (iso?: string | null) =>
  iso ? new Date(iso).toLocaleTimeString('es-CO', { timeZone: zone, hour: '2-digit', minute: '2-digit' }) : '—'

/** Today in Colombia as YYYY-MM-DD. */
export const today = () => new Date().toLocaleDateString('en-CA', { timeZone: zone })

export const UNIT_LABEL: Record<WeightUnit, string> = {
  GRAM: 'g',
  CASTELLANO: 'castellano',
  TOMIN: 'tomín',
  REAL: 'real',
  GRAIN: 'grano',
  TROY_OUNCE: 'onza troy',
}

/** Unit name for a quantity: "1 castellano", "2,5 castellanos". */
/** Name of the unit on its own, for choosing it: "Gramo", not "g". */
export const UNIT_NAME: Record<WeightUnit, string> = {
  GRAM: 'Gramo',
  CASTELLANO: 'Castellano',
  TOMIN: 'Tomín',
  REAL: 'Real',
  GRAIN: 'Grano',
  TROY_OUNCE: 'Onza troy',
}

export const UNIT_PLURAL: Record<WeightUnit, string> = {
  GRAM: 'g',
  CASTELLANO: 'castellanos',
  TOMIN: 'tomines',
  REAL: 'reales',
  GRAIN: 'granos',
  TROY_OUNCE: 'onzas troy',
}
export const unitFor = (quantity: number | undefined | null, unit: WeightUnit) => (quantity === 1 ? UNIT_LABEL[unit] : UNIT_PLURAL[unit])

export const GOLD_TYPE_LABEL = { LOOSE: 'Oro suelto', SMELTED: 'Oro fundido' } as const

/** Text with both separators: the last one is the decimal and the other must group thousands. Null when it does not. */
function bothSeparators(clean: string): string | null {
  if (/^-?\d{1,3}(\.\d{3})+,\d+$/.test(clean)) return clean.replace(/\./g, '').replace(',', '.')
  if (/^-?\d{1,3}(,\d{3})+\.\d+$/.test(clean)) return clean.replace(/,/g, '')
  return null
}

function toNumber(clean: string | null): number | null {
  return clean != null && /^-?\d+(\.\d+)?$/.test(clean) ? Number(clean) : null
}

/**
 * Reads an amount of money or a price the Colombian way or the plain way: "3.651,93", "3651,93", "3651.93",
 * "385.000" (thousands) or "5.000.000". Null when the text is not a number. For weights and percentages use
 * {@link parseMeasure}: there "12.350" is twelve and a bit, not twelve thousand.
 */
export function parseDecimal(text: string): number | null {
  const clean = text.trim().replace(/[\s$]/g, '')
  if (clean.includes(',') && clean.includes('.')) return toNumber(bothSeparators(clean))
  if (/^-?[1-9]\d{0,2}(\.\d{3})+$/.test(clean)) return toNumber(clean.replace(/\./g, ''))
  return toNumber(clean.replace(',', '.'))
}

/** Weights and percentages, as a scale shows them: one dot or comma is always the decimal ("12.350" = "12,350"). */
export function parseMeasure(text: string): number | null {
  const clean = text.trim().replace(/\s/g, '')
  if (clean.includes(',') && clean.includes('.')) return toNumber(bothSeparators(clean))
  return toNumber(clean.replace(',', '.'))
}

/** Whole pesos: "5000000", "5.000.000" or "$ 5.000.000". Null when it is not a whole number. */
export function parsePesos(text: string): number | null {
  const clean = text.trim().replace(/[\s$]/g, '').replace(/\.(?=\d{3}(\D|$))/g, '')
  if (!/^-?\d+$/.test(clean)) return null
  return Number(clean)
}

/** Error message for an amount field, or null when it is fine. */
export function amountError(text: string, kind: 'pesos' | 'decimal' | 'measure', options: { allowZero?: boolean; label?: string } = {}) {
  if (!text.trim()) return 'Escribe un valor.'
  const value = { pesos: parsePesos, decimal: parseDecimal, measure: parseMeasure }[kind](text)
  if (value == null)
    return { pesos: 'Escribe solo pesos enteros, por ejemplo 5.000.000.', decimal: 'Escribe un número, por ejemplo 3.651,93.', measure: 'Escribe un número, por ejemplo 12,35.' }[kind]
  if (value < 0) return 'No puede ser negativo.'
  if (value === 0 && !options.allowZero) return 'Debe ser mayor que cero.'
  return null
}
