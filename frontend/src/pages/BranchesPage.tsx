// Branches (owner only): create them, rename them and turn them on or off. A branch is never deleted: its
// purchases and shifts stay in the reports.
import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { IconBuildingStore, IconPencil, IconPlus } from '@tabler/icons-react'
import { api } from '../api/client'
import type { Branch } from '../api/types'
import { useSession } from '../app/session'
import { useToast } from '../app/toast'
import { Badge, Button, Card, CardHeader, Empty, ErrorNote, Field, Input, Loading, PageHeader } from '../ui/kit'

function BranchForm({ branch, onDone }: { branch?: Branch; onDone: () => void }) {
  const [name, setName] = useState(branch?.name ?? '')
  const [address, setAddress] = useState(branch?.address ?? '')
  const [tried, setTried] = useState(false)
  const queries = useQueryClient()
  const notify = useToast()
  const save = useMutation({
    mutationFn: () =>
      branch
        ? api<Branch>('PUT', `/api/branches/${branch.id}`, { body: { name: name.trim(), address: address.trim(), active: branch.active } })
        : api<Branch>('POST', '/api/branches', { body: { name: name.trim(), address: address.trim() } }),
    onSuccess: (saved) => {
      notify(branch ? 'Sede actualizada' : `Sede «${saved.name}» creada`)
      queries.invalidateQueries({ queryKey: ['branches'] })
      onDone()
    },
  })
  const nameError = tried && !name.trim() ? 'Escribe el nombre de la sede.' : null
  return (
    <form
      className="grid gap-3 sm:grid-cols-[1fr_1.4fr_auto] items-start px-5 pb-5"
      noValidate
      onSubmit={(e) => {
        e.preventDefault()
        setTried(true)
        if (name.trim()) save.mutate()
      }}
    >
      <Field label="Nombre" error={nameError}>
        <Input value={name} onChange={(e) => setName(e.target.value)} placeholder="Sede centro" autoFocus />
      </Field>
      <Field label="Dirección" hint="Opcional; sale en el comprobante.">
        <Input value={address} onChange={(e) => setAddress(e.target.value)} placeholder="Calle 10 # 5-20" />
      </Field>
      <div className="flex gap-2 sm:mt-[26px]">
        <Button type="submit" variant="primary" busy={save.isPending} disabled={!name.trim()}>
          {branch ? 'Guardar' : 'Crear sede'}
        </Button>
        {branch && (
          <Button type="button" variant="ghost" onClick={onDone}>
            Cancelar
          </Button>
        )}
      </div>
      <div className="sm:col-span-3">
        <ErrorNote error={save.error} />
      </div>
    </form>
  )
}

function BranchRow({ branch }: { branch: Branch }) {
  const [editing, setEditing] = useState(false)
  const queries = useQueryClient()
  const notify = useToast()
  const toggle = useMutation({
    mutationFn: () => api<Branch>('PUT', `/api/branches/${branch.id}`, { body: { name: branch.name, address: branch.address, active: !branch.active } }),
    onSuccess: (saved) => {
      notify(saved.active ? 'Sede activada' : 'Sede desactivada')
      queries.invalidateQueries({ queryKey: ['branches'] })
    },
  })
  if (editing) return <BranchForm branch={branch} onDone={() => setEditing(false)} />
  return (
    <div className="flex flex-wrap items-center gap-3 px-5 py-3">
      <div className="flex-1 min-w-40">
        <div className="font-bold">{branch.name}</div>
        <div className="text-xs text-ink-3">{branch.address || 'Sin dirección'}</div>
      </div>
      {branch.active ? <Badge tone="ok">Activa</Badge> : <Badge>Inactiva</Badge>}
      <Button variant="ghost" icon={<IconPencil size={16} />} onClick={() => setEditing(true)}>
        Editar
      </Button>
      <Button variant={branch.active ? 'secondary' : 'primary'} busy={toggle.isPending} onClick={() => toggle.mutate()}>
        {branch.active ? 'Desactivar' : 'Activar'}
      </Button>
      {toggle.error != null && (
        <div className="w-full">
          <ErrorNote error={toggle.error} />
        </div>
      )}
    </div>
  )
}

export default function BranchesPage() {
  const { isOwner } = useSession()
  const [adding, setAdding] = useState(false)
  // Its own list, with inactive branches too (the session keeps only active ones).
  const branches = useQuery({ queryKey: ['branches'], queryFn: () => api<Branch[]>('GET', '/api/branches'), enabled: isOwner })

  if (!isOwner) {
    return (
      <Card className="max-w-lg">
        <Empty icon={<IconBuildingStore size={24} />} title="Solo el dueño administra las sedes" />
      </Card>
    )
  }
  return (
    <div className="mx-auto max-w-[900px]">
      <PageHeader
        title="Sedes"
        subtitle="El dueño elige la sede en el menú; cada administrador trabaja siempre en la suya."
        actions={
          !adding && (
            <Button variant="primary" icon={<IconPlus size={17} />} onClick={() => setAdding(true)}>
              Nueva sede
            </Button>
          )
        }
      />
      {adding && (
        <Card className="mb-5">
          <CardHeader title="Nueva sede" />
          <BranchForm onDone={() => setAdding(false)} />
        </Card>
      )}
      <Card>
        {branches.isLoading ? (
          <Loading label="Cargando sedes…" />
        ) : branches.error ? (
          <div className="p-5 flex flex-col gap-3 items-start">
            <ErrorNote error={branches.error} />
            <Button onClick={() => branches.refetch()}>Reintentar</Button>
          </div>
        ) : branches.data?.length ? (
          <div className="divide-y divide-line">
            {branches.data.map((b) => (
              <BranchRow key={b.id} branch={b} />
            ))}
          </div>
        ) : (
          <Empty icon={<IconBuildingStore size={24} />} title="Todavía no hay sedes">
            Crea la primera sede para poder abrir turnos y comprar.
          </Empty>
        )}
      </Card>
    </div>
  )
}
