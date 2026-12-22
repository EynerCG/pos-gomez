// One purchase already registered: its receipt to print again and, for the owner, voiding it.
import { useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { IconArrowLeft, IconBan, IconPrinter } from '@tabler/icons-react'
import { api } from '../api/client'
import type { Purchase } from '../api/types'
import { useSession } from '../app/session'
import { useToast } from '../app/toast'
import { dateTime, money } from '../lib/format'
import { ConfirmDialog } from '../ui/Drawer'
import { Button, ErrorNote, Field, Input } from '../ui/kit'
import QueryState from '../ui/QueryState'
import { ReceiptPaper, useReceipt } from './purchase/ReceiptCard'

function VoidPurchase({ purchase }: { purchase: Purchase }) {
  const [open, setOpen] = useState(false)
  const [reason, setReason] = useState('')
  const queries = useQueryClient()
  const notify = useToast()
  const save = useMutation({
    mutationFn: () => api<Purchase>('POST', `/api/purchases/${purchase.id}/void`, { body: { reason: reason.trim() } }),
    onSuccess: () => {
      notify(`Compra ${purchase.number} anulada`)
      setOpen(false)
      for (const key of ['receipt', 'purchases', 'shift', 'vault', 'vault-items', 'dashboard', 'analytics']) queries.invalidateQueries({ queryKey: [key] })
    },
  })
  return (
    <>
      <Button variant="danger" icon={<IconBan size={18} />} onClick={() => setOpen(true)}>
        Anular compra
      </Button>
      <ConfirmDialog
        open={open}
        onClose={() => !save.isPending && setOpen(false)}
        title={`¿Anular la compra ${purchase.number}?`}
        actions={
          <>
            <Button className="h-11" disabled={save.isPending} onClick={() => setOpen(false)}>
              Volver
            </Button>
            <Button className="h-11" variant="danger" busy={save.isPending} disabled={!reason.trim()} onClick={() => save.mutate()}>
              Sí, anular
            </Button>
          </>
        }
      >
        <p className="mb-3">
          El vendedor devuelve <b className="num text-ink">{money(purchase.total?.rounded)}</b>, que entran a la caja del turno abierto, y el oro sale de la bóveda. No se puede deshacer.
        </p>
        <Field label="Motivo de la anulación">
          <Input data-autofocus value={reason} onChange={(e) => setReason(e.target.value)} placeholder="El vendedor se arrepintió" />
        </Field>
        <div className="mt-3">
          <ErrorNote error={save.error} />
        </div>
      </ConfirmDialog>
    </>
  )
}

export default function PurchasePage() {
  const { id = '' } = useParams()
  const { isOwner } = useSession()
  const receipt = useReceipt(id)
  const p = receipt.data?.purchase
  return (
    <div className="mx-auto max-w-[900px]">
      <Link to="/compras" className="mb-4 inline-flex items-center gap-1.5 text-sm font-semibold text-emerald-ink">
        <IconArrowLeft size={17} /> Volver a Compras
      </Link>
      <h1 className="sr-only">Compra {p?.number}</h1>
      <QueryState query={receipt}>
        {receipt.data && p && (
          <div className="grid items-start gap-6 lg:grid-cols-[minmax(0,1fr)_300px]">
            <ReceiptPaper receipt={receipt.data} />
            <div className="flex flex-col gap-3">
              {p.status === 'VOIDED' && (
                <div className="rounded-2xl border border-danger/30 bg-danger-soft p-4 text-sm text-danger">
                  <div className="font-bold">Compra anulada</div>
                  {dateTime(p.voidedAt)} · {p.voidReason}
                </div>
              )}
              <Button variant="primary" icon={<IconPrinter size={18} />} onClick={() => window.print()}>
                Imprimir comprobante
              </Button>
              {isOwner && p.status !== 'VOIDED' && <VoidPurchase purchase={p} />}
            </div>
          </div>
        )}
      </QueryState>
    </div>
  )
}
