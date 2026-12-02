// Cliente de la API. La misma app habla con la nube (navegador) o con el servidor
// local de la caja (Tauri / modo caja). Pendiente: generarlo desde el OpenAPI de springdoc.

export const API_URL: string = import.meta.env.VITE_API_URL ?? 'http://localhost:8080'

export type Metal = 'ORO' | 'PLATA' | 'PLATINO'

export interface Tarifa {
  id: string
  metal: Metal
  ventaGramoPuro: number
  compraGramoPuro: number
  vigenteDesde: string
}

export interface Pieza {
  id: string
  codigoBarras: string
  descripcion: string
  metal: Metal
  purezaMilesimas: number
  pesoGramos: number
  manoObra: number
  estado: 'DISPONIBLE' | 'VENDIDA'
}

export interface Cotizacion {
  pieza: Pieza
  precio: number
  tarifaVigenteDesde: string
}

export interface Venta {
  id: string
  claveIdempotencia: string
  piezaId: string
  precio: number
  fecha: string
  estado: 'CONFIRMADA' | 'CONFLICTO'
}

export interface EstadoSync {
  modoLocal: boolean
  ventasPendientes: number
  ultimaSincronizacion: string | null
  ultimoError: string | null
}

export class ErrorApi extends Error {
  constructor(public estado: number, mensaje: string) {
    super(mensaje)
  }
}

async function pedir<T>(ruta: string, opciones: RequestInit = {}): Promise<T> {
  const respuesta = await fetch(API_URL + ruta, {
    ...opciones,
    headers: { 'Content-Type': 'application/json', ...opciones.headers },
  })
  if (!respuesta.ok) {
    // El backend responde ProblemDetail (RFC 9457): se muestra su "detail", nunca se oculta el error.
    const cuerpo = await respuesta.json().catch(() => null)
    throw new ErrorApi(respuesta.status, cuerpo?.detail ?? `Error ${respuesta.status}`)
  }
  return respuesta.json() as Promise<T>
}

export const api = {
  tarifas: () => pedir<Tarifa[]>('/api/tarifas'),
  actualizarTarifa: (metal: Metal, ventaGramoPuro: number, compraGramoPuro: number) =>
    pedir<Tarifa>(`/api/tarifas/${metal}`, {
      method: 'PUT',
      body: JSON.stringify({ ventaGramoPuro, compraGramoPuro }),
    }),
  piezas: () => pedir<Pieza[]>('/api/piezas'),
  registrarPieza: (datos: Omit<Pieza, 'id' | 'estado'>) =>
    pedir<Pieza>('/api/piezas', { method: 'POST', body: JSON.stringify(datos) }),
  cotizar: (codigoBarras: string) =>
    pedir<Cotizacion>(`/api/piezas/${encodeURIComponent(codigoBarras)}/precio`),
  vender: (claveIdempotencia: string, codigoBarras: string) =>
    pedir<Venta>('/api/ventas', { method: 'POST', body: JSON.stringify({ claveIdempotencia, codigoBarras }) }),
  ventas: () => pedir<Venta[]>('/api/ventas'),
  // Solo existe en el servidor local de la caja; en la nube responde 404.
  estadoSync: () => pedir<EstadoSync>('/api/sync/estado'),
  sincronizarAhora: () => pedir<EstadoSync>('/api/sync/ahora', { method: 'POST' }),
}

const formatoPesos = new Intl.NumberFormat('es-CO', {
  style: 'currency',
  currency: 'COP',
  maximumFractionDigits: 0,
})

export const pesos = (valor: number) => formatoPesos.format(valor)

export const fechaHora = (iso: string) =>
  new Date(iso).toLocaleString('es-CO', { dateStyle: 'short', timeStyle: 'short' })
