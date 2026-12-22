import { Navigate, Route, Routes, useLocation } from 'react-router-dom'
import { useSession } from './app/session'
import Shell from './app/Shell'
import Login from './pages/Login'
import PurchaseDesk from './pages/purchase/PurchaseDesk'
import ShiftPage from './pages/ShiftPage'
import VaultPage from './pages/VaultPage'
import SmeltingPage from './pages/SmeltingPage'
import DashboardPage from './pages/DashboardPage'
import ReportsPage from './pages/ReportsPage'
import BranchesPage from './pages/BranchesPage'
import PurchasesPage from './pages/PurchasesPage'
import PurchasePage from './pages/PurchasePage'
import SellersPage from './pages/SellersPage'
import UsersPage from './pages/UsersPage'
import StationsPage from './pages/StationsPage'
import SettingsPage from './pages/SettingsPage'
import AuditPage from './pages/AuditPage'
import BranchGate from './app/BranchGate'
import OwnerOnly from './app/OwnerOnly'

/** The base now lives in "Comprar oro": old links open its panels there. */
function BaseRedirect() {
  const { hash } = useLocation()
  const panel = hash === '#calcular-base' || hash === '#cotizacion-manual' ? 'nueva-base' : 'precios'
  return <Navigate to={`/comprar?panel=${panel}`} replace />
}

export default function App() {
  const { session } = useSession()
  if (!session) return <Login />
  return (
    <Routes>
      <Route element={<Shell />}>
        <Route path="/comprar" element={<BranchGate><PurchaseDesk /></BranchGate>} />
        <Route path="/compras" element={<BranchGate><PurchasesPage /></BranchGate>} />
        <Route path="/compras/:id" element={<PurchasePage />} />
        <Route path="/vendedores" element={<SellersPage />} />
        <Route path="/turno" element={<BranchGate><ShiftPage /></BranchGate>} />
        <Route path="/boveda" element={<BranchGate><VaultPage /></BranchGate>} />
        <Route path="/fundicion" element={<BranchGate><SmeltingPage /></BranchGate>} />
        <Route path="/tablero" element={<DashboardPage />} />
        <Route path="/base" element={<BaseRedirect />} />
        <Route path="/tarifas" element={<BaseRedirect />} />
        <Route path="/reportes" element={<ReportsPage />} />
        <Route path="/sedes" element={<BranchesPage />} />
        <Route path="/usuarios" element={<OwnerOnly><UsersPage /></OwnerOnly>} />
        <Route path="/cajas" element={<OwnerOnly><StationsPage /></OwnerOnly>} />
        <Route path="/ajustes" element={<OwnerOnly><SettingsPage /></OwnerOnly>} />
        <Route path="/auditoria" element={<OwnerOnly><AuditPage /></OwnerOnly>} />
        <Route path="*" element={<Navigate to="/comprar" replace />} />
      </Route>
    </Routes>
  )
}
