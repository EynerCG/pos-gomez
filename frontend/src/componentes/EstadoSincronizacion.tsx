import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { api, fechaHora } from '../api/cliente'

/** Solo aparece cuando la app habla con el servidor local de una caja. */
export default function EstadoSincronizacion() {
  const cliente = useQueryClient()
  const estado = useQuery({
    queryKey: ['sync'],
    queryFn: api.estadoSync,
    refetchInterval: 5000,
    retry: false,
  })
  const ahora = useMutation({
    mutationFn: api.sincronizarAhora,
    onSuccess: () => cliente.invalidateQueries(),
  })

  if (!estado.data) return null
  const { ventasPendientes, ultimaSincronizacion, ultimoError } = estado.data
  const sinConexion = Boolean(ultimoError)

  return (
    <div className="flex items-center gap-3 text-xs">
      <span className={`rounded-full px-2 py-1 font-medium ${sinConexion ? 'bg-red-100 text-red-800' : 'bg-emerald-100 text-emerald-800'}`}>
        {sinConexion ? 'Sin conexión con la nube' : 'Sincronizado'}
      </span>
      <span className="text-stone-600">
        {ventasPendientes} venta(s) por subir
        {ultimaSincronizacion && ` · última: ${fechaHora(ultimaSincronizacion)}`}
      </span>
      <button
        onClick={() => ahora.mutate()}
        disabled={ahora.isPending}
        className="rounded-md border border-stone-300 px-2 py-1 hover:bg-stone-100 disabled:opacity-50"
      >
        {ahora.isPending ? 'Sincronizando…' : 'Sincronizar'}
      </button>
    </div>
  )
}
