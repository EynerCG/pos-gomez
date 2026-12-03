// Colombian formats: pesos without decimals by default, grams with three decimals, dates in Bogotá time.
import type { WeightUnit } from '../api/types'

const pesos = new Intl.NumberFormat('es-CO', { style: 'currency', currency: 'COP', maximumFractionDigits: 0 })
const pesosExact = new Intl.NumberFormat('es-CO', { style: 'currency', currency: 'COP', minimumFractionDigits: 2 })
const decimal = (digits: number) =>
  new Intl.NumberFormat('es-CO', { minimumFractionDigits: digits, maximumFractionDigits: digits })

export const money = (value?: number | null) => (value == null ? '—' : pesos.format(value))
export const moneyExact = (value?: number | null) => (value == null ? '—' : pesosExact.format(value))
export const grams = (value?: number | null) => (value == null ? '—' : `${decimal(3).format(value)} g`)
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
  TROY_OUNCE: 'onza troy',
}

export const GOLD_TYPE_LABEL = { LOOSE: 'Oro suelto', JEWELRY: 'Joya', MINE: 'Oro de mina' } as const

/** Parses what a person types: "12,35" or "12.35". */
export function parseAmount(text: string): number | null {
  const clean = text.trim().replace(/\s/g, '').replace(',', '.')
  if (!clean) return null
  const value = Number(clean)
  return Number.isFinite(value) ? value : null
}
