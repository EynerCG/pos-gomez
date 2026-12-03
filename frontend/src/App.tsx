import { Navigate, Route, Routes } from 'react-router-dom'
import { useSession } from './app/session'
import Shell from './app/Shell'
import Login from './pages/Login'
import PurchaseDesk from './pages/purchase/PurchaseDesk'
import ShiftPage from './pages/ShiftPage'
import VaultPage from './pages/VaultPage'
import SmeltingPage from './pages/SmeltingPage'
import DashboardPage from './pages/DashboardPage'
import RatesPage from './pages/RatesPage'
import ReportsPage from './pages/ReportsPage'

export default function App() {
  const { session } = useSession()
  if (!session) return <Login />
  return (
    <Routes>
      <Route element={<Shell />}>
        <Route path="/comprar" element={<PurchaseDesk />} />
        <Route path="/turno" element={<ShiftPage />} />
        <Route path="/boveda" element={<VaultPage />} />
        <Route path="/fundicion" element={<SmeltingPage />} />
        <Route path="/tablero" element={<DashboardPage />} />
        <Route path="/tarifas" element={<RatesPage />} />
        <Route path="/reportes" element={<ReportsPage />} />
        <Route path="*" element={<Navigate to="/comprar" replace />} />
      </Route>
    </Routes>
  )
}
