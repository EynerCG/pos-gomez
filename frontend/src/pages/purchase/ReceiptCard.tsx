// Purchase receipt: shown after paying and printed on an 80 mm thermal printer.
import { useQuery } from '@tanstack/react-query'
import { IconPrinter, IconPlus } from '@tabler/icons-react'
import { api } from '../../api/client'
import type { Receipt } from '../../api/types'
import { dateTime, GOLD_TYPE_LABEL, grams, money, UNIT_LABEL, number } from '../../lib/format'
import { Button, ErrorNote, Loading } from '../../ui/kit'

export default function ReceiptCard({ purchaseId, onNew }: { purchaseId: string; onNew: () => void }) {
  const receipt = useQuery({
    queryKey: ['receipt', purchaseId],
    queryFn: () => api<Receipt>('GET', `/api/purchases/${purchaseId}/receipt`),
  })
  if (receipt.isLoading) return <Loading label="Preparando el comprobante…" />
  if (receipt.error) return <ErrorNote error={receipt.error} />
  const r = receipt.data!
  const p = r.purchase!

  return (
    <div className="grid gap-6 lg:grid-cols-[minmax(0,1fr)_320px] items-start">
      <div className="print-area mx-auto w-full max-w-[380px] rounded-2xl border border-line bg-surface p-6 font-mono text-[13px] leading-relaxed text-ink">
        <div className="text-center">
          <div className="font-sans text-lg font-extrabold">{r.company?.name || 'Gómez Oro'}</div>
          {r.company?.taxId && <div>NIT {r.company.taxId}</div>}
          {r.company?.address && <div>{r.company.address}</div>}
          {r.company?.phone && <div>Tel. {r.company.phone}</div>}
          <div className="mt-3 font-sans font-bold">Comprobante de compra</div>
          <div className="text-base font-bold">{p.number}</div>
          <div>{dateTime(p.createdAt)}</div>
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
              {line.pieces ? ` · ${line.pieces} pz` : ''}
            </div>
            {line.weightUnit && line.weightUnit !== 'GRAM' && (
              <div>
                Pesado: {number(line.grossInUnit, 3)} {UNIT_LABEL[line.weightUnit]}
              </div>
            )}
            <div className="flex justify-between">
              <span>Bruto {grams(line.grossGrams)}</span>
              <span>Desc. {grams(line.deductionGrams)}</span>
            </div>
            <div className="flex justify-between">
              <span>Neto {grams(line.netGrams)}</span>
              <span>× {money(line.pricePerGram)}</span>
            </div>
            <div className="flex justify-between font-bold">
              <span>Fino {grams(line.fineGrams)}</span>
              <span>{money(line.value)}</span>
            </div>
          </div>
        ))}
        <div className="my-3 border-t border-dashed border-line-strong" />
        {r.netWeights?.length ? <div className="mb-2 text-ink-2">{r.netWeights.join(' · ')}</div> : null}
        <div className="flex justify-between text-base font-bold">
          <span>TOTAL PAGADO</span>
          <span>{money(p.total?.rounded)}</span>
        </div>
        {p.total && p.total.difference !== 0 && (
          <div className="flex justify-between text-ink-2">
            <span>Exacto</span>
            <span>{money(p.total.exact)}</span>
          </div>
        )}
        <div className="mt-4 text-center text-ink-2">Pago en efectivo. Gracias por su confianza.</div>
      </div>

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
