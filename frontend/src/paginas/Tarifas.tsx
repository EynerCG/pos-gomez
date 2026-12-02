import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api, fechaHora, pesos, type Metal } from '../api/cliente'

const METALES: Metal[] = ['ORO', 'PLATA', 'PLATINO']

export default function Tarifas() {
  const cliente = useQueryClient()
  const tarifas = useQuery({ queryKey: ['tarifas'], queryFn: api.tarifas })
  const [metal, setMetal] = useState<Metal>('ORO')
  const [venta, setVenta] = useState('')
  const [compra, setCompra] = useState('')
  const [error, setError] = useState<string | null>(null)

  const guardar = useMutation({
    mutationFn: () => api.actualizarTarifa(metal, Number(venta), Number(compra)),
    onSuccess: () => {
      setVenta('')
      setCompra('')
      cliente.invalidateQueries()
    },
    onError: (e) => setError(e.message),
  })

  return (
    <div className="grid gap-6 md:grid-cols-2">
      <section>
        <h2 className="mb-2 font-medium">Tarifas vigentes (por gramo de metal puro)</h2>
        {tarifas.isError && <p className="text-sm text-red-700">{tarifas.error.message}</p>}
        <table className="w-full rounded-lg border border-stone-200 bg-white text-sm">
          <thead className="text-left text-stone-500">
            <tr><th className="p-2">Metal</th><th className="p-2">Venta</th><th className="p-2">Retoma</th><th className="p-2">Desde</th></tr>
          </thead>
          <tbody>
            {tarifas.data?.map((t) => (
              <tr key={t.id} className="border-t border-stone-100">
                <td className="p-2 font-medium">{t.metal}</td>
                <td className="p-2">{pesos(t.ventaGramoPuro)}</td>
                <td className="p-2">{pesos(t.compraGramoPuro)}</td>
                <td className="p-2 text-stone-500">{fechaHora(t.vigenteDesde)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </section>

      <section>
        <h2 className="mb-2 font-medium">Nueva tarifa</h2>
        <form
          className="space-y-3 rounded-lg border border-stone-200 bg-white p-4"
          onSubmit={(e) => {
            e.preventDefault()
            // Se valida con null explícito: 0 es un valor válido para la retoma.
            if (venta.trim() === '' || compra.trim() === '' || Number(venta) <= 0 || Number(compra) < 0) {
              setError('Escribe un precio de venta mayor a 0 y un precio de retoma de 0 o más')
              return
            }
            setError(null)
            guardar.mutate()
          }}
        >
          <select value={metal} onChange={(e) => setMetal(e.target.value as Metal)} className="w-full rounded-md border border-stone-300 px-3 py-2">
            {METALES.map((m) => <option key={m}>{m}</option>)}
          </select>
          <input type="number" min="0" step="0.01" value={venta} onChange={(e) => setVenta(e.target.value)}
            placeholder="Venta por gramo puro" className="w-full rounded-md border border-stone-300 px-3 py-2" />
          <input type="number" min="0" step="0.01" value={compra} onChange={(e) => setCompra(e.target.value)}
            placeholder="Retoma por gramo puro" className="w-full rounded-md border border-stone-300 px-3 py-2" />
          {error && <p className="text-sm text-red-700">{error}</p>}
          <button className="w-full rounded-md bg-stone-800 px-4 py-2 text-white disabled:opacity-50" disabled={guardar.isPending}>
            Guardar tarifa
          </button>
        </form>
      </section>
    </div>
  )
}
