import { NavLink, Navigate, Route, Routes } from 'react-router-dom'
import { API_URL } from './api/cliente'
import EstadoSincronizacion from './componentes/EstadoSincronizacion'
import Vender from './paginas/Vender'
import Tarifas from './paginas/Tarifas'
import Inventario from './paginas/Inventario'

const enlace = ({ isActive }: { isActive: boolean }) =>
  `rounded-md px-3 py-2 text-sm font-medium ${isActive ? 'bg-amber-600 text-white' : 'text-stone-700 hover:bg-stone-200'}`

export default function App() {
  return (
    <div className="mx-auto max-w-5xl px-4 py-4">
      <header className="mb-6 flex flex-wrap items-center justify-between gap-3 border-b border-stone-200 pb-4">
        <div>
          <h1 className="text-xl font-semibold">POS Gomez</h1>
          <p className="text-xs text-stone-500">API: {API_URL}</p>
        </div>
        <nav className="flex gap-1">
          <NavLink to="/vender" className={enlace}>Vender</NavLink>
          <NavLink to="/tarifas" className={enlace}>Tarifas</NavLink>
          <NavLink to="/inventario" className={enlace}>Inventario</NavLink>
        </nav>
        <EstadoSincronizacion />
      </header>
      <main>
        <Routes>
          <Route path="/" element={<Navigate to="/vender" replace />} />
          <Route path="/vender" element={<Vender />} />
          <Route path="/tarifas" element={<Tarifas />} />
          <Route path="/inventario" element={<Inventario />} />
        </Routes>
      </main>
    </div>
  )
}
