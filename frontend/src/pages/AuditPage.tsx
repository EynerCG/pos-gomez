// Audit log (owner only): who did what and when, newest first.
import { useInfiniteQuery, useQuery } from '@tanstack/react-query'
import { IconHistory } from '@tabler/icons-react'
import { api } from '../api/client'
import type { AuditEntry, User } from '../api/types'
import { useSession } from '../app/session'
import { dateTime } from '../lib/format'
import { Button, Card, Empty, PageHeader } from '../ui/kit'
import QueryState from '../ui/QueryState'

const PAGE = 100

const ACTION: Record<string, string> = {
  REGISTER_PURCHASE: 'Compra registrada',
  VOID_PURCHASE: 'Compra anulada',
  OPEN_SHIFT: 'Turno abierto',
  CLOSE_SHIFT: 'Turno cerrado',
  CASH_IN: 'Entrada de efectivo',
  CASH_OUT: 'Salida de efectivo',
  CREATE_SELLER: 'Vendedor creado',
  UPDATE_SELLER: 'Vendedor corregido',
  MERGE_SELLERS: 'Vendedores unidos',
  CREATE_LOT: 'Lote enviado al crisol',
  SMELT_LOT: 'Lote fundido',
  CORRECT_GRAIN: 'Peso del grano corregido',
  ASSAY_LOT: 'Ensayo registrado',
  SELL_LOT: 'Lote vendido',
  CANCEL_LOT: 'Lote anulado',
  SET_RATE: 'Base cambiada',
  REGISTER_QUOTE: 'Cotización registrada',
  CREATE_KARAT: 'Ley creada',
  UPDATE_KARAT: 'Ley cambiada',
  UPDATE_SETTINGS: 'Ajustes cambiados',
  SET_RECEIPT_NUMBER: 'Numeración cambiada',
  REPAIR_RECEIPT_NUMBERS: 'Numeración reparada',
  CREATE_BRANCH: 'Sede creada',
  UPDATE_BRANCH: 'Sede cambiada',
  CREATE_USER: 'Usuario creado',
  ACTIVATE_USER: 'Usuario activado',
  DEACTIVATE_USER: 'Usuario desactivado',
  CHANGE_PASSWORD: 'Contraseña cambiada',
  RESET_PASSWORD: 'Contraseña nueva dada por el dueño',
  REGISTER_STATION: 'Caja registrada',
  REVOKE_STATION: 'Caja desautorizada',
  SET_UP_OWNER: 'Dueño inicial creado',
}

export default function AuditPage() {
  const { branches } = useSession()
  const users = useQuery({ queryKey: ['users'], queryFn: () => api<User[]>('GET', '/api/users') })
  const log = useInfiniteQuery({
    queryKey: ['audit'],
    queryFn: ({ pageParam }) => api<AuditEntry[]>('GET', '/api/audit', { query: { limit: PAGE, page: pageParam } }),
    initialPageParam: 0,
    getNextPageParam: (last, pages) => (last.length === PAGE ? pages.length : undefined),
  })
  const rows = [...new Map((log.data?.pages.flat() ?? []).map((e) => [e.id, e])).values()]
  return (
    <div className="mx-auto max-w-[1100px]">
      <PageHeader title="Auditoría" subtitle="Quién hizo qué y cuándo" />
      <Card>
        <QueryState query={log} empty={!rows.length ? <Empty icon={<IconHistory size={22} />} title="Todavía no hay registros" /> : undefined}>
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead className="text-left text-xs uppercase tracking-wide text-ink-3">
                <tr>
                  <th className="px-5 py-2.5 font-semibold">Fecha</th>
                  <th className="px-3 py-2.5 font-semibold">Usuario</th>
                  <th className="px-3 py-2.5 font-semibold">Acción</th>
                  <th className="px-3 py-2.5 font-semibold">Detalle</th>
                  <th className="px-5 py-2.5 font-semibold">Sede</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-line">
                {rows.map((e) => (
                  <tr key={e.id} className="align-top">
                    <td className="whitespace-nowrap px-5 py-2.5">{dateTime(e.occurredAt)}</td>
                    <td className="whitespace-nowrap px-3 py-2.5">{e.userId ? (users.data?.find((u) => u.id === e.userId)?.name ?? '—') : 'Sistema'}</td>
                    <td className="whitespace-nowrap px-3 py-2.5 font-semibold">{ACTION[e.action ?? ''] ?? e.action}</td>
                    <td className="min-w-64 px-3 py-2.5 text-ink-2 [overflow-wrap:anywhere]">{e.detail}</td>
                    <td className="whitespace-nowrap px-5 py-2.5 text-ink-2">{branches.find((b) => b.id === e.branchId)?.name ?? '—'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          {log.hasNextPage && (
            <div className="border-t border-line p-4 text-center">
              <Button busy={log.isFetchingNextPage} onClick={() => log.fetchNextPage()}>
                Cargar más antiguos
              </Button>
            </div>
          )}
        </QueryState>
      </Card>
    </div>
  )
}
