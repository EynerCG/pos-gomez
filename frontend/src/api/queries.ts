// Shared reads, cached by React Query so every screen sees the same rates, settings and shift.
import { queryOptions, useQuery } from '@tanstack/react-query'
import { api, ApiError } from './client'
import type { CurrentRate, MarketCheck, ReferenceQuote, Settings, Shift } from './types'

export const useRates = () =>
  useQuery({ queryKey: ['rates'], queryFn: () => api<CurrentRate[]>('GET', '/api/gold/rates'), staleTime: 60_000 })

export const settingsQuery = queryOptions({ queryKey: ['settings'], queryFn: () => api<Settings>('GET', '/api/settings'), staleTime: 5 * 60_000 })
export const useSettings = () => useQuery(settingsQuery)

export const useLatestQuote = () =>
  useQuery({
    queryKey: ['quote-latest'],
    queryFn: () => api<ReferenceQuote | null>('GET', '/api/gold/quotes/latest', { missingIsNull: true }),
    staleTime: 60_000,
  })

/** Last automatic market check; null when none yet or on a station (cloud only). */
export const useMarket = (enabled: boolean) =>
  useQuery({
    queryKey: ['market'],
    queryFn: () => api<MarketCheck | null>('GET', '/api/gold/market', { missingIsNull: true }).catch(() => null),
    enabled,
    staleTime: 60_000,
  })

export const useCurrentShift = (branchId: string | undefined) =>
  useQuery({
    queryKey: ['shift', branchId],
    // The API answers 409 ("no hay turno abierto") when the branch has no open shift: that is "no shift", not an error.
    queryFn: () =>
      api<Shift | null>('GET', '/api/shifts/current', { query: { branchId }, missingIsNull: true }).catch((error) => {
        if (error instanceof ApiError && error.status === 409) return null
        throw error
      }),
    enabled: !!branchId,
  })

/** Grams in one unit, from the settings (Banco de la República values by default). */
export function gramsPerUnit(settings: Settings | undefined) {
  const w = settings?.weights
  return {
    GRAM: 1,
    CASTELLANO: w?.castellanoGrams ?? 4.6,
    TOMIN: w?.tominGrams ?? 0.575,
    REAL: w?.realGrams ?? 0.287,
    GRAIN: w?.grainGrams ?? 0.048,
    TROY_OUNCE: 31.1034768,
  } as const
}

/** Units the owner can pick to read the price of fine gold. The Colombian pound (libra) is 500 g. */
export const PRICE_UNITS = {
  GRAM: { label: 'gramo', short: 'g' },
  GRAIN: { label: 'grano', short: 'grano' },
  REAL: { label: 'real', short: 'real' },
  TOMIN: { label: 'tomín', short: 'tomín' },
  CASTELLANO: { label: 'castellano', short: 'castellano' },
  TROY_OUNCE: { label: 'onza troy', short: 'oz' },
  POUND: { label: 'libra (500 g)', short: 'libra' },
} as const
export type PriceUnit = keyof typeof PRICE_UNITS

export function gramsInPriceUnit(unit: PriceUnit, settings: Settings | undefined) {
  return unit === 'POUND' ? 500 : gramsPerUnit(settings)[unit]
}
