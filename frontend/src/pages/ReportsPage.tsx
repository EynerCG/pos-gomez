// Reports by date range: totals per karat on screen and the full workbook in Excel.
import { useState } from 'react'
import { useMutation, useQuery } from '@tanstack/react-query'
import { IconFileSpreadsheet } from '@tabler/icons-react'
import { api, download } from '../api/client'
import type { ReportView } from '../api/types'
import { useSession } from '../app/session'
import { GOLD_TYPE_LABEL, grams, money, today } from '../lib/format'
import { Button, Card, CardHeader, ErrorNote, Field, Input, Loading, PageHeader, Stat } from '../ui/kit'

const firstOfMonth = () => `${today().slice(0, 8)}01`

export default function ReportsPage() {
  const { branchId, branchName, isOwner } = useSession()
  const [from, setFrom] = useState(firstOfMonth)
  const [to, setTo] = useState(today)
  const [allBranches, setAllBranches] = useState(false)
  const rangeProblem = !from || !to ? 'Elige las dos fechas.' : from > to ? '«Desde» no puede ser posterior a «Hasta».' : null
  const query = { from, to, branchId: allBranches ? undefined : branchId }
  const report = useQuery({
    queryKey: ['report', query],
    queryFn: () => api<ReportView>('GET', '/api/reports/summary', { query }),
    enabled: !rangeProblem,
  })
  const excel = useMutation({ mutationFn: () => download('/api/reports/export.xlsx', query, `compras-${from}-a-${to}.xlsx`) })
  const r = report.data

  return (
    <div className="mx-auto max-w-[1180px]">
      <PageHeader
        title="Reportes"
        subtitle={allBranches ? 'Todas las sedes' : branchName}
        actions={
          <Button variant="primary" icon={<IconFileSpreadsheet size={18} />} busy={excel.isPending} disabled={!!rangeProblem} onClick={() => excel.mutate()}>
            Descargar Excel
          </Button>
        }
      />
      <Card className="p-5 mb-5">
        <div className="flex flex-wrap items-end gap-4">
          <Field label="Desde" error={rangeProblem}>
            <Input type="date" value={from} max={to || today()} onChange={(e) => setFrom(e.target.value)} />
          </Field>
          <Field label="Hasta">
            <Input type="date" value={to} min={from || undefined} max={today()} onChange={(e) => setTo(e.target.value)} />
          </Field>
          {isOwner && (
            <label className="flex items-center gap-2 text-sm text-ink-2 h-10">
              <input type="checkbox" checked={allBranches} onChange={(e) => setAllBranches(e.target.checked)} className="size-4 accent-[var(--c-primary)]" />
              Todas las sedes
            </label>
          )}
        </div>
      </Card>
      <ErrorNote error={report.error ?? excel.error} />
      {report.isLoading ? (
        <Loading />
      ) : (
        r && (
          <>
            <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
              <Stat label="Compras" value={r.totals?.purchases ?? 0} hint={r.totals?.voided ? `${r.totals.voided} anuladas` : undefined} />
              <Stat label="Pagado" value={money(r.totals?.paid)} tone="gold" />
              <Stat label="Peso neto" value={grams(r.totals?.netGrams)} />
              <Stat label="Oro fino" value={grams(r.totals?.fineGrams)} />
            </div>
            <Card className="mt-5">
              <CardHeader title="Resumen por ley y tipo de oro" />
              <div className="overflow-x-auto border-t border-line">
                <table className="w-full text-sm">
                  <thead className="text-left text-xs uppercase tracking-wide text-ink-3">
                    <tr>
                      <th className="px-5 py-2.5 font-semibold">Ley</th>
                      <th className="px-5 py-2.5 font-semibold">Tipo</th>
                      <th className="px-5 py-2.5 font-semibold text-right">Compras</th>
                      <th className="px-5 py-2.5 font-semibold text-right">Neto</th>
                      <th className="px-5 py-2.5 font-semibold text-right">Fino</th>
                      <th className="px-5 py-2.5 font-semibold text-right">Valor</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-line">
                    {(r.karatTotals ?? []).map((k) => (
                      <tr key={`${k.karatCode}-${k.goldType}`}>
                        <td className="px-5 py-2.5 font-bold">{k.karatCode}</td>
                        <td className="px-5 py-2.5 text-ink-2">{GOLD_TYPE_LABEL[k.goldType ?? 'LOOSE']}</td>
                        <td className="num px-5 py-2.5 text-right">{k.lines}</td>
                        <td className="num px-5 py-2.5 text-right">{grams(k.netGrams)}</td>
                        <td className="num px-5 py-2.5 text-right text-gold-ink">{grams(k.fineGrams)}</td>
                        <td className="num px-5 py-2.5 text-right font-semibold">{money(k.value)}</td>
                      </tr>
                    ))}
                    {!r.karatTotals?.length && (
                      <tr>
                        <td colSpan={6} className="px-5 py-6 text-center text-ink-2">
                          No hay compras en este rango.
                        </td>
                      </tr>
                    )}
                  </tbody>
                </table>
              </div>
            </Card>
          </>
        )
      )}
    </div>
  )
}
