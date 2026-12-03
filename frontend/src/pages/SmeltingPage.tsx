// Smelting lots: what went into the crucible, the loss, the assay and the sale. For now this screen lists
// the lots; building and closing them from here comes in the next iteration (the API already supports it).
import { useQuery } from '@tanstack/react-query'
import { IconFlame } from '@tabler/icons-react'
import { api } from '../api/client'
import { useSession } from '../app/session'
import { dateTime, grams, money, number } from '../lib/format'
import { Badge, Card, CardHeader, Empty, ErrorNote, Loading, PageHeader } from '../ui/kit'

interface Lot {
  id?: string
  number?: string
  status?: 'IN_CRUCIBLE' | 'SMELTED' | 'ASSAYED' | 'SOLD' | 'CANCELLED'
  inputGrams?: number
  estimatedFineGrams?: number
  cost?: number
  lossPercent?: number
  lossAboveTolerance?: boolean
  fineGrams?: number
  profit?: number
  createdAt?: string
}

const STATUS = {
  IN_CRUCIBLE: { label: 'En el crisol', tone: 'gold' },
  SMELTED: { label: 'Fundido', tone: 'emerald' },
  ASSAYED: { label: 'Ensayado', tone: 'emerald' },
  SOLD: { label: 'Vendido', tone: 'ok' },
  CANCELLED: { label: 'Cancelado', tone: 'neutral' },
} as const

export default function SmeltingPage() {
  const { branchId, branchName } = useSession()
  const lots = useQuery({ queryKey: ['lots', branchId], queryFn: () => api<Lot[]>('GET', '/api/smelting/lots', { query: { branchId, limit: 30 } }) })

  return (
    <div className="mx-auto max-w-[1180px]">
      <PageHeader title="Fundición" subtitle={branchName} />
      {lots.isLoading ? (
        <Loading />
      ) : (
        <Card>
          <CardHeader title="Lotes" hint="Del crisol a la venta en la fundidora o C.I." />
          <ErrorNote error={lots.error} />
          {lots.data?.length ? (
            <div className="overflow-x-auto border-t border-line">
              <table className="w-full text-sm">
                <thead className="text-left text-xs uppercase tracking-wide text-ink-3">
                  <tr>
                    <th className="px-5 py-2.5 font-semibold">Lote</th>
                    <th className="px-5 py-2.5 font-semibold">Estado</th>
                    <th className="px-5 py-2.5 font-semibold text-right">Entró</th>
                    <th className="px-5 py-2.5 font-semibold text-right">Costo</th>
                    <th className="px-5 py-2.5 font-semibold text-right">Merma</th>
                    <th className="px-5 py-2.5 font-semibold text-right">Ganancia</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {lots.data.map((lot) => (
                    <tr key={lot.id}>
                      <td className="px-5 py-2.5">
                        <div className="num font-bold">{lot.number}</div>
                        <div className="text-xs text-ink-3">{dateTime(lot.createdAt)}</div>
                      </td>
                      <td className="px-5 py-2.5">
                        <Badge tone={STATUS[lot.status ?? 'IN_CRUCIBLE'].tone}>{STATUS[lot.status ?? 'IN_CRUCIBLE'].label}</Badge>
                      </td>
                      <td className="num px-5 py-2.5 text-right">{grams(lot.inputGrams)}</td>
                      <td className="num px-5 py-2.5 text-right">{money(lot.cost)}</td>
                      <td className="px-5 py-2.5 text-right">
                        {lot.lossPercent != null ? <Badge tone={lot.lossAboveTolerance ? 'danger' : 'ok'}>{number(lot.lossPercent)} %</Badge> : '—'}
                      </td>
                      <td className="num px-5 py-2.5 text-right font-semibold text-gold-ink">{money(lot.profit)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <Empty icon={<IconFlame size={24} />} title="Todavía no hay lotes">
              Cuando juntes oro de la bóveda para fundir, los lotes aparecen aquí con su merma y su ganancia.
            </Empty>
          )}
        </Card>
      )}
    </div>
  )
}
