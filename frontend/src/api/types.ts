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
