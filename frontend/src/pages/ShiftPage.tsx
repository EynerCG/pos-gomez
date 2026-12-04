// Shift and cash: open with the day's float, record cash in and out, and close with the count.
import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { IconArrowDownLeft, IconArrowUpRight, IconCashRegister, IconLock } from '@tabler/icons-react'
import { api } from '../api/client'
import { useCurrentShift } from '../api/queries'
import type { MovementType, Shift } from '../api/types'
import { useSession } from '../app/session'
import { useToast } from '../app/toast'
import { amountError, dateTime, money, parsePesos, time } from '../lib/format'
import { Badge, Button, Card, CardHeader, cx, Empty, ErrorNote, Field, Input, Loading, PageHeader, Stat } from '../ui/kit'

/** Movements of a purchase carry its internal id as reference: it means nothing to the cashier. */
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-/i

const MOVEMENT_LABEL: Record<MovementType, string> = {
  PURCHASE_PAYMENT: 'Pago de compra',
  PURCHASE_VOID_RETURN: 'Devolución por anulación',
  CASH_IN: 'Entrada de efectivo',
  CASH_OUT: 'Salida de efectivo',
}

function OpenShift({ branchId }: { branchId?: string }) {
  const [cash, setCash] = useState('')
  const [tried, setTried] = useState(false)
  const queries = useQueryClient()
  const notify = useToast()
  const error = amountError(cash, 'pesos')
  const open = useMutation({
    mutationFn: () => api<Shift>('POST', '/api/shifts/open', { body: { branchId, openingCash: parsePesos(cash) } }),
    onSuccess: () => {
      notify('Turno abierto')
      queries.invalidateQueries({ queryKey: ['shift'] })
    },
  })
  return (
    <Card className="max-w-lg">
      <Empty icon={<IconCashRegister size={24} />} title="No hay turno abierto" />
      <form
        className="flex flex-col gap-3 px-6 pb-6"
        noValidate
        onSubmit={(e) => {
          e.preventDefault()
          setTried(true)
          if (!error && branchId) open.mutate()
        }}
      >
        <Field label="Efectivo inicial (pesos)" error={(tried || cash) && error ? error : null} hint={!error && cash ? money(parsePesos(cash)) : undefined}>
          <Input autoFocus inputMode="numeric" value={cash} onChange={(e) => setCash(e.target.value)} placeholder="5.000.000" className="num text-lg h-12" />
        </Field>
        <ErrorNote error={open.error} />
        <Button type="submit" variant="primary" busy={open.isPending} disabled={!!error || !branchId}>
          Abrir turno
        </Button>
      </form>
    </Card>
  )
}

function Movement({ branchId }: { branchId?: string }) {
  const [type, setType] = useState<'CASH_IN' | 'CASH_OUT'>('CASH_IN')
  const [amount, setAmount] = useState('')
  const [note, setNote] = useState('')
  const [tried, setTried] = useState(false)
  const queries = useQueryClient()
  const notify = useToast()
  const amountProblem = amountError(amount, 'pesos')
  const noteProblem = note.trim() ? null : 'Escribe el motivo.'
  const move = useMutation({
    mutationFn: () => api('POST', '/api/shifts/current/movements', { body: { branchId, type, amount: parsePesos(amount), note: note.trim() } }),
    onSuccess: () => {
      notify(type === 'CASH_IN' ? 'Entrada registrada' : 'Salida registrada')
      setAmount('')
      setNote('')
      setTried(false)
      queries.invalidateQueries({ queryKey: ['shift'] })
    },
  })
  return (
    <Card>
      <CardHeader title="Entrada o salida de efectivo" />
      <form
        className="flex flex-col gap-3 px-5 pb-5"
        noValidate
        onSubmit={(e) => {
          e.preventDefault()
          setTried(true)
          if (!amountProblem && !noteProblem) move.mutate()
        }}
      >
        <div className="grid grid-cols-2 gap-2">
          {(['CASH_IN', 'CASH_OUT'] as const).map((t) => (
            <button
              key={t}
              type="button"
              onClick={() => setType(t)}
              className={cx(
                'flex items-center justify-center gap-2 rounded-lg border h-10 text-sm font-semibold',
                type === t ? (t === 'CASH_IN' ? 'border-ok bg-ok-soft text-ok' : 'border-danger bg-danger-soft text-danger') : 'border-line-strong text-ink-2',
              )}
            >
              {t === 'CASH_IN' ? <IconArrowDownLeft size={17} /> : <IconArrowUpRight size={17} />}
              {t === 'CASH_IN' ? 'Entrada' : 'Salida'}
            </button>
          ))}
        </div>
        <Field label="Valor" error={(tried || amount) && amountProblem ? amountProblem : null}>
          <Input inputMode="numeric" value={amount} onChange={(e) => setAmount(e.target.value)} className="num" placeholder="200.000" />
        </Field>
        <Field label="Motivo" error={tried ? noteProblem : null}>
          <Input value={note} onChange={(e) => setNote(e.target.value)} placeholder="Pago de arriendo" />
        </Field>
        <ErrorNote error={move.error} />
        <Button type="submit" busy={move.isPending}>
          Registrar
        </Button>
      </form>
    </Card>
  )
}

function CloseShift({ shift, branchId }: { shift: Shift; branchId?: string }) {
  const [counted, setCounted] = useState('')
  const queries = useQueryClient()
  const notify = useToast()
  const [tried, setTried] = useState(false)
  const problem = amountError(counted, 'pesos', { allowZero: true })
  const value = problem ? null : parsePesos(counted)
  const difference = value == null ? null : value - (shift.expectedCash ?? 0)
  const close = useMutation({
    mutationFn: () => api<Shift>('POST', '/api/shifts/current/close', { body: { branchId, countedCash: value } }),
    onSuccess: (closed) => {
      notify(closed.difference === 0 ? 'Turno cerrado: caja cuadrada' : `Turno cerrado con diferencia de ${money(closed.difference)}`)
      queries.invalidateQueries({ queryKey: ['shift'] })
      queries.invalidateQueries({ queryKey: ['shift-history'] })
    },
  })
  return (
    <Card>
      <CardHeader title="Cerrar turno" />
      <form
        className="flex flex-col gap-3 px-5 pb-5"
        noValidate
        onSubmit={(e) => {
          e.preventDefault()
          setTried(true)
          if (!problem) close.mutate()
        }}
      >
        <Field label="Efectivo contado" error={(tried || counted) && problem ? problem : null}>
          <Input inputMode="numeric" value={counted} onChange={(e) => setCounted(e.target.value)} className="num" placeholder="0" />
        </Field>
        {difference != null && (
          <div className={cx('rounded-lg px-3 py-2 text-sm font-semibold', difference === 0 ? 'bg-ok-soft text-ok' : 'bg-warn-soft text-warn')}>
            {difference === 0 ? 'La caja cuadra' : `${difference > 0 ? 'Sobran' : 'Faltan'} ${money(Math.abs(difference))}`}
          </div>
        )}
        <ErrorNote error={close.error} />
        <Button type="submit" variant="primary" icon={<IconLock size={17} />} busy={close.isPending}>
          Cerrar turno
        </Button>
      </form>
    </Card>
  )
}

export default function ShiftPage() {
  const { branchId, branchName } = useSession()
  const shift = useCurrentShift(branchId)
  const history = useQuery({
    queryKey: ['shift-history', branchId],
    queryFn: () => api<Shift[]>('GET', '/api/shifts', { query: { branchId, limit: 10 } }),
  })

  if (shift.isLoading) return <Loading />
  const s = shift.data
  const movements = [...(s?.movements ?? [])].reverse()

  return (
    <div className="mx-auto max-w-[1180px]">
      <PageHeader title="Turno y caja" subtitle={branchName} />
      <ErrorNote error={shift.error} />
      {!s ? (
        <OpenShift branchId={branchId} />
      ) : (
        <div className="grid gap-5 lg:grid-cols-[minmax(0,1fr)_340px] items-start">
          <div className="flex flex-col gap-5">
            <div className="grid grid-cols-[repeat(auto-fit,minmax(12rem,1fr))] gap-3">
              <Stat label="Efectivo inicial" value={money(s.openingCash)} hint={`Abierto ${dateTime(s.openedAt)}`} />
              <Stat label="Efectivo esperado" value={money(s.expectedCash)} tone="gold" />
              <Stat label="Movimientos" value={s.movements?.length ?? 0} />
            </div>
            <Card>
              <CardHeader title="Movimientos del turno" />
              {movements.length ? (
                <ul className="divide-y divide-line border-t border-line">
                  {movements.map((m) => {
                    const out = m.type === 'PURCHASE_PAYMENT' || m.type === 'CASH_OUT'
                    return (
                      <li key={m.id} className="flex items-center gap-3 px-5 py-3 text-sm">
                        <span className={cx('grid place-items-center size-8 rounded-lg', out ? 'bg-danger-soft text-danger' : 'bg-ok-soft text-ok')}>
                          {out ? <IconArrowUpRight size={17} /> : <IconArrowDownLeft size={17} />}
                        </span>
                        <div className="min-w-0 flex-1">
                          <div className="font-semibold">{MOVEMENT_LABEL[m.type!]}</div>
                          <div className="text-ink-3 text-xs truncate">
                            {time(m.createdAt)} {m.reference && !UUID.test(m.reference) ? `· ${m.reference}` : ''} {m.note ? `· ${m.note}` : ''}
                          </div>
                        </div>
                        <span className={cx('num font-semibold', out ? 'text-danger' : 'text-ok')}>
                          {out ? '−' : '+'}
                          {money(m.amount)}
                        </span>
                      </li>
                    )
                  })}
                </ul>
              ) : (
                <p className="px-5 pb-5 text-sm text-ink-2">Todavía no hay movimientos.</p>
              )}
            </Card>
          </div>
          <div className="flex flex-col gap-5">
            <Movement branchId={branchId} />
            <CloseShift shift={s} branchId={branchId} />
          </div>
        </div>
      )}

      <Card className="mt-6">
        <CardHeader title="Turnos anteriores" />
        {history.data?.filter((h) => h.status === 'CLOSED').length ? (
          <div className="overflow-x-auto border-t border-line">
            <table className="w-full text-sm">
              <thead className="text-left text-xs uppercase tracking-wide text-ink-3">
                <tr>
                  <th className="px-5 py-2.5 font-semibold">Cierre</th>
                  <th className="px-5 py-2.5 font-semibold text-right">Esperado</th>
                  <th className="px-5 py-2.5 font-semibold text-right">Contado</th>
                  <th className="px-5 py-2.5 font-semibold text-right">Diferencia</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-line">
                {history.data
                  .filter((h) => h.status === 'CLOSED')
                  .map((h) => (
                    <tr key={h.id}>
                      <td className="px-5 py-2.5">{dateTime(h.closedAt)}</td>
                      <td className="num px-5 py-2.5 text-right">{money(h.expectedCash)}</td>
                      <td className="num px-5 py-2.5 text-right">{money(h.countedCash)}</td>
                      <td className="px-5 py-2.5 text-right">
                        <Badge tone={h.difference === 0 ? 'ok' : 'warn'}>{h.difference === 0 ? 'Cuadró' : money(h.difference)}</Badge>
                      </td>
                    </tr>
                  ))}
              </tbody>
            </table>
          </div>
        ) : (
          <p className="px-5 pb-5 text-sm text-ink-2">Aún no hay turnos cerrados.</p>
        )}
      </Card>
    </div>
  )
}
