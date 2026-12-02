import { useState, type FormEvent } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api, pesos, type Metal } from '../api/cliente'

const VACIO = { codigoBarras: '', descripcion: '', metal: 'ORO' as Metal, purezaMilesimas: '750', pesoGramos: '', manoObra: '0' }

export default function Inventario() {
  const cliente = useQueryClient()
  const piezas = useQuery({ queryKey: ['piezas'], queryFn: api.piezas })
  const [datos, setDatos] = useState(VACIO)
  const [error, setError] = useState<string | null>(null)

  const registrar = useMutation({
    mutationFn: () =>
      api.registrarPieza({
        codigoBarras: datos.codigoBarras.trim(),
        descripcion: datos.descripcion.trim(),
        metal: datos.metal,
        purezaMilesimas: Number(datos.purezaMilesimas),
        pesoGramos: Number(datos.pesoGramos),
        manoObra: Number(datos.manoObra),
      }),
    onSuccess: () => {
      setDatos(VACIO)
      cliente.invalidateQueries()
    },
    onError: (e) => setError(e.message),
  })

  const enviar = (e: FormEvent) => {
    e.preventDefault()
    if (!datos.codigoBarras.trim() || !datos.descripcion.trim()) return setError('Código y descripción son obligatorios')
    if (!(Number(datos.pesoGramos) > 0)) return setError('El peso debe ser mayor a 0')
    setError(null)
    registrar.mutate()
  }

  const campo = (nombre: keyof typeof VACIO, etiqueta: string, tipo = 'text') => (
    <input type={tipo} step="any" value={datos[nombre]} placeholder={etiqueta}
      onChange={(e) => setDatos({ ...datos, [nombre]: e.target.value })}
      className="w-full rounded-md border border-stone-300 px-3 py-2" />
  )

  return (
    <div className="grid gap-6 md:grid-cols-2">
      <section>
        <h2 className="mb-2 font-medium">Piezas</h2>
        {piezas.isError && <p className="text-sm text-red-700">{piezas.error.message}</p>}
        <ul className="divide-y divide-stone-200 rounded-lg border border-stone-200 bg-white">
          {piezas.data?.length === 0 && <li className="p-3 text-sm text-stone-500">Sin piezas registradas.</li>}
          {piezas.data?.map((p) => (
            <li key={p.id} className="flex items-center justify-between p-3 text-sm">
              <span>
                <span className="font-medium">{p.codigoBarras}</span> · {p.descripcion}
                <span className="block text-xs text-stone-500">{p.metal} {p.purezaMilesimas}‰ · {p.pesoGramos} g · MO {pesos(p.manoObra)}</span>
              </span>
              <span className={`rounded-full px-2 py-0.5 text-xs ${p.estado === 'DISPONIBLE' ? 'bg-emerald-100 text-emerald-800' : 'bg-stone-200 text-stone-700'}`}>
                {p.estado === 'DISPONIBLE' ? 'Disponible' : 'Vendida'}
              </span>
            </li>
          ))}
        </ul>
      </section>

      <section>
        <h2 className="mb-2 font-medium">Registrar pieza</h2>
        <form onSubmit={enviar} className="space-y-3 rounded-lg border border-stone-200 bg-white p-4">
          {campo('codigoBarras', 'Código de barras')}
          {campo('descripcion', 'Descripción')}
          <select value={datos.metal} onChange={(e) => setDatos({ ...datos, metal: e.target.value as Metal })}
            className="w-full rounded-md border border-stone-300 px-3 py-2">
            <option>ORO</option><option>PLATA</option><option>PLATINO</option>
          </select>
          {campo('purezaMilesimas', 'Pureza en milésimas (750 = 18K)', 'number')}
          {campo('pesoGramos', 'Peso en gramos', 'number')}
          {campo('manoObra', 'Mano de obra (COP)', 'number')}
          {error && <p className="text-sm text-red-700">{error}</p>}
          <button className="w-full rounded-md bg-stone-800 px-4 py-2 text-white disabled:opacity-50" disabled={registrar.isPending}>
            Registrar
          </button>
        </form>
      </section>
    </div>
  )
}
