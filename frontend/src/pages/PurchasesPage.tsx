// Purchases of the branch, newest first. Each one opens its receipt, to print it again or to void it.
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useInfiniteQuery } from '@tanstack/react-query'
import { IconReceipt, IconSearch } from '@tabler/icons-react'
import { api } from '../api/client'
import type { Purchase } from '../api/types'
import { useSession } from '../app/session'
import { dateTime, grams, money } from '../lib/format'
import { Badge, Button, Card, Empty, Input, PageHeader } from '../ui/kit'
import QueryState from '../ui/QueryState'

const PAGE = 50

export default function PurchasesPage() {
  const { branchId, branchName } = useSession()
  const [text, setText] = useState('')
  const purchases = useInfiniteQuery({
    queryKey: ['purchases', branchId],
    queryFn: ({ pageParam }) => api<Purchase[]>('GET', '/api/purchases', { query: { branchId, limit: PAGE, page: pageParam } }),
    initialPageParam: 0,
    getNextPageParam: (last, pages) => (last.length === PAGE ? pages.length : undefined),
  })
  // A purchase registered between two pages shifts the list, so the same one can come twice.
  const all = [...new Map((purchases.data?.pages.flat() ?? []).map((p) => [p.id, p])).values()]
  const q = text.trim().toLowerCase()
  const shown = q ? all.filter((p) => p.number?.toLowerCase().includes(q)) : all

  return (
    <div className="mx-auto max-w-[1000px]">
      <PageHeader title="Compras" subtitle={branchName} />
      <Card>
        <QueryState
          query={purchases}
          empty={
            !all.length ? (
              <Empty icon={<IconReceipt size={22} />} title="Todavía no hay compras en esta sede">
                Las compras que pagues quedan aquí, con su comprobante.
              </Empty>
            ) : undefined
          }
        >
          <label className="relative block px-5 py-4">
            <span className="sr-only">Buscar por número de comprobante</span>
            <IconSearch size={17} className="pointer-events-none absolute left-8 top-1/2 -translate-y-1/2 text-ink-3" />
            <Input value={text} onChange={(e) => setText(e.target.value)} placeholder="Buscar por número de comprobante" className="w-full pl-9 sm:w-80" />
          </label>
          <div className="overflow-x-auto border-t border-line">
            <table className="w-full whitespace-nowrap text-sm">
              <thead className="text-left text-xs uppercase tracking-wide text-ink-3">
                <tr>
                  <th className="px-5 py-2.5 font-semibold">Comprobante</th>
                  <th className="px-3 py-2.5 font-semibold">Fecha</th>
                  <th className="px-3 py-2.5 font-semibold">Ley</th>
                  <th className="px-3 py-2.5 text-right font-semibold">Neto</th>
                  <th className="px-3 py-2.5 text-right font-semibold">Total</th>
                  <th className="px-5 py-2.5 font-semibold">Estado</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-line">
                {shown.map((p) => (
                  <tr key={p.id}>
                    <td className="px-5 py-2.5">
                      <Link to={`/compras/${p.id}`} className="num font-semibold text-emerald-ink underline underline-offset-2">
                        {p.number}
                      </Link>
                    </td>
                    <td className="px-3 py-2.5">{dateTime(p.createdAt)}</td>
                    <td className="px-3 py-2.5">{[...new Set(p.lines?.map((l) => l.karatCode))].join(', ')}</td>
                    <td className="num px-3 py-2.5 text-right">{grams(p.lines?.reduce((sum, l) => sum + (l.netGrams ?? 0), 0))}</td>
                    <td className="num px-3 py-2.5 text-right font-semibold">{money(p.total?.rounded)}</td>
                    <td className="px-5 py-2.5">{p.status === 'VOIDED' ? <Badge tone="danger">Anulada</Badge> : <Badge tone="ok">Pagada</Badge>}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {!shown.length && <p className="px-5 py-4 text-sm text-ink-2">Ningún comprobante coincide entre las compras cargadas.</p>}
          {purchases.hasNextPage && (
            <div className="border-t border-line p-4 text-center">
              <Button busy={purchases.isFetchingNextPage} onClick={() => purchases.fetchNextPage()}>
                Cargar más antiguas
              </Button>
            </div>
          )}
        </QueryState>
      </Card>
    </div>
  )
}
