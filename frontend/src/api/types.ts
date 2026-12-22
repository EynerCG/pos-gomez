// Names for the API shapes. schema.d.ts is generated from the backend OpenAPI:
//   npm run api:types   (with the backend running on http://localhost:8080)
import type { components } from './schema'

type Schemas = components['schemas']

export type LoginResponse = Schemas['LoginResponse']
export type Me = Schemas['Me']
export type Branch = Schemas['Branch']
export type CurrentRate = Schemas['CurrentRateView']
export type Rate = Schemas['RateView']
export type Price = Schemas['PriceView']
export type ReferenceQuote = Schemas['ReferenceQuote']
export type Settings = Schemas['SettingsView']
export type PurchaseBody = Schemas['PurchaseBody']
export type LineBody = Schemas['LineBody']
export type Purchase = Schemas['PurchaseView']
export type Line = Schemas['LineView']
export type Seller = Schemas['SellerView']
export type Receipt = Schemas['ReceiptView']
export type Shift = Schemas['ShiftView']
export type CashMovement = Schemas['CashMovementView']
export type Dashboard = Schemas['DashboardView']
export type ReportView = Schemas['ReportView']

/**
 * The backend always sends every field of these records; OpenAPI marks them optional only because Java records carry
 * no "required" annotation. Figures that need a quote or a sale (margin, market price, profit percent…) can be null.
 */
type Filled<T> = T extends (infer U)[] ? Filled<U>[] : T extends object ? { [K in keyof T]-?: Filled<NonNullable<T[K]>> } : T
type Nullable<T, K extends keyof T> = Omit<T, K> & { [P in K]: T[P] | null }
type AnalyticsKpis = Nullable<
  Filled<Schemas['Kpis']>,
  'averageTicket' | 'paidPerFineGram' | 'marketValue' | 'margin' | 'marginPercent' | 'averageAdjustmentPercent'
>
/** GET /api/dashboard/analytics */
export type Analytics = Omit<Filled<Schemas['Analytics']>, 'current' | 'previous' | 'daily' | 'karats' | 'smelting' | 'currentMarketPrice' | 'topSellers'> & {
  current: AnalyticsKpis
  previous: AnalyticsKpis
  daily: Nullable<Filled<Schemas['DayPoint']>, 'marketPrice'>[]
  karats: Nullable<Filled<Schemas['KaratMix']>, 'paidPerNetGram' | 'marginPercent'>[]
  smelting: Omit<Nullable<Filled<Schemas['Smelting']>, 'averageLossPercent' | 'profitPercent'>, 'lossLots'> & {
    lossLots: Nullable<Filled<Schemas['LossLot']>, 'smeltedAt' | 'createdBy'>[]
  }
  topSellers: Nullable<Filled<Schemas['TopSeller']>, 'lastPurchaseAt'>[]
  currentMarketPrice: number | null
}

export type GoldType = NonNullable<LineBody['goldType']>
export type WeightUnit = NonNullable<LineBody['weightUnit']>
export type DocumentType = NonNullable<Schemas['SellerBody']['documentType']>
export type MovementType = Schemas['MovementBody']['type']

/** GET /api/gold/market and POST /api/gold/market/refresh (cloud only). */
export interface MarketCheck {
  at: string
  gold: { source: string; value: number | null; error: string | null }[]
  trm: { source: string; value: number | null; error: string | null }
  usdPerOunce: number | null
  quote: ReferenceQuote | null
  problem: string | null
}

export type Lot = Schemas['LotView']
export type VaultItem = Schemas['VaultItemView']

export type User = Schemas['UserView']
export type Station = Schemas['StationView']
export type RegisteredStation = Schemas['RegisteredStation']
export type AuditEntry = Schemas['AuditEntry']
export type Karat = Schemas['Karat']
/** Next receipt and lot numbers of the place where the user works. */
export type Numbering = Schemas['Status']

/** GET /api/monitoring (cloud only): what needs a look. */
export interface Monitoring {
  attention: boolean
  startedAt: string
  uptimeMinutes: number
  errorsLastDay: number
  staleAfterHours: number
  stations: { id: string; name: string; lastSyncAt: string | null; hoursWithoutSync: number | null; stale: boolean }[]
  expiredRates: string[]
}
