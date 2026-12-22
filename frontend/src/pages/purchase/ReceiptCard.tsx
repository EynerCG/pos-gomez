// Purchase receipt: shown after paying or from the history, and printed on an 80 mm thermal printer or on A4,
// as chosen in Ajustes.
import { useQuery } from '@tanstack/react-query'
import { IconPrinter, IconPlus } from '@tabler/icons-react'
import { api } from '../../api/client'
import type { Receipt } from '../../api/types'
import { dateTime, GOLD_TYPE_LABEL, grams, money, number, unitFor } from '../../lib/format'
import { useBrand } from '../../app/brand'
import { useSettings } from '../../api/queries'
import { Button, cx, ErrorNote, Loading } from '../../ui/kit'

export const useReceipt = (purchaseId: string) =>
  useQuery({ queryKey: ['receipt', purchaseId], queryFn: () => api<Receipt>('GET', `/api/purchases/${purchaseId}/receipt`) })

/** The receipt itself: the only thing on the page that gets printed. */
export function ReceiptPaper({ receipt: r }: { receipt: Receipt }) {
  const { data: settings } = useSettings()
  const brand = useBrand()
  const p = r.purchase!
  const a4 = settings?.receiptFormat === 'A4'
  const digits = settings?.weightDecimals ?? 3
  return (
    <div className={cx('print-area mx-auto w-full max-w-[380px] rounded-2xl border border-line bg-surface p-6 font-mono text-[13px] leading-relaxed text-ink', a4 && 'print-a4')}>
      {a4 && <style>{'@media print { @page { size: A4; margin: 15mm; } }'}</style>}
      <div className="text-center">
        <div className="font-sans text-lg font-extrabold">{r.company?.name || brand}</div>
        {r.company?.taxId && <div>NIT {r.company.taxId}</div>}
        {r.company?.address && <div>{r.company.address}</div>}
        {r.company?.phone && <div>Tel. {r.company.phone}</div>}
        <div className="mt-3 font-sans font-bold">Comprobante de compra</div>
        <div className="text-base font-bold">{p.number}</div>
        <div>{dateTime(p.createdAt)}</div>
        {p.status === 'VOIDED' && (
          <div className="mt-2 border-2 border-current py-1 font-sans font-extrabold text-danger">
            ANULADA
            <div className="text-xs font-normal">{dateTime(p.voidedAt)}</div>
          </div>
        )}
      </div>
      <div className="my-3 border-t border-dashed border-line-strong" />
      <div>
        Vendedor: {r.seller?.name}
        <br />
        {r.seller?.documentType} {r.seller?.documentNumber}
      </div>
      <div className="my-3 border-t border-dashed border-line-strong" />
      {p.lines?.map((line) => (
        <div key={line.id} className="mb-2.5">
          <div className="font-bold">
            {line.karatCode} · {GOLD_TYPE_LABEL[line.goldType ?? 'LOOSE']}
                        </div>
          {line.weightUnit && line.weightUnit !== 'GRAM' && (
            <div>
              Pesado: {number(line.grossInUnit, 3)} {unitFor(line.grossInUnit, line.weightUnit)}
            </div>
          )}
          <div className="flex justify-between">
            <span>Bruto {grams(line.grossGrams, digits)}</span>
            {!!line.deductionGrams && <span>Desc. {grams(line.deductionGrams, digits)}</span>}
          </div>
          <div className="flex justify-between">
            <span>Neto {grams(line.netGrams, digits)}</span>
            <span>× {money(line.pricePerGram)}</span>
          </div>
          <div className="flex justify-between font-bold">
            <span>Fino {grams(line.fineGrams, digits)}</span>
            <span>{money(line.value)}</span>
          </div>
        </div>
      ))}
      <div className="my-3 border-t border-dashed border-line-strong" />
      {r.netWeights?.length ? <div className="mb-2 text-ink-2">{r.netWeights.join(' · ')}</div> : null}
      <div className="flex justify-between text-base font-bold">
        <span>{p.status === 'VOIDED' ? 'TOTAL DEVUELTO' : 'TOTAL PAGADO'}</span>
        <span>{money(p.total?.rounded)}</span>
      </div>
      {p.total && p.total.difference !== 0 && (
        <div className="flex justify-between text-ink-2">
          <span>Exacto</span>
          <span>{money(p.total.exact)}</span>
        </div>
      )}
      <div className="mt-4 text-center text-ink-2">{p.status === 'VOIDED' ? 'Compra anulada. Este comprobante no es válido.' : 'Pago en efectivo. Gracias por su confianza.'}</div>
    </div>
  )
}

export default function ReceiptCard({ purchaseId, onNew }: { purchaseId: string; onNew: () => void }) {
  const receipt = useReceipt(purchaseId)
  if (receipt.isLoading) return <Loading label="Preparando el comprobante…" />
  if (receipt.error) return <ErrorNote error={receipt.error} />
  const p = receipt.data!.purchase!

  return (
    <div className="grid gap-6 lg:grid-cols-[minmax(0,1fr)_320px] items-start">
      <ReceiptPaper receipt={receipt.data!} />

      <div className="flex flex-col gap-3">
        <div className="rounded-2xl border border-ok/30 bg-ok-soft p-4 text-ok">
          <div className="font-bold">Compra registrada</div>
          <div className="text-sm mt-1">
            Entrega <b className="num">{money(p.total?.rounded)}</b> en efectivo al vendedor.
          </div>
        </div>
        <Button variant="primary" icon={<IconPrinter size={18} />} onClick={() => window.print()}>
          Imprimir comprobante
        </Button>
        <Button icon={<IconPlus size={18} />} onClick={onNew}>
          Nueva compra
        </Button>
      </div>
    </div>
  )
}
