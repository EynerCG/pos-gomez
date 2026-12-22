// People who sell gold: find them, correct their name or phone and, for the owner, join two records of one person.
import { useEffect, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { IconArrowsJoin2, IconPencil, IconSearch, IconUserSearch } from '@tabler/icons-react'
import { api } from '../api/client'
import type { Seller } from '../api/types'
import { useSession } from '../app/session'
import { useToast } from '../app/toast'
import { Dialog } from '../ui/Drawer'
import { Button, Card, Empty, ErrorNote, Field, Input, PageHeader } from '../ui/kit'
import QueryState from '../ui/QueryState'
import { phoneProblem, properName } from './purchase/draft'

const documentOf = (s: Seller) => `${s.documentType} ${s.documentNumber}`

/** Sellers whose name or document has the text; asks the server once the person stops typing. */
function useSellerSearch(text: string) {
  const [q, setQ] = useState('')
  useEffect(() => {
    const t = setTimeout(() => setQ(text.trim()), 300)
    return () => clearTimeout(t)
  }, [text])
  const ready = q.length >= 2
  const search = useQuery({
    queryKey: ['sellers', q],
    queryFn: () => api<Seller[]>('GET', '/api/sellers/search', { query: { q, limit: 50 } }),
    enabled: ready,
  })
  return { search, ready }
}

function EditSeller({ seller, onClose }: { seller: Seller; onClose: () => void }) {
  const [name, setName] = useState(seller.name ?? '')
  const [phone, setPhone] = useState(seller.phone ?? '')
  const queries = useQueryClient()
  const notify = useToast()
  const nameError = !name.trim() ? 'Escribe el nombre.' : /\d/.test(name) ? 'El nombre solo puede tener letras, sin números.' : null
  const phoneError = phoneProblem(phone)
  const save = useMutation({
    mutationFn: () => api<Seller>('PUT', `/api/sellers/${seller.id}`, { body: { name: properName(name), phone: phone.replace(/[\s-]/g, '') } }),
    onSuccess: () => {
      notify('Vendedor actualizado')
      queries.invalidateQueries({ queryKey: ['sellers'] })
      queries.invalidateQueries({ queryKey: ['receipt'] })
      onClose()
    },
  })
  return (
    <Dialog title="Editar vendedor" onClose={onClose}>
      <form
        className="flex flex-col gap-3 px-5 pb-5"
        noValidate
        onSubmit={(e) => {
          e.preventDefault()
          if (!nameError && !phoneError) save.mutate()
        }}
      >
        <p className="text-sm text-ink-2">{documentOf(seller)}. El documento no se puede cambiar.</p>
        <Field label="Nombre completo" error={nameError}>
          <Input data-autofocus value={name} onChange={(e) => setName(e.target.value)} />
        </Field>
        <Field label="Celular" error={phoneError}>
          <Input inputMode="tel" value={phone} onChange={(e) => setPhone(e.target.value)} className="num" />
        </Field>
        <ErrorNote error={save.error} />
        <Button type="submit" variant="primary" busy={save.isPending} disabled={!!nameError || !!phoneError}>
          Guardar
        </Button>
      </form>
    </Dialog>
  )
}

function MergeSeller({ seller, onClose }: { seller: Seller; onClose: () => void }) {
  const [text, setText] = useState('')
  const [duplicate, setDuplicate] = useState<Seller | null>(null)
  const { search, ready } = useSellerSearch(text)
  const queries = useQueryClient()
  const notify = useToast()
  const others = (search.data ?? []).filter((s) => s.id !== seller.id)
  const merge = useMutation({
    mutationFn: () => api<Seller>('POST', `/api/sellers/${seller.id}/merge`, { body: { duplicateId: duplicate!.id } }),
    onSuccess: () => {
      notify('Vendedores unidos')
      for (const key of ['sellers', 'receipt', 'purchases', 'analytics']) queries.invalidateQueries({ queryKey: [key] })
      onClose()
    },
  })
  return (
    <Dialog title="Unir un registro repetido" onClose={onClose}>
      <div className="flex flex-col gap-3 px-5 pb-5 text-sm">
        <div className="rounded-xl bg-surface-2 px-4 py-3">
          <div className="text-xs font-semibold uppercase tracking-wide text-ink-3">Se conserva</div>
          <b>{seller.name}</b> · {documentOf(seller)}
        </div>
        {duplicate ? (
          <>
            <div className="rounded-xl bg-warn-soft px-4 py-3 text-warn">
              <div className="text-xs font-semibold uppercase tracking-wide">Desaparece</div>
              <b>{duplicate.name}</b> · {documentOf(duplicate)}
            </div>
            <p className="text-ink-2">Las compras del segundo pasan al primero. No se puede deshacer.</p>
            <ErrorNote error={merge.error} />
            <div className="grid grid-cols-2 gap-3">
              <Button disabled={merge.isPending} onClick={() => setDuplicate(null)}>
                Elegir otro
              </Button>
              <Button variant="danger" busy={merge.isPending} onClick={() => merge.mutate()}>
                Sí, unir
              </Button>
            </div>
          </>
        ) : (
          <>
            <Field label="Busca el registro repetido">
              <Input data-autofocus value={text} onChange={(e) => setText(e.target.value)} placeholder="Nombre o documento" />
            </Field>
            {ready && (
              <QueryState query={search} empty={!others.length ? <p className="text-ink-2">No hay otro vendedor que coincida.</p> : undefined}>
                <ul className="divide-y divide-line rounded-xl border border-line">
                  {others.map((s) => (
                    <li key={s.id}>
                      <button type="button" onClick={() => setDuplicate(s)} className="w-full px-4 py-2.5 text-left hover:bg-surface-2">
                        <b>{s.name}</b>
                        <span className="block text-xs text-ink-2">{documentOf(s)}</span>
                      </button>
                    </li>
                  ))}
                </ul>
              </QueryState>
            )}
          </>
        )}
      </div>
    </Dialog>
  )
}

export default function SellersPage() {
  const { isOwner } = useSession()
  const [text, setText] = useState('')
  const [editing, setEditing] = useState<Seller | null>(null)
  const [merging, setMerging] = useState<Seller | null>(null)
  const { search, ready } = useSellerSearch(text)
  return (
    <div className="mx-auto max-w-[900px]">
      <PageHeader title="Vendedores" subtitle="Personas que le han vendido oro al negocio" />
      <Card>
        <label className="relative block px-5 py-4">
          <span className="sr-only">Buscar por nombre o documento</span>
          <IconSearch size={17} className="pointer-events-none absolute left-8 top-1/2 -translate-y-1/2 text-ink-3" />
          <Input autoFocus value={text} onChange={(e) => setText(e.target.value)} placeholder="Buscar por nombre o documento" className="w-full pl-9" />
        </label>
        <div className="border-t border-line">
          {!ready ? (
            <p className="px-5 py-4 text-sm text-ink-2">Escribe al menos 2 letras o números.</p>
          ) : (
            <QueryState query={search} empty={!search.data?.length ? <Empty icon={<IconUserSearch size={22} />} title="Ningún vendedor coincide" /> : undefined}>
              <ul className="divide-y divide-line">
                {search.data?.map((s) => (
                  <li key={s.id} className="flex flex-wrap items-center gap-3 px-5 py-3">
                    <div className="min-w-48 flex-1">
                      <div className="font-bold">{s.name}</div>
                      <div className="num text-xs text-ink-2">
                        {documentOf(s)}
                        {s.phone && ` · ${s.phone}`}
                      </div>
                    </div>
                    <Button variant="ghost" icon={<IconPencil size={16} />} onClick={() => setEditing(s)}>
                      Editar
                    </Button>
                    {isOwner && (
                      <Button variant="ghost" icon={<IconArrowsJoin2 size={16} />} onClick={() => setMerging(s)}>
                        Unir repetido
                      </Button>
                    )}
                  </li>
                ))}
              </ul>
            </QueryState>
          )}
        </div>
      </Card>
      {editing && <EditSeller seller={editing} onClose={() => setEditing(null)} />}
      {merging && <MergeSeller seller={merging} onClose={() => setMerging(null)} />}
    </div>
  )
}
