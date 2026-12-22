// Settings of the business (owner only): company data, prices and rounding, units, receipt, karats and numbering.
// The station downloads them from the cloud, so there only the numbering of its own receipts can change.
import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { IconDeviceFloppy, IconPencil, IconPlus } from '@tabler/icons-react'
import { api, STATION } from '../api/client'
import { useSettings } from '../api/queries'
import type { Karat, Numbering, Settings } from '../api/types'
import { useSession } from '../app/session'
import { useToast } from '../app/toast'
import { amountError, parseMeasure, parsePesos } from '../lib/format'
import { ConfirmDialog, Dialog } from '../ui/Drawer'
import { Badge, Button, Card, CardHeader, ErrorNote, Field, Input, PageHeader, Select } from '../ui/kit'
import QueryState from '../ui/QueryState'

type Mode = Settings['rateRounding']['mode']

/** A number as it is typed here: comma for the decimals. */
const text = (value: number | undefined) => (value == null ? '' : String(value).replace('.', ','))

const formOf = (s: Settings) => ({
  name: s.company.name ?? '',
  taxId: s.company.taxId ?? '',
  address: s.company.address ?? '',
  phone: s.company.phone ?? '',
  buyMargin: text(s.buyMargin),
  maxRateAgeHours: text(s.maxRateAgeHours),
  maxAdjustment: text(s.maxAdjustment),
  smeltingLossTolerance: text(s.smeltingLossTolerance),
  rateMode: s.rateRounding.mode as Mode,
  rateMultiple: text(s.rateRounding.multiple),
  totalMode: s.totalRounding.mode as Mode,
  totalMultiple: text(s.totalRounding.multiple),
  castellano: text(s.weights?.castellanoGrams),
  tomin: text(s.weights?.tominGrams),
  real: text(s.weights?.realGrams),
  grain: text(s.weights?.grainGrams),
  receiptFormat: s.receiptFormat ?? 'TICKET_80MM',
  weightDecimals: String(s.weightDecimals ?? 3),
  yearly: !!s.yearlyNumbering,
})
type Form = ReturnType<typeof formOf>

function problemsOf(f: Form) {
  const problems: Partial<Record<keyof Form, string>> = {}
  const measure = (key: 'buyMargin' | 'maxAdjustment' | 'smeltingLossTolerance' | 'castellano' | 'tomin' | 'real' | 'grain', max: number, allowZero: boolean) => {
    const error = amountError(f[key], 'measure', { allowZero })
    if (error) problems[key] = error
    else if (parseMeasure(f[key])! > max) problems[key] = `Máximo ${max}.`
  }
  measure('buyMargin', 99.99, true)
  measure('maxAdjustment', 100, true)
  measure('smeltingLossTolerance', 100, true)
  for (const unit of ['castellano', 'tomin', 'real', 'grain'] as const) measure(unit, 10, false)
  const age = parsePesos(f.maxRateAgeHours)
  if (age == null || age < 1) problems.maxRateAgeHours = 'Escribe las horas, por ejemplo 24.'
  for (const [mode, multiple] of [['rateMode', 'rateMultiple'], ['totalMode', 'totalMultiple']] as const) {
    const error = f[mode] === 'NONE' ? null : amountError(f[multiple], 'pesos')
    if (error) problems[multiple] = error
  }
  return problems
}

function bodyOf(f: Form, s: Settings): Settings {
  const rounding = (mode: Mode, multiple: string) => ({ mode, multiple: parsePesos(multiple) ?? 0 })
  return {
    ...s,
    company: { name: f.name.trim(), taxId: f.taxId.trim(), address: f.address.trim(), phone: f.phone.trim() },
    buyMargin: parseMeasure(f.buyMargin)!,
    maxRateAgeHours: parsePesos(f.maxRateAgeHours)!,
    maxAdjustment: parseMeasure(f.maxAdjustment)!,
    smeltingLossTolerance: parseMeasure(f.smeltingLossTolerance)!,
    rateRounding: rounding(f.rateMode, f.rateMultiple),
    totalRounding: rounding(f.totalMode, f.totalMultiple),
    weights: { ...s.weights, castellanoGrams: parseMeasure(f.castellano)!, tominGrams: parseMeasure(f.tomin)!, realGrams: parseMeasure(f.real)!, grainGrams: parseMeasure(f.grain)! },
    receiptFormat: f.receiptFormat,
    weightDecimals: Number(f.weightDecimals),
    yearlyNumbering: f.yearly,
  }
}

/** Receipt number as it is printed: C1-000124. */
const receiptNumber = (series: string | undefined, n: number | null | undefined) => `${series}-${String(n ?? '').padStart(6, '0')}`

const GRID = 'grid gap-4 px-5 pb-5 sm:grid-cols-2'

function SettingsForm({ settings }: { settings: Settings }) {
  const [form, setForm] = useState(() => formOf(settings))
  const queries = useQueryClient()
  const notify = useToast()
  const problems = problemsOf(form)
  const set = (patch: Partial<Form>) => setForm((f) => ({ ...f, ...patch }))
  const save = useMutation({
    mutationFn: () => api<Settings>('PUT', '/api/settings', { body: bodyOf(form, settings) }),
    onSuccess: (saved) => {
      queries.setQueryData(['settings'], saved)
      setForm(formOf(saved))
      queries.invalidateQueries({ queryKey: ['numbering'] })
      queries.invalidateQueries({ queryKey: ['receipt'] })
      notify('Ajustes guardados')
    },
  })
  type TextKey = Exclude<keyof Form, 'yearly' | 'rateMode' | 'totalMode' | 'receiptFormat'>
  const input = (key: TextKey, label: string, hint?: string, numeric = true) => (
    <Field label={label} error={problems[key]} hint={hint}>
      <Input inputMode={numeric ? 'decimal' : undefined} className={numeric ? 'num' : undefined} value={form[key]} onChange={(e) => set({ [key]: e.target.value })} />
    </Field>
  )
  const rounding = (mode: 'rateMode' | 'totalMode', multiple: 'rateMultiple' | 'totalMultiple', label: string) => (
    <>
      <Field label={label}>
        <Select value={form[mode]} onChange={(e) => set({ [mode]: e.target.value })}>
          <option value="NONE">Sin redondeo</option>
          <option value="DOWN">Hacia abajo</option>
          <option value="UP">Hacia arriba</option>
        </Select>
      </Field>
      {form[mode] === 'NONE' ? <div className="max-sm:hidden" /> : input(multiple, 'A múltiplos de (pesos)')}
    </>
  )
  const changed = JSON.stringify(form) !== JSON.stringify(formOf(settings))
  return (
    <form
      className="flex flex-col gap-5"
      noValidate
      onSubmit={(e) => {
        e.preventDefault()
        if (!Object.keys(problems).length) save.mutate()
      }}
    >
      <Card>
        <CardHeader title="Datos de la empresa" hint="Salen en el comprobante. El nombre también en el menú y al entrar." />
        <div className={GRID}>
          {input('name', 'Nombre', undefined, false)}
          {input('taxId', 'NIT', undefined, false)}
          {input('address', 'Dirección', undefined, false)}
          {input('phone', 'Teléfono', undefined, false)}
        </div>
      </Card>
      <Card>
        <CardHeader title="Precios" hint="El margen y el redondeo de la base se usan al calcular la próxima; la vigente no cambia." />
        <div className={GRID}>
          {input('buyMargin', 'Margen de compra (%)', 'Lo que se descuenta del valor de mercado.')}
          {input('maxAdjustment', 'Ajuste de precio sin el dueño (%)', 'Más de esto solo lo puede pagar el dueño.')}
          {input('maxRateAgeHours', 'La base vence a las (horas)')}
          {input('smeltingLossTolerance', 'Merma normal al fundir (%)', 'Por encima, el lote queda marcado.')}
          {rounding('rateMode', 'rateMultiple', 'Redondeo de la base')}
          {rounding('totalMode', 'totalMultiple', 'Redondeo del total a pagar')}
        </div>
      </Card>
      <Card>
        <CardHeader title="Unidades de peso" hint="Gramos que tiene cada una. De menor a mayor: grano, real, tomín, castellano." />
        <div className={GRID}>
          {input('castellano', 'Castellano (g)')}
          {input('tomin', 'Tomín (g)')}
          {input('real', 'Real (g)')}
          {input('grain', 'Grano (g)')}
        </div>
      </Card>
      <Card>
        <CardHeader title="Comprobante" />
        <div className={GRID}>
          <Field label="Papel">
            <Select value={form.receiptFormat} onChange={(e) => set({ receiptFormat: e.target.value as Form['receiptFormat'] })}>
              <option value="TICKET_80MM">Tirilla de 80 mm</option>
              <option value="A4">Hoja A4</option>
            </Select>
          </Field>
          <Field label="Decimales del peso">
            <Select value={form.weightDecimals} onChange={(e) => set({ weightDecimals: e.target.value })}>
              <option value="2">2 (12,35 g)</option>
              <option value="3">3 (12,350 g)</option>
            </Select>
          </Field>
          <label className="flex items-start gap-2.5 text-sm sm:col-span-2">
            <input type="checkbox" checked={form.yearly} onChange={(e) => set({ yearly: e.target.checked })} className="mt-0.5 size-4 accent-[var(--c-primary)]" />
            Empezar la numeración de nuevo cada año
          </label>
        </div>
      </Card>
      <ErrorNote error={save.error} />
      <div className="sticky bottom-0 flex items-center justify-end gap-3 bg-bg py-3">
        {Object.keys(problems).length > 0 && <span className="text-sm font-semibold text-danger">Hay datos por corregir.</span>}
        <Button type="submit" variant="primary" className="h-11" icon={<IconDeviceFloppy size={18} />} busy={save.isPending} disabled={!changed || Object.keys(problems).length > 0}>
          Guardar ajustes
        </Button>
      </div>
    </form>
  )
}

function KaratForm({ karat, nextOrder, onClose }: { karat?: Karat; nextOrder: number; onClose: () => void }) {
  const [code, setCode] = useState(karat?.code ?? '')
  const [name, setName] = useState(karat?.name ?? '')
  const [purity, setPurity] = useState(String(karat?.purity?.thousandths ?? ''))
  const [active, setActive] = useState(karat?.active ?? true)
  const queries = useQueryClient()
  const notify = useToast()
  const purityError = purity && (!/^\d+$/.test(purity) || +purity < 1 || +purity > 1000) ? 'Un número entero entre 1 y 1000.' : null
  const ready = code.trim() && name.trim() && purity && !purityError
  const save = useMutation({
    mutationFn: () => {
      const body = { code: code.trim(), name: name.trim(), purityThousandths: Number(purity), sortOrder: karat?.sortOrder ?? nextOrder, active }
      return karat ? api<Karat>('PUT', `/api/gold/karats/${karat.id}`, { body }) : api<Karat>('POST', '/api/gold/karats', { body })
    },
    onSuccess: () => {
      notify(karat ? 'Ley actualizada' : 'Ley creada: ponle precio calculando una nueva base')
      for (const key of ['karats', 'rates', 'rates-preview']) queries.invalidateQueries({ queryKey: [key] })
      onClose()
    },
  })
  return (
    <Dialog title={karat ? `Editar ${karat.code}` : 'Nueva ley'} onClose={onClose}>
      <form
        className="flex flex-col gap-3 px-5 pb-5"
        noValidate
        onSubmit={(e) => {
          e.preventDefault()
          if (ready) save.mutate()
        }}
      >
        <Field label="Código" hint={karat ? 'No se puede cambiar.' : undefined}>
          <Input data-autofocus={!karat || undefined} disabled={!!karat} value={code} onChange={(e) => setCode(e.target.value.toUpperCase())} placeholder="21K" />
        </Field>
        <Field label="Nombre">
          <Input value={name} onChange={(e) => setName(e.target.value)} placeholder="Oro 21 kilates" />
        </Field>
        <Field label="Pureza en milésimas" error={purityError}>
          <Input inputMode="numeric" value={purity} onChange={(e) => setPurity(e.target.value.trim())} placeholder="875" className="num" />
        </Field>
        {karat && (
          <label className="flex items-center gap-2.5 text-sm">
            <input type="checkbox" checked={active} onChange={(e) => setActive(e.target.checked)} className="size-4 accent-[var(--c-primary)]" />
            Se compra esta ley
          </label>
        )}
        <ErrorNote error={save.error} />
        <Button type="submit" variant="primary" busy={save.isPending} disabled={!ready}>
          Guardar
        </Button>
      </form>
    </Dialog>
  )
}

function Karats() {
  const karats = useQuery({ queryKey: ['karats'], queryFn: () => api<Karat[]>('GET', '/api/gold/karats') })
  const [editing, setEditing] = useState<Karat | 'new' | null>(null)
  return (
    <Card>
      <CardHeader
        title="Leyes que se compran"
        action={
          <Button icon={<IconPlus size={16} />} onClick={() => setEditing('new')}>
            Nueva ley
          </Button>
        }
      />
      <QueryState query={karats}>
        <ul className="divide-y divide-line border-t border-line">
          {karats.data?.map((k) => (
            <li key={k.id} className="flex items-center gap-3 px-5 py-2.5 text-sm">
              <b className="w-14">{k.code}</b>
              <span className="flex-1 text-ink-2">
                {k.name} · {k.purity?.thousandths}
              </span>
              {!k.active && <Badge>Inactiva</Badge>}
              <Button variant="ghost" icon={<IconPencil size={16} />} onClick={() => setEditing(k)}>
                Editar
              </Button>
            </li>
          ))}
        </ul>
      </QueryState>
      {editing && (
        <KaratForm karat={editing === 'new' ? undefined : editing} nextOrder={Math.max(0, ...(karats.data ?? []).map((k) => k.sortOrder ?? 0)) + 1} onClose={() => setEditing(null)} />
      )}
    </Card>
  )
}

function ReceiptNumbers() {
  const { branchId, branchName } = useSession()
  const [next, setNext] = useState('')
  const [confirming, setConfirming] = useState<'next' | 'repair' | null>(null)
  const queries = useQueryClient()
  const notify = useToast()
  const status = useQuery({ queryKey: ['numbering', branchId], queryFn: () => api<Numbering>('GET', '/api/receipt-numbers', { query: { branchId } }), enabled: STATION || !!branchId })
  const n = status.data
  const error = next ? (amountError(next, 'pesos') ?? (parsePesos(next)! <= (n?.nextPurchase ?? 0) ? `Debe ser mayor que ${n?.nextPurchase}.` : null)) : null
  const save = useMutation({
    mutationFn: (what: 'next' | 'repair') =>
      what === 'next'
        ? api<Numbering>('PUT', '/api/receipt-numbers/next', { body: { branchId, nextNumber: parsePesos(next) } })
        : api<Numbering>('POST', '/api/receipt-numbers/repair', { query: { branchId } }),
    onSuccess: (saved) => {
      queries.setQueryData(['numbering', branchId], saved)
      setNext('')
      setConfirming(null)
      notify(`Numeración lista: sigue el ${receiptNumber(saved.series, saved.nextPurchase)}`)
    },
  })
  return (
    <Card>
      <CardHeader title="Numeración de comprobantes" hint={branchName ?? undefined} />
      <QueryState query={status}>
        {n && (
          <div className="flex flex-col gap-4 px-5 pb-5 text-sm">
            <p>
              Siguiente compra: <b className="num">{receiptNumber(n.series, n.nextPurchase)}</b> · Siguiente lote: <b className="num">{n.nextLot}</b>
            </p>
            <div className="flex flex-wrap items-start gap-3">
              <Field label="Saltar al número" error={error} hint="Para seguir un talonario de papel. Solo avanza.">
                <Input inputMode="numeric" className="num" value={next} onChange={(e) => setNext(e.target.value)} />
              </Field>
              <Button className="mt-[26px]" disabled={!next || !!error} onClick={() => setConfirming('next')}>
                Cambiar
              </Button>
            </div>
            <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line pt-4">
              <span className="text-ink-2">Después de restaurar una copia de seguridad, ajusta el contador al último comprobante guardado.</span>
              <Button onClick={() => setConfirming('repair')}>Reparar</Button>
            </div>
          </div>
        )}
      </QueryState>
      <ConfirmDialog
        open={!!confirming}
        onClose={() => setConfirming(null)}
        title={confirming === 'next' ? '¿Cambiar la numeración?' : '¿Reparar la numeración?'}
        actions={
          <>
            <Button className="h-11" data-autofocus onClick={() => setConfirming(null)}>
              Volver
            </Button>
            <Button className="h-11" variant="primary" busy={save.isPending} onClick={() => confirming && save.mutate(confirming)}>
              Sí, continuar
            </Button>
          </>
        }
      >
        {confirming === 'next' ? (
          <>
            La próxima compra será la {receiptNumber(n?.series, parsePesos(next))}. Los números que se saltan no se usan y no se puede volver atrás.
          </>
        ) : (
          'Los contadores suben hasta el número más alto guardado. Nunca bajan.'
        )}
        <ErrorNote error={save.error} />
      </ConfirmDialog>
    </Card>
  )
}

export default function SettingsPage() {
  const settings = useSettings()
  return (
    <div className="mx-auto flex max-w-[900px] flex-col gap-5">
      <PageHeader title="Ajustes" subtitle={STATION ? 'Los demás ajustes se cambian en la nube y bajan solos a esta caja.' : undefined} />
      {!STATION && (
        <>
          <QueryState query={settings}>{settings.data && <SettingsForm settings={settings.data} />}</QueryState>
          <Karats />
        </>
      )}
      <ReceiptNumbers />
    </div>
  )
}
