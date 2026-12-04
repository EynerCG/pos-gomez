// Vault: gold bought and not yet smelted, by karat and piece by piece.
import { useQuery } from '@tanstack/react-query'
import { Link } from 'react-router-dom'
import { IconBuildingBank } from '@tabler/icons-react'
import { api } from '../api/client'
import { useRates } from '../api/queries'
import type { Line } from '../api/types'
import { useSession } from '../app/session'
import { GOLD_TYPE_LABEL, grams } from '../lib/format'
import { Card, CardHeader, Empty, ErrorNote, Loading, PageHeader, Stat } from '../ui/kit'

interface Balance {
  karatId?: string
  grams?: number
  fineGrams?: number
}
interface VaultItem {
  purchaseId?: string
  purchaseNumber?: string
  line?: Line
}

export default function VaultPage() {
  const { branchId, branchName } = useSession()
  const rates = useRates()
  const balances = useQuery({ queryKey: ['vault', branchId], queryFn: () => api<Balance[]>('GET', '/api/vault', { query: { branchId } }) })
  const items = useQuery({ queryKey: ['vault-items', branchId], queryFn: () => api<VaultItem[]>('GET', '/api/smelting/available', { query: { branchId } }) })
  const code = (karatId?: string) => rates.data?.find((r) => r.karatId === karatId)?.code ?? '—'
  const totalFine = (balances.data ?? []).reduce((s, b) => s + (b.fineGrams ?? 0), 0)
  const totalNet = (balances.data ?? []).reduce((s, b) => s + (b.grams ?? 0), 0)

  return (
    <div className="mx-auto max-w-[1180px]">
      <PageHeader title="Bóveda" subtitle={branchName} />
      {balances.isLoading ? (
        <Loading />
      ) : (
        <>
          <ErrorNote error={balances.error ?? items.error} />
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <Stat label="Oro fino" value={grams(totalFine)} tone="gold" />
            <Stat label="Peso neto" value={grams(totalNet)} />
            {(balances.data ?? []).filter((b) => (b.grams ?? 0) > 0).slice(0, 2).map((b) => (
              <Stat key={b.karatId} label={`Ley ${code(b.karatId)}`} value={grams(b.grams)} hint={`${grams(b.fineGrams)} fino`} />
            ))}
          </div>
          <Card className="mt-5">
            <CardHeader title="Por fundir" />
            {items.data?.length ? (
              <div className="overflow-x-auto border-t border-line">
                <table className="w-full text-sm">
                  <thead className="text-left text-xs uppercase tracking-wide text-ink-3">
                    <tr>
                      <th className="px-5 py-2.5 font-semibold">Comprobante</th>
                      <th className="px-5 py-2.5 font-semibold">Ley</th>
                      <th className="px-5 py-2.5 font-semibold">Tipo</th>
                      <th className="px-5 py-2.5 font-semibold text-right">Neto</th>
                      <th className="px-5 py-2.5 font-semibold text-right">Fino</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-line">
                    {items.data.map((item) => (
                      <tr key={item.line?.id}>
                        <td className="num px-5 py-2.5">{item.purchaseNumber}</td>
                        <td className="px-5 py-2.5 font-semibold">{item.line?.karatCode}</td>
                        <td className="px-5 py-2.5 text-ink-2">{GOLD_TYPE_LABEL[item.line?.goldType ?? 'LOOSE']}</td>
                        <td className="num px-5 py-2.5 text-right">{grams(item.line?.netGrams)}</td>
                        <td className="num px-5 py-2.5 text-right text-gold-ink font-semibold">{grams(item.line?.fineGrams)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            ) : (
              <Empty
                icon={<IconBuildingBank size={20} />}
                title="No hay oro por fundir"
                action={
                  <Link to="/comprar" className="text-sm font-semibold text-emerald-ink hover:underline">
                    Comprar oro
                  </Link>
                }
              >
                El oro comprado aparece aquí hasta que lo pongas en un lote de Fundición.
              </Empty>
            )}
          </Card>
        </>
      )}
    </div>
  )
}
