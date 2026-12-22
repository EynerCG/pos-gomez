// Shift and cash: open with the day's float, see where the cash stands and every movement with its running
// balance, record cash in and out, and close with the count.
import { useMemo, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  IconCashRegister,
  IconCircleMinus,
  IconCirclePlus,
  IconDownload,
  IconHistory,
  IconInfoCircle,
  IconLock,
  IconSearch,
  IconShieldCheck,
  IconUser,
} from '@tabler/icons-react'
import { api } from '../api/client'
import { useCurrentShift } from '../api/queries'
import type { MovementType, Shift } from '../api/types'
import { useSession } from '../app/session'
import { useToast } from '../app/toast'
import { amountError, dateTime, money, parsePesos, time } from '../lib/format'

/** "07:01 p. m." when the shift opened today; "ayer, 07:01 p. m." or the date when it is older. */
function openedSince(iso?: string) {
  if (!iso) return '—'
  const day = (d: Date) => d.toLocaleDateString('es-CO', { timeZone: 'America/Bogota' })
  const at = new Date(iso)
  const now = new Date()
  if (day(at) === day(now)) return time(iso)
  if (day(at) === day(new Date(now.getTime() - 86_400_000))) return `ayer, ${time(iso)}`
  return dateTime(iso)
}
import { ConfirmDialog, Dialog } from '../ui/Drawer'
import { Badge, Button, Card, cx, Empty, ErrorNote, Field, Input, Loading, PageHeader, Select } from '../ui/kit'

type Movement = NonNullable<Shift['movements']>[number]

const MOVEMENT_LABEL: Record<MovementType, string> = {
  PURCHASE_PAYMENT: 'Pago de compra',
  PURCHASE_VOID_RETURN: 'Devolución por anulación',
  CASH_IN: 'Entrada de efectivo',
  CASH_OUT: 'Salida de efectivo',
}

const REASONS = {
  CASH_IN: ['Aporte del dueño', 'Préstamo', 'Sencillo para cambio', 'Otro'],
  CASH_OUT: ['Retiro del dueño', 'Gasto del local', 'Consignación al banco', 'Otro'],
} as const

/** Money that comes into the drawer; everything else goes out of it. */
const isIn = (m: Movement) => m.type === 'CASH_IN' || m.type === 'PURCHASE_VOID_RETURN'

const zone = 'America/Bogota'
const dayAndTime = (iso?: string) =>
  iso ? `${new Date(iso).toLocaleDateString('es-CO', { timeZone: zone, day: 'numeric', month: 'short' }).replace('.', '')} · ${time(iso)}` : '—'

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

function CashPosition({ shift }: { shift: Shift }) {
  const [how, setHow] = useState(false)
  const movements = shift.movements ?? []
  const ins = movements.filter(isIn).reduce((sum, m) => sum + (m.amount ?? 0), 0)
  const outs = movements.filter((m) => !isIn(m)).reduce((sum, m) => sum + (m.amount ?? 0), 0)
  const rows = [
    { label: 'Base inicial', tag: 'Suma', value: money(shift.openingCash), tone: '' },
    { label: 'Entradas', tag: 'Suma', value: `+${money(ins)}`, tone: 'text-ok' },
    { label: 'Pagos y salidas', tag: 'Resta', value: `− ${money(outs)}`, tone: 'text-danger' },
  ]
  return (
    <Card className="p-5">
      <div className="mb-3 flex items-center justify-between gap-3">
        <h2 className="text-lg font-bold">Posición de caja</h2>
        <button type="button" onClick={() => setHow((v) => !v)} className="text-sm font-semibold text-emerald-ink underline underline-offset-2 hover:text-primary">
          {how ? 'Ocultar' : 'Ver cómo se calcula'}
        </button>
      </div>
      <div className="grid gap-4 sm:grid-cols-[minmax(0,1fr)_minmax(0,1.3fr)] sm:items-center">
        <div className="sm:border-r sm:border-line sm:pr-5">
          <div className="text-xs font-semibold uppercase tracking-wide text-ink-2">Efectivo esperado</div>
          <div className="num mt-1 text-[32px] font-bold leading-tight">{money(shift.expectedCash)}</div>
          <div className="text-sm text-ink-2">Saldo calculado del turno</div>
        </div>
        <div className="divide-y divide-line text-sm">
          {rows.map((r) => (
            <div key={r.label} className="flex items-center gap-3 py-2">
              <span className="flex-1">{r.label}</span>
              <span className="rounded bg-surface-2 px-1.5 py-0.5 text-[11px] font-semibold uppercase text-ink-2">{r.tag}</span>
              <span className={cx('num w-36 text-right font-bold', r.tone)}>{r.value}</span>
            </div>
          ))}
        </div>
      </div>
      {how && <p className="mt-3 rounded-lg bg-surface-2 px-3 py-2 text-sm text-ink-2">Base inicial + entradas − pagos y salidas = efectivo esperado.</p>}
    </Card>
  )
}

function downloadCsv(rows: { m: Movement; balance: number }[]) {
  const cell = (v: string | number | undefined | null) => `"${String(v ?? '').replace(/"/g, '""')}"`
  const lines = [
    ['Fecha y hora', 'Descripción', 'Detalle', 'Referencia', 'Entrada', 'Salida', 'Saldo'].map(cell).join(';'),
    ...rows.map(({ m, balance }) =>
      [dateTime(m.createdAt), MOVEMENT_LABEL[m.type!], m.sellerName ?? m.note, m.purchaseNumber, isIn(m) ? m.amount : '', isIn(m) ? '' : m.amount, balance]
        .map(cell)
        .join(';'),
    ),
  ]
  const blob = new Blob(['﻿' + lines.join('\r\n')], { type: 'text/csv;charset=utf-8' })
  const link = document.createElement('a')
  link.href = URL.createObjectURL(blob)
  link.download = `movimientos-turno-${new Date().toISOString().slice(0, 10)}.csv`
  link.click()
  URL.revokeObjectURL(link.href)
}

function Movements({ shift }: { shift: Shift }) {
  const [filter, setFilter] = useState<'ALL' | 'IN' | 'OUT'>('ALL')
  const [searching, setSearching] = useState(false)
  const [query, setQuery] = useState('')
  // Running balance in time order, shown newest first.
  const rows = useMemo(() => {
    let balance = shift.openingCash ?? 0
    return [...(shift.movements ?? [])]
      .sort((a, b) => (a.createdAt ?? '').localeCompare(b.createdAt ?? ''))
      .map((m) => {
        balance += isIn(m) ? (m.amount ?? 0) : -(m.amount ?? 0)
        return { m, balance }
      })
      .reverse()
  }, [shift])
  const q = query.trim().toLowerCase()
  const shown = rows.filter(
    ({ m }) =>
      (filter === 'ALL' || (filter === 'IN') === isIn(m)) &&
      (!q || [MOVEMENT_LABEL[m.type!], m.note, m.sellerName, m.purchaseNumber].some((t) => t?.toLowerCase().includes(q))),
  )
  const last = rows[0]?.m.createdAt

  return (
    <Card>
      <div className="flex flex-wrap items-center justify-between gap-3 px-5 pt-4 pb-3">
        <div>
          <h2 className="text-lg font-bold">Movimientos</h2>
          <p className="text-sm text-ink-2">
            {rows.length} {rows.length === 1 ? 'registro' : 'registros'} en el turno actual
          </p>
        </div>
        <div className="flex items-center gap-2">
          {searching ? (
            <Input autoFocus value={query} onChange={(e) => setQuery(e.target.value)} placeholder="Buscar" className="h-9 w-44" onBlur={() => !query && setSearching(false)} />
          ) : (
            <Button className="h-9 px-2.5" onClick={() => setSearching(true)} aria-label="Buscar">
              <IconSearch size={17} />
            </Button>
          )}
          <Select value={filter} onChange={(e) => setFilter(e.target.value as typeof filter)} className="h-9 w-32" aria-label="Filtrar movimientos">
            <option value="ALL">Todos</option>
            <option value="IN">Entradas</option>
            <option value="OUT">Salidas</option>
          </Select>
          <button
            type="button"
            onClick={() => downloadCsv(shown)}
            disabled={!shown.length}
            className="flex items-center gap-1.5 px-1 text-sm font-semibold text-emerald-ink underline underline-offset-2 hover:text-primary disabled:opacity-50"
          >
            <IconDownload size={17} /> Exportar
          </button>
        </div>
      </div>
      {shown.length ? (
        <div className="overflow-x-auto border-t border-line">
          <table className="w-full text-sm">
            <thead className="text-left text-xs uppercase tracking-wide text-ink-2">
              <tr className="border-b border-line">
                <th className="px-5 py-2.5 font-semibold">Fecha y hora</th>
                <th className="px-3 py-2.5 font-semibold">Descripción</th>
                <th className="px-3 py-2.5 font-semibold">Referencia</th>
                <th className="px-3 py-2.5 text-right font-semibold">Entrada</th>
                <th className="px-3 py-2.5 text-right font-semibold">Salida</th>
                <th className="px-5 py-2.5 text-right font-semibold">Saldo</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-line">
              {shown.map(({ m, balance }) => {
                const inflow = isIn(m)
                return (
                  <tr key={m.id}>
                    <td className="whitespace-nowrap px-5 py-3">{dayAndTime(m.createdAt)}</td>
                    <td className="px-3 py-3">
                      <div className="flex items-center gap-2.5">
                        {inflow ? <IconCirclePlus size={22} className="shrink-0 text-ok" /> : <IconCircleMinus size={22} className="shrink-0 text-danger" />}
                        <div className="min-w-0">
                          <div className="font-semibold">{MOVEMENT_LABEL[m.type!]}</div>
                          <div className="truncate text-xs text-ink-2">{m.sellerName ?? m.note}</div>
                        </div>
                      </div>
                    </td>
                    <td className="num whitespace-nowrap px-3 py-3 text-ink-2">{m.purchaseNumber ?? '—'}</td>
                    <td className="num whitespace-nowrap px-3 py-3 text-right font-semibold text-ok">{inflow ? money(m.amount) : '—'}</td>
                    <td className="num whitespace-nowrap px-3 py-3 text-right font-semibold text-danger">{inflow ? '—' : money(m.amount)}</td>
                    <td className="num whitespace-nowrap px-5 py-3 text-right font-bold">{money(balance)}</td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      ) : (
        <p className="border-t border-line px-5 py-4 text-sm text-ink-2">{rows.length ? 'Ningún movimiento coincide.' : 'Todavía no hay movimientos.'}</p>
      )}
      <div className="flex flex-wrap justify-between gap-2 border-t border-line px-5 py-3 text-sm">
        <span>
          Saldo inicial del turno: <b className="num">{money(shift.openingCash)}</b>
        </span>
        {last && <span className="text-ink-2">Última actualización {time(last)}</span>}
      </div>
    </Card>
  )
}

function RegisterMovement({ shift, branchId, userName }: { shift: Shift; branchId?: string; userName?: string }) {
  const [type, setType] = useState<'CASH_IN' | 'CASH_OUT'>('CASH_IN')
  const [amount, setAmount] = useState('')
  const [reason, setReason] = useState<string>(REASONS.CASH_IN[0])
  const [note, setNote] = useState('')
  const [tried, setTried] = useState(false)
  const queries = useQueryClient()
  const notify = useToast()
  const amountProblem = amountError(amount, 'pesos')
  const other = reason === 'Otro'
  const noteProblem = other && !note.trim() ? 'Escribe el motivo.' : null
  const value = amountProblem ? 0 : parsePesos(amount) ?? 0
  const current = shift.expectedCash ?? 0
  const result = type === 'CASH_IN' ? current + value : current - value
  const move = useMutation({
    mutationFn: () =>
      api('POST', '/api/shifts/current/movements', {
        body: { branchId, type, amount: parsePesos(amount), note: other ? note.trim() : [reason, note.trim()].filter(Boolean).join(' · ') },
      }),
    onSuccess: () => {
      notify(type === 'CASH_IN' ? 'Entrada registrada' : 'Salida registrada')
      setAmount('')
      setNote('')
      setTried(false)
      queries.invalidateQueries({ queryKey: ['shift'] })
    },
  })
  function choose(t: 'CASH_IN' | 'CASH_OUT') {
    setType(t)
    setReason(REASONS[t][0])
  }
  return (
    <Card className="p-5">
      <h2 className="text-lg font-bold">Registrar movimiento</h2>
      <p className="mb-3 text-sm text-ink-2">Ajusta el efectivo de este turno.</p>
      <form
        className="flex flex-col gap-3"
        noValidate
        onSubmit={(e) => {
          e.preventDefault()
          setTried(true)
          if (!amountProblem && !noteProblem) move.mutate()
        }}
      >
        <div className="grid grid-cols-2 gap-1 rounded-lg border border-line bg-surface-2 p-1">
          {(['CASH_IN', 'CASH_OUT'] as const).map((t) => (
            <button
              key={t}
              type="button"
              onClick={() => choose(t)}
              className={cx('h-9 rounded-md text-sm font-semibold transition', type === t ? 'bg-primary text-on-primary' : 'text-ink-2 hover:text-ink')}
            >
              {t === 'CASH_IN' ? 'Entrada' : 'Salida'}
            </button>
          ))}
        </div>
        <Field label="Valor" error={(tried || amount) && amountProblem ? amountProblem : null}>
          <div className="relative">
            <span className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-ink-2">$</span>
            <Input inputMode="numeric" value={amount} onChange={(e) => setAmount(e.target.value)} className="num pl-7" placeholder="200.000" />
          </div>
        </Field>
        <Field label="Motivo">
          <Select value={reason} onChange={(e) => setReason(e.target.value)}>
            {REASONS[type].map((r) => (
              <option key={r}>{r}</option>
            ))}
          </Select>
        </Field>
        <Field label="Nota" error={tried ? noteProblem : null}>
          <Input value={note} onChange={(e) => setNote(e.target.value)} placeholder={other ? 'Escribe el motivo' : 'Opcional'} />
        </Field>
        <p className="flex items-start gap-1.5 text-xs text-ink-2">
          <IconInfoCircle size={15} className="mt-px shrink-0" />
          {type === 'CASH_IN' ? 'Usa Entrada para dinero que ingresa físicamente a caja.' : 'Usa Salida para dinero que sale físicamente de caja.'}
        </p>
        <div className="flex flex-col gap-1.5 border-y border-line py-3 text-sm">
          <div className="flex justify-between">
            <span>Saldo actual</span>
            <span className="num font-bold">{money(current)}</span>
          </div>
          <div className="flex justify-between">
            <span>Movimiento</span>
            <span className={cx('num font-bold', type === 'CASH_IN' ? 'text-ok' : 'text-danger')}>
              {type === 'CASH_IN' ? '+' : '−'}
              {money(value)}
            </span>
          </div>
          <div className="flex justify-between">
            <span>Saldo resultante</span>
            <span className={cx('num font-bold', result < 0 ? 'text-danger' : 'text-ok')}>{money(result)}</span>
          </div>
        </div>
        <ErrorNote error={move.error} />
        <Button
          type="submit"
          variant="primary"
          className="h-11 text-base"
          busy={move.isPending}
          disabled={!!amountProblem || !!noteProblem || result < 0}
          title={result < 0 ? 'La salida es mayor que el efectivo del turno' : undefined}
        >
          {type === 'CASH_IN' ? 'Registrar entrada' : 'Registrar salida'}
        </Button>
        <div className="flex flex-col gap-1 text-sm text-ink-2">
          {userName && (
            <span className="flex items-center gap-2">
              <IconUser size={16} /> Se registrará como {userName}
            </span>
          )}
          <span className="flex items-center gap-2">
            <IconShieldCheck size={16} /> Quedará en el historial del turno
          </span>
        </div>
      </form>
    </Card>
  )
}

function CloseShift({ shift, branchId, onDone }: { shift: Shift; branchId?: string; onDone: () => void }) {
  const [counted, setCounted] = useState('')
  const queries = useQueryClient()
  const notify = useToast()
  const [tried, setTried] = useState(false)
  const [confirming, setConfirming] = useState(false)
  const problem = amountError(counted, 'pesos', { allowZero: true })
  const value = problem ? null : parsePesos(counted)
  const difference = value == null ? null : value - (shift.expectedCash ?? 0)
  const close = useMutation({
    mutationFn: () => api<Shift>('POST', '/api/shifts/current/close', { body: { branchId, countedCash: value } }),
    onSuccess: (closed) => {
      notify(closed.difference === 0 ? 'Turno cerrado: caja cuadrada' : `Turno cerrado con diferencia de ${money(closed.difference)}`)
      queries.invalidateQueries({ queryKey: ['shift'] })
      queries.invalidateQueries({ queryKey: ['shift-history'] })
      onDone()
    },
  })
  return (
    <form
      className="flex flex-col gap-3 px-5 pb-5"
      noValidate
      onSubmit={(e) => {
        e.preventDefault()
        setTried(true)
        if (!problem) setConfirming(true)
      }}
    >
      <div className="flex justify-between text-sm">
        <span>Efectivo esperado</span>
        <span className="num font-bold">{money(shift.expectedCash)}</span>
      </div>
      <Field label="Efectivo contado" error={(tried || counted) && problem ? problem : null}>
        <Input data-autofocus inputMode="numeric" value={counted} onChange={(e) => setCounted(e.target.value)} className="num" placeholder="0" />
      </Field>
      {difference != null && (
        <div className={cx('rounded-lg px-3 py-2 text-sm font-semibold', difference === 0 ? 'bg-ok-soft text-ok' : 'bg-warn-soft text-warn')}>
          {difference === 0 ? 'La caja cuadra' : `${difference > 0 ? 'Sobran' : 'Faltan'} ${money(Math.abs(difference))}`}
        </div>
      )}
      <Button type="submit" variant="primary" icon={<IconLock size={17} />}>
        Cerrar turno
      </Button>
      <ConfirmDialog
        open={confirming}
        onClose={() => !close.isPending && setConfirming(false)}
        title="¿Cerrar el turno?"
        actions={
          <>
            <Button type="button" className="h-11" onClick={() => setConfirming(false)} disabled={close.isPending} data-autofocus>
              Volver
            </Button>
            <Button type="button" className="h-11" variant="primary" busy={close.isPending} onClick={() => close.mutate()}>
              Sí, cerrar turno
            </Button>
          </>
        }
      >
        <p>
          Contaste <b className="num text-ink">{money(value)}</b>
          {difference === 0 ? ' y la caja cuadra.' : <> y {(difference ?? 0) > 0 ? 'sobran' : 'faltan'} <b className="num text-ink">{money(Math.abs(difference ?? 0))}</b>.</>}
        </p>
        <p className="mt-2">Un turno cerrado no se puede volver a abrir. Para seguir comprando hay que abrir otro.</p>
        <div className="mt-3">
          <ErrorNote error={close.error} />
        </div>
      </ConfirmDialog>
    </form>
  )
}

function History({ branchId }: { branchId?: string }) {
  const history = useQuery({
    queryKey: ['shift-history', branchId],
    queryFn: () => api<Shift[]>('GET', '/api/shifts', { query: { branchId, limit: 30 } }),
  })
  const closed = history.data?.filter((h) => h.status === 'CLOSED') ?? []
  if (history.isLoading) return <Loading />
  return closed.length ? (
    <table className="w-full text-sm">
      <thead className="text-left text-xs uppercase tracking-wide text-ink-2">
        <tr className="border-y border-line">
          <th className="px-5 py-2.5 font-semibold">Cierre</th>
          <th className="px-3 py-2.5 text-right font-semibold">Esperado</th>
          <th className="px-3 py-2.5 text-right font-semibold">Contado</th>
          <th className="px-5 py-2.5 text-right font-semibold">Diferencia</th>
        </tr>
      </thead>
      <tbody className="divide-y divide-line">
        {closed.map((h) => (
          <tr key={h.id}>
            <td className="px-5 py-2.5">{dateTime(h.closedAt)}</td>
            <td className="num px-3 py-2.5 text-right">{money(h.expectedCash)}</td>
            <td className="num px-3 py-2.5 text-right">{money(h.countedCash)}</td>
            <td className="px-5 py-2.5 text-right">
              <Badge tone={h.difference === 0 ? 'ok' : 'warn'}>{h.difference === 0 ? 'Cuadró' : money(h.difference)}</Badge>
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  ) : (
    <p className="px-5 pb-5 text-sm text-ink-2">Aún no hay turnos cerrados.</p>
  )
}

export default function ShiftPage() {
  const { branchId, branchName, session } = useSession()
  const shift = useCurrentShift(branchId)
  const [dialog, setDialog] = useState<'close' | 'history' | null>(null)
  const userName = session?.user?.name ?? session?.user?.username

  if (shift.isLoading) return <Loading />
  const s = shift.data

  const historyButton = (
    <button type="button" onClick={() => setDialog('history')} className="flex items-center gap-1.5 text-sm font-semibold text-emerald-ink underline underline-offset-2 hover:text-primary">
      <IconHistory size={18} /> Historial
    </button>
  )

  return (
    <div className="mx-auto max-w-[1280px]">
      {!s ? (
        <>
          <PageHeader title="Turno y caja" subtitle={branchName} actions={historyButton} />
          <ErrorNote error={shift.error} />
          <OpenShift branchId={branchId} />
        </>
      ) : (
        <>
          <div className="mb-4 flex flex-wrap items-start justify-between gap-3">
            <div>
              <h1 className="text-2xl font-extrabold tracking-tight">Turno y caja</h1>
              <p className="mt-1 flex items-center gap-1.5 text-sm text-ink-2">
                {branchName && <>{branchName} ·</>}
                <span className="size-2 rounded-full bg-ok" />
                <span className="text-ok">Turno abierto</span> desde {openedSince(s.openedAt)}
              </p>
            </div>
            <div className="flex items-center gap-5">
              {historyButton}
              <Button icon={<IconCashRegister size={18} />} onClick={() => setDialog('close')}>
                Cerrar turno
              </Button>
            </div>
          </div>
          <ErrorNote error={shift.error} />
          <div className="grid gap-4 lg:grid-cols-[minmax(0,1fr)_330px] items-start">
            <div className="flex flex-col gap-4">
              <CashPosition shift={s} />
              <Movements shift={s} />
              <div className="flex items-center gap-2 rounded-xl border border-line bg-surface px-4 py-3 text-sm">
                <IconInfoCircle size={18} className="shrink-0 text-ink-2" />
                El saldo es contable hasta confirmar el efectivo al cerrar el turno.
              </div>
            </div>
            <div className="flex flex-col gap-4">
              <RegisterMovement shift={s} branchId={branchId} userName={userName} />
              <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-line bg-surface px-4 py-3 text-sm">
                <span className="font-semibold">¿Necesitas finalizar la jornada?</span>
                <button type="button" onClick={() => setDialog('close')} className="font-semibold text-emerald-ink underline underline-offset-2 hover:text-primary">
                  Iniciar cierre de turno
                </button>
              </div>
            </div>
          </div>
        </>
      )}

      {dialog === 'close' && s && (
        <Dialog title="Cerrar turno" onClose={() => setDialog(null)}>
          <CloseShift shift={s} branchId={branchId} onDone={() => setDialog(null)} />
        </Dialog>
      )}
      {dialog === 'history' && (
        <Dialog title="Turnos anteriores" onClose={() => setDialog(null)} wide>
          <History branchId={branchId} />
        </Dialog>
      )}
    </div>
  )
}
