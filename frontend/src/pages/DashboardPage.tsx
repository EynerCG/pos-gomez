// The day at a glance: purchases, cash in shifts, gold in the vault by karat and the last smelting lot.
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { useQuery } from '@tanstack/react-query'
import { IconCashRegister, IconScale } from '@tabler/icons-react'
import { api } from '../api/client'
import type { Dashboard } from '../api/types'
import { useSession } from '../app/session'
import { grams, money, number, today } from '../lib/format'
import { Badge, Card, CardHeader, ErrorNote, Input, Loading, PageHeader, Stat } from '../ui/kit'

const LOT_STATUS = { IN_CRUCIBLE: 'En el crisol', SMELTED: 'Fundido', ASSAYED: 'Ensayado', SOLD: 'Vendido', CANCELLED: 'Cancelado' } as const

export default function DashboardPage() {
  const { branchId, branchName, isOwner } = useSession()
  const [day, setDay] = useState(today)
  const [allBranches, setAllBranches] = useState(false)
  const dashboard = useQuery({
    queryKey: ['dashboard', allBranches ? 'all' : branchId, day],
    queryFn: () => api<Dashboard>('GET', '/api/dashboard', { query: { branchId: allBranches ? undefined : branchId, day } }),
  })
  const d = dashboard.data
  const vault = d?.vault ?? []
  const maxFine = Math.max(1, ...vault.map((v) => v.fineGrams ?? 0))

  return (
    <div className="mx-auto max-w-[1180px]">
      <PageHeader
        title="Tablero"
        subtitle={allBranches ? 'Todas las sedes' : branchName}
        actions={
          <>
            {isOwner && (
              <label className="flex items-center gap-2 text-sm text-ink-2 mr-2">
                <input type="checkbox" checked={allBranches} onChange={(e) => setAllBranches(e.target.checked)} className="size-4 accent-[var(--c-primary)]" />
                Todas las sedes
              </label>
            )}
            <Input type="date" value={day} max={today()} onChange={(e) => setDay(e.target.value)} />
          </>
        }
      />
      {dashboard.isLoading ? (
        <Loading />
      ) : dashboard.error ? (
        <ErrorNote error={dashboard.error} />
      ) : (
        <>
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <Stat label="Pagado en compras" value={money(d?.purchases?.paid)} tone="gold" hint={`${d?.purchases?.count ?? 0} compras${d?.purchases?.voided ? ` · ${d.purchases.voided} anuladas` : ''}`} />
            <Stat label="Oro fino comprado" value={grams(d?.purchases?.fineGrams)} hint={`Neto ${grams(d?.purchases?.netGrams)}`} />
            <Stat label="Efectivo en turnos" value={money(d?.cash?.expectedCash)} hint={`${d?.cash?.openShifts ?? 0} turno(s) abierto(s)`} />
            <Stat label="Oro fino en bóveda" value={grams(vault.reduce((s, v) => s + (v.fineGrams ?? 0), 0))} />
          </div>

          <div className="mt-5 grid gap-5 lg:grid-cols-[minmax(0,1.5fr)_minmax(0,1fr)]">
            <Card>
              <CardHeader title="Bóveda por ley" hint="Gramos netos y oro fino que hay ahora." action={<Link to="/boveda" className="text-sm font-semibold text-emerald-ink hover:underline">Ver bóveda</Link>} />
              {vault.length ? (
                <ul className="flex flex-col gap-3 px-5 pb-5">
                  {vault.map((v) => (
                    <li key={v.karatId}>
                      <div className="flex justify-between text-sm mb-1">
                        <span className="font-bold">{v.karatCode}</span>
                        <span className="num text-ink-2">
                          {grams(v.grams)} · <b className="text-gold-ink">{grams(v.fineGrams)} fino</b>
                        </span>
                      </div>
                      <div className="h-2.5 rounded-full bg-surface-2 overflow-hidden">
                        <div className="h-full rounded-full bg-gold" style={{ width: `${((v.fineGrams ?? 0) / maxFine) * 100}%` }} />
                      </div>
                    </li>
                  ))}
                </ul>
              ) : (
                <p className="px-5 pb-5 text-sm text-ink-2">La bóveda está vacía.</p>
              )}
            </Card>

            <div className="flex flex-col gap-5">
              <Card>
                <CardHeader title="Último lote de fundición" />
                {d?.lastLot ? (
                  <div className="px-5 pb-5 text-sm flex flex-col gap-2">
                    <div className="flex items-center justify-between">
                      <span className="num font-bold">{d.lastLot.number}</span>
                      <Badge tone="emerald">{LOT_STATUS[d.lastLot.status!]}</Badge>
                    </div>
                    {d.lastLot.lossPercent != null && (
                      <div className="flex justify-between">
                        <span className="text-ink-2">Merma</span>
                        <Badge tone={d.lastLot.lossAboveTolerance ? 'danger' : 'ok'}>{number(d.lastLot.lossPercent)} %</Badge>
                      </div>
                    )}
                    {d.lastLot.profit != null && (
                      <div className="flex justify-between">
                        <span className="text-ink-2">Ganancia</span>
                        <span className="num font-semibold text-gold-ink">{money(d.lastLot.profit)}</span>
                      </div>
                    )}
                  </div>
                ) : (
                  <p className="px-5 pb-5 text-sm text-ink-2">Todavía no hay lotes.</p>
                )}
              </Card>
              <Card className="p-5">
                <div className="font-bold mb-3">Accesos rápidos</div>
                <div className="grid grid-cols-2 gap-2">
                  <Link to="/comprar" className="flex flex-col gap-1 rounded-xl bg-nav p-4 text-nav-ink hover:bg-nav-2">
                    <IconScale className="text-gold" />
                    <span className="font-bold text-white">Comprar oro</span>
                  </Link>
                  <Link to="/turno" className="flex flex-col gap-1 rounded-xl border border-line-strong p-4 hover:border-gold">
                    <IconCashRegister className="text-emerald-ink" />
                    <span className="font-bold">Turno y caja</span>
                  </Link>
                </div>
              </Card>
            </div>
          </div>
        </>
      )}
    </div>
  )
}
