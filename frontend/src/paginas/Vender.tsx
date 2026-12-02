import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api, fechaHora, pesos, type Cotizacion } from '../api/cliente'

export default function Vender() {
  const cliente = useQueryClient()
  const [codigo, setCodigo] = useState('')
  const [cotizacion, setCotizacion] = useState<Cotizacion | null>(null)
  // La clave se crea al cotizar y se reutiliza si el cajero reintenta: la venta nunca se duplica.
  const [clave, setClave] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)

  const ventas = useQuery({ queryKey: ['ventas'], queryFn: api.ventas })

  const cotizar = useMutation({
    mutationFn: api.cotizar,
    onSuccess: (c) => {
      setCotizacion(c)
      setClave(crypto.randomUUID())
      setError(null)
    },
    onError: (e) => {
      setCotizacion(null)
      setError(e.message)
    },
  })

  const vender = useMutation({
    mutationFn: () => api.vender(clave!, cotizacion!.pieza.codigoBarras),
    onSuccess: () => {
      setCotizacion(null)
      setClave(null)
      setCodigo('')
      cliente.invalidateQueries()
    },
    onError: (e) => setError(e.message),
  })

  return (
    <div className="grid gap-6 md:grid-cols-2">
      <section className="space-y-4">
        <form
          onSubmit={(e) => {
            e.preventDefault()
            if (!codigo.trim()) {
              setError('Escanea o escribe un código de barras')
              return
            }
            cotizar.mutate(codigo.trim())
          }}
          className="flex gap-2"
        >
          <input
            autoFocus
            value={codigo}
            onChange={(e) => {
              setCodigo(e.target.value)
              setError(null)
            }}
            placeholder="Código de barras"
            className="flex-1 rounded-md border border-stone-300 px-3 py-2"
          />
          <button className="rounded-md bg-stone-800 px-4 py-2 text-white disabled:opacity-50" disabled={cotizar.isPending}>
            Buscar
          </button>
        </form>

        {error && <p className="rounded-md bg-red-50 px-3 py-2 text-sm text-red-800">{error}</p>}

        {cotizacion && (
          <div className="space-y-3 rounded-lg border border-stone-200 bg-white p-4">
            <div>
              <p className="font-medium">{cotizacion.pieza.descripcion}</p>
              <p className="text-sm text-stone-500">
                {cotizacion.pieza.metal} {cotizacion.pieza.purezaMilesimas}‰ · {cotizacion.pieza.pesoGramos} g ·
                mano de obra {pesos(cotizacion.pieza.manoObra)}
              </p>
            </div>
            <p className="text-3xl font-semibold">{pesos(cotizacion.precio)}</p>
            <p className="text-xs text-stone-500">Tarifa del {fechaHora(cotizacion.tarifaVigenteDesde)}</p>
            <button
              onClick={() => vender.mutate()}
              disabled={vender.isPending || cotizacion.pieza.estado !== 'DISPONIBLE'}
              className="w-full rounded-md bg-amber-600 px-4 py-3 font-medium text-white disabled:opacity-50"
            >
              {cotizacion.pieza.estado !== 'DISPONIBLE' ? 'Pieza ya vendida' : vender.isPending ? 'Vendiendo…' : 'Vender'}
            </button>
          </div>
        )}
      </section>

      <section>
        <h2 className="mb-2 font-medium">Ventas recientes</h2>
        {ventas.isError && <p className="text-sm text-red-700">{ventas.error.message}</p>}
        <ul className="divide-y divide-stone-200 rounded-lg border border-stone-200 bg-white">
          {ventas.data?.length === 0 && <li className="p-3 text-sm text-stone-500">Todavía no hay ventas.</li>}
          {ventas.data?.map((v) => (
            <li key={v.id} className="flex items-center justify-between p-3 text-sm">
              <span>{fechaHora(v.fecha)}</span>
              <span className="flex items-center gap-2">
                {v.estado === 'CONFLICTO' && (
                  <span className="rounded-full bg-red-100 px-2 py-0.5 text-xs text-red-800">Conflicto</span>
                )}
                <span className="font-medium">{pesos(v.precio)}</span>
              </span>
            </li>
          ))}
        </ul>
      </section>
    </div>
  )
}
