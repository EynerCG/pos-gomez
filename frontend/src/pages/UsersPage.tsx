// People who can sign in (owner only): create them, turn them on or off and give them a new password.
import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { IconKey, IconPlus } from '@tabler/icons-react'
import { api } from '../api/client'
import type { User } from '../api/types'
import { useSession } from '../app/session'
import { useToast } from '../app/toast'
import { time } from '../lib/format'
import { ConfirmDialog, Dialog } from '../ui/Drawer'
import { Badge, Button, Card, ErrorNote, Field, Input, PageHeader, Select } from '../ui/kit'
import QueryState from '../ui/QueryState'

const passwordError = (password: string) => (password && password.length < 8 ? 'Mínimo 8 caracteres.' : null)

function NewUser({ onClose }: { onClose: () => void }) {
  const { branches } = useSession()
  const [name, setName] = useState('')
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [role, setRole] = useState<'ADMIN' | 'OWNER'>('ADMIN')
  const [branch, setBranch] = useState(branches[0]?.id ?? '')
  const queries = useQueryClient()
  const notify = useToast()
  const usernameError = username && !/^[a-z0-9._-]{3,40}$/i.test(username.trim()) ? 'De 3 a 40 letras, números, punto o guion.' : null
  const ready = name.trim() && username && password && !usernameError && !passwordError(password) && (role === 'OWNER' || branch)
  const save = useMutation({
    mutationFn: () => api<User>('POST', '/api/users', { body: { name: name.trim(), username: username.trim(), password, role, branchId: role === 'ADMIN' ? branch : undefined } }),
    onSuccess: (u) => {
      notify(`Usuario ${u.username} creado`)
      queries.invalidateQueries({ queryKey: ['users'] })
      onClose()
    },
  })
  return (
    <Dialog title="Nuevo usuario" onClose={onClose}>
      <form
        className="flex flex-col gap-3 px-5 pb-5"
        noValidate
        onSubmit={(e) => {
          e.preventDefault()
          if (ready) save.mutate()
        }}
      >
        <Field label="Nombre">
          <Input data-autofocus value={name} onChange={(e) => setName(e.target.value)} />
        </Field>
        <Field label="Usuario para entrar" error={usernameError}>
          <Input autoComplete="off" autoCapitalize="none" value={username} onChange={(e) => setUsername(e.target.value)} />
        </Field>
        <Field label="Contraseña" error={passwordError(password)} hint="Mínimo 8 caracteres. La persona la puede cambiar después.">
          <Input type="password" autoComplete="new-password" value={password} onChange={(e) => setPassword(e.target.value)} />
        </Field>
        <Field label="Rol" hint={role === 'OWNER' ? 'Ve todas las sedes y puede cambiar todo.' : 'Compra y maneja la caja de una sede.'}>
          <Select value={role} onChange={(e) => setRole(e.target.value as typeof role)}>
            <option value="ADMIN">Administrador</option>
            <option value="OWNER">Dueño</option>
          </Select>
        </Field>
        {role === 'ADMIN' && (
          <Field label="Sede" error={!branches.length ? 'Primero crea una sede.' : null}>
            <Select value={branch} onChange={(e) => setBranch(e.target.value)}>
              {branches.map((b) => (
                <option key={b.id} value={b.id}>
                  {b.name}
                </option>
              ))}
            </Select>
          </Field>
        )}
        <ErrorNote error={save.error} />
        <Button type="submit" variant="primary" busy={save.isPending} disabled={!ready}>
          Crear usuario
        </Button>
      </form>
    </Dialog>
  )
}

function ResetPassword({ user, onClose }: { user: User; onClose: () => void }) {
  const [password, setPassword] = useState('')
  const notify = useToast()
  const save = useMutation({
    mutationFn: () => api('POST', `/api/users/${user.id}/password`, { body: { newPassword: password } }),
    onSuccess: () => {
      notify(`Contraseña nueva para ${user.username}`)
      onClose()
    },
  })
  return (
    <Dialog title={`Nueva contraseña de ${user.name}`} onClose={onClose}>
      <form
        className="flex flex-col gap-3 px-5 pb-5"
        noValidate
        onSubmit={(e) => {
          e.preventDefault()
          if (password.length >= 8) save.mutate()
        }}
      >
        <Field label="Contraseña nueva" error={passwordError(password)} hint="Se cierran las sesiones que tenga abiertas.">
          <Input data-autofocus type="password" autoComplete="new-password" value={password} onChange={(e) => setPassword(e.target.value)} />
        </Field>
        <ErrorNote error={save.error} />
        <Button type="submit" variant="primary" busy={save.isPending} disabled={password.length < 8}>
          Guardar
        </Button>
      </form>
    </Dialog>
  )
}

function UserRow({ user, branch, self }: { user: User; branch?: string; self: boolean }) {
  const [dialog, setDialog] = useState<'password' | 'deactivate' | null>(null)
  const queries = useQueryClient()
  const notify = useToast()
  const toggle = useMutation({
    mutationFn: () => api<User>('POST', `/api/users/${user.id}/active`, { query: { value: !user.active } }),
    onSuccess: (u) => {
      notify(u.active ? 'Usuario activado' : 'Usuario desactivado')
      setDialog(null)
      queries.invalidateQueries({ queryKey: ['users'] })
    },
  })
  const locked = user.lockedUntil && new Date(user.lockedUntil) > new Date()
  return (
    <li className="flex flex-wrap items-center gap-3 px-5 py-3">
      <div className="min-w-48 flex-1">
        <div className="font-bold">
          {user.name} {self && <span className="font-normal text-ink-3">(tú)</span>}
        </div>
        <div className="text-xs text-ink-2">
          {user.username} · {user.role === 'OWNER' ? 'Dueño, todas las sedes' : `Administrador · ${branch ?? 'sede inactiva'}`}
        </div>
      </div>
      {locked && <Badge tone="warn">Bloqueado hasta {time(user.lockedUntil)}</Badge>}
      {user.active ? <Badge tone="ok">Activo</Badge> : <Badge>Inactivo</Badge>}
      {!self && (
        <>
          <Button variant="ghost" icon={<IconKey size={16} />} onClick={() => setDialog('password')}>
            Nueva contraseña
          </Button>
          <Button busy={toggle.isPending} onClick={() => (user.active ? setDialog('deactivate') : toggle.mutate())}>
            {user.active ? 'Desactivar' : 'Activar'}
          </Button>
        </>
      )}
      {toggle.error != null && dialog == null && (
        <div className="w-full">
          <ErrorNote error={toggle.error} />
        </div>
      )}
      {dialog === 'password' && <ResetPassword user={user} onClose={() => setDialog(null)} />}
      <ConfirmDialog
        open={dialog === 'deactivate'}
        onClose={() => setDialog(null)}
        title={`¿Desactivar a ${user.name}?`}
        actions={
          <>
            <Button className="h-11" data-autofocus onClick={() => setDialog(null)}>
              Volver
            </Button>
            <Button className="h-11" variant="danger" busy={toggle.isPending} onClick={() => toggle.mutate()}>
              Sí, desactivar
            </Button>
          </>
        }
      >
        Se cierran sus sesiones y no podrá volver a entrar hasta que lo actives.
        <ErrorNote error={toggle.error} />
      </ConfirmDialog>
    </li>
  )
}

export default function UsersPage() {
  const { branches, session } = useSession()
  const [adding, setAdding] = useState(false)
  const users = useQuery({ queryKey: ['users'], queryFn: () => api<User[]>('GET', '/api/users') })
  return (
    <div className="mx-auto max-w-[900px]">
      <PageHeader
        title="Usuarios"
        actions={
          <Button variant="primary" icon={<IconPlus size={17} />} onClick={() => setAdding(true)}>
            Nuevo usuario
          </Button>
        }
      />
      <Card>
        <QueryState query={users}>
          <ul className="divide-y divide-line">
            {users.data?.map((u) => (
              <UserRow key={u.id} user={u} branch={branches.find((b) => b.id === u.branchId)?.name} self={u.id === session?.user?.id} />
            ))}
          </ul>
        </QueryState>
      </Card>
      {adding && <NewUser onClose={() => setAdding(false)} />}
    </div>
  )
}
