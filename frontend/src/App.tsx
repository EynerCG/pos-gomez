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
import BranchesPage from './pages/BranchesPage'
import BranchGate from './app/BranchGate'

export default function App() {
  const { session } = useSession()
  if (!session) return <Login />
  return (
    <Routes>
      <Route element={<Shell />}>
        <Route path="/comprar" element={<BranchGate><PurchaseDesk /></BranchGate>} />
        <Route path="/turno" element={<BranchGate><ShiftPage /></BranchGate>} />
        <Route path="/boveda" element={<BranchGate><VaultPage /></BranchGate>} />
        <Route path="/fundicion" element={<BranchGate><SmeltingPage /></BranchGate>} />
        <Route path="/tablero" element={<DashboardPage />} />
        <Route path="/base" element={<RatesPage />} />
        <Route path="/tarifas" element={<Navigate to="/base" replace />} />
        <Route path="/reportes" element={<ReportsPage />} />
        <Route path="/sedes" element={<BranchesPage />} />
        <Route path="*" element={<Navigate to="/comprar" replace />} />
      </Route>
    </Routes>
  )
}
