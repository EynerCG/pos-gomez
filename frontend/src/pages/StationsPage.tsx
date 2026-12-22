// Stations (cajas, owner only): the PCs that buy without internet and sync with the cloud, and what needs a look.
import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { IconCopy, IconDeviceDesktop, IconPlus } from '@tabler/icons-react'
import { api } from '../api/client'
import type { Monitoring, RegisteredStation, Station } from '../api/types'
import { useSession } from '../app/session'
import { useToast } from '../app/toast'
import { dateTime } from '../lib/format'
import { ConfirmDialog, Dialog } from '../ui/Drawer'
import { Badge, Button, Card, CardHeader, Empty, ErrorNote, Field, Input, PageHeader, Select } from '../ui/kit'
import QueryState from '../ui/QueryState'

function NewStation({ onClose }: { onClose: () => void }) {
  const { branches, branchId } = useSession()
  const [name, setName] = useState('')
  const [prefix, setPrefix] = useState('')
  const [branch, setBranch] = useState(branchId ?? '')
  const queries = useQueryClient()
  const notify = useToast()
  const prefixError = prefix && !/^[A-Z0-9]{2,6}$/.test(prefix) ? 'De 2 a 6 letras o números.' : null
  const save = useMutation({
    mutationFn: () => api<RegisteredStation>('POST', '/api/stations', { body: { name: name.trim(), prefix, branchId: branch } }),
    onSuccess: () => {
      queries.invalidateQueries({ queryKey: ['stations'] })
      queries.invalidateQueries({ queryKey: ['monitoring'] })
    },
  })
  if (save.data) {
    const text = `POS_STATION_ID=${save.data.station?.id}\nPOS_STATION_SECRET=${save.data.secret}`
    return (
      <Dialog title="Caja registrada" onClose={onClose}>
        <div className="flex flex-col gap-3 px-5 pb-5 text-sm">
          <p className="rounded-xl bg-warn-soft px-4 py-3 font-semibold text-warn">Copia estos datos ahora: el secreto no se vuelve a mostrar.</p>
          <pre className="num overflow-x-auto rounded-xl bg-surface-2 p-4 text-xs">{text}</pre>
          <p className="text-ink-2">Van en la configuración del programa de esa caja.</p>
          <Button
            data-autofocus
            icon={<IconCopy size={17} />}
            onClick={() =>
              navigator.clipboard.writeText(text).then(
                () => notify('Datos copiados'),
                () => notify('No se pudo copiar: selecciona el texto y cópialo a mano', 'error'),
              )
            }
          >
            Copiar
          </Button>
          <Button variant="primary" onClick={onClose}>
            Ya los guardé
          </Button>
        </div>
      </Dialog>
    )
  }
  const ready = name.trim() && prefix && !prefixError && branch
  return (
    <Dialog title="Nueva caja" onClose={onClose}>
      <form
        className="flex flex-col gap-3 px-5 pb-5"
        noValidate
        onSubmit={(e) => {
          e.preventDefault()
          if (ready) save.mutate()
        }}
      >
        <Field label="Nombre">
          <Input data-autofocus value={name} onChange={(e) => setName(e.target.value)} placeholder="Caja principal" />
        </Field>
        <Field label="Prefijo de los comprobantes" error={prefixError} hint="Con él empiezan sus números, por ejemplo C01-000123. No se repite entre cajas.">
          <Input value={prefix} onChange={(e) => setPrefix(e.target.value.toUpperCase())} placeholder="C01" className="num" />
        </Field>
        <Field label="Sede">
          <Select value={branch} onChange={(e) => setBranch(e.target.value)}>
            {branches.map((b) => (
              <option key={b.id} value={b.id}>
                {b.name}
              </option>
            ))}
          </Select>
        </Field>
        <ErrorNote error={save.error} />
        <Button type="submit" variant="primary" busy={save.isPending} disabled={!ready}>
          Registrar caja
        </Button>
      </form>
    </Dialog>
  )
}

function StationRow({ station, branch, stale }: { station: Station; branch?: string; stale: boolean }) {
  const [confirming, setConfirming] = useState(false)
  const queries = useQueryClient()
  const notify = useToast()
  const revoke = useMutation({
    mutationFn: () => api<Station>('POST', `/api/stations/${station.id}/revoke`),
    onSuccess: () => {
      notify('Caja desautorizada')
      setConfirming(false)
      queries.invalidateQueries({ queryKey: ['stations'] })
      queries.invalidateQueries({ queryKey: ['monitoring'] })
    },
  })
  return (
    <li className="flex flex-wrap items-center gap-3 px-5 py-3">
      <div className="min-w-48 flex-1">
        <div className="font-bold">
          {station.name} <span className="num font-normal text-ink-2">{station.prefix}</span>
        </div>
        <div className="text-xs text-ink-2">
          {branch ?? 'Sede inactiva'} · {station.lastSyncAt ? `Sincronizó ${dateTime(station.lastSyncAt)}` : 'Nunca ha sincronizado'}
        </div>
      </div>
      {station.revoked ? <Badge>Desautorizada</Badge> : stale ? <Badge tone="warn">Sin sincronizar</Badge> : <Badge tone="ok">Al día</Badge>}
      {!station.revoked && <Button onClick={() => setConfirming(true)}>Desautorizar</Button>}
      <ConfirmDialog
        open={confirming}
        onClose={() => setConfirming(false)}
        title={`¿Desautorizar ${station.name}?`}
        actions={
          <>
            <Button className="h-11" data-autofocus onClick={() => setConfirming(false)}>
              Volver
            </Button>
            <Button className="h-11" variant="danger" busy={revoke.isPending} onClick={() => revoke.mutate()}>
              Sí, desautorizar
            </Button>
          </>
        }
      >
        Deja de sincronizar y no se puede volver a autorizar: habría que registrar una caja nueva. Lo que no haya subido se queda en ese PC.
        <ErrorNote error={revoke.error} />
      </ConfirmDialog>
    </li>
  )
}

export default function StationsPage() {
  const { branches } = useSession()
  const [adding, setAdding] = useState(false)
  const stations = useQuery({ queryKey: ['stations'], queryFn: () => api<Station[]>('GET', '/api/stations') })
  const status = useQuery({ queryKey: ['monitoring'], queryFn: () => api<Monitoring>('GET', '/api/monitoring') })
  const m = status.data
  return (
    <div className="mx-auto max-w-[900px]">
      <PageHeader
        title="Cajas"
        subtitle="Computadores que compran sin internet y se sincronizan"
        actions={
          <Button variant="primary" icon={<IconPlus size={17} />} disabled={!branches.length} onClick={() => setAdding(true)}>
            Nueva caja
          </Button>
        }
      />
      <Card>
        <QueryState
          query={stations}
          empty={
            !stations.data?.length ? (
              <Empty icon={<IconDeviceDesktop size={22} />} title="No hay cajas registradas">
                Solo hacen falta para comprar sin internet.
              </Empty>
            ) : undefined
          }
        >
          <ul className="divide-y divide-line">
            {stations.data?.map((s) => (
              <StationRow key={s.id} station={s} branch={branches.find((b) => b.id === s.branchId)?.name} stale={!!m?.stations.find((x) => x.id === s.id)?.stale} />
            ))}
          </ul>
        </QueryState>
      </Card>
      <Card className="mt-5">
        <CardHeader title="Estado del sistema" action={m && (m.attention ? <Badge tone="warn">Revisar</Badge> : <Badge tone="ok">Todo bien</Badge>)} />
        <QueryState query={status}>
          {m && (
            <dl className="grid grid-cols-[minmax(0,1fr)_auto] gap-x-6 gap-y-2 px-5 pb-5 text-sm">
              <dt className="text-ink-2">Cajas con más de {m.staleAfterHours} horas sin sincronizar</dt>
              <dd className="text-right font-semibold">{m.stations.filter((s) => s.stale).length}</dd>
              <dt className="text-ink-2">Leyes sin base o con la base vencida</dt>
              <dd className="text-right font-semibold">{m.expiredRates.join(', ') || 'Ninguna'}</dd>
              <dt className="text-ink-2">Errores del servidor en el último día</dt>
              <dd className="text-right font-semibold">{m.errorsLastDay}</dd>
              <dt className="text-ink-2">Servidor encendido desde</dt>
              <dd className="text-right font-semibold">{dateTime(m.startedAt)}</dd>
            </dl>
          )}
        </QueryState>
      </Card>
      {adding && <NewStation onClose={() => setAdding(false)} />}
    </div>
  )
}
