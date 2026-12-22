// Screens that work on one branch (buying, the shift, the vault, smelting) wait until there is one, and say
// why when there is none instead of letting the server answer "elige una sede".
import type { ReactNode } from 'react'
import { Link } from 'react-router-dom'
import { IconBuildingStore } from '@tabler/icons-react'
import { useSession } from './session'
import { Button, Card, Empty, ErrorNote, Loading } from '../ui/kit'

export default function BranchGate({ children }: { children: ReactNode }) {
  const { isOwner, me, meStatus, branchId, branchesStatus } = useSession()
  if (branchId) return <>{children}</>
  if (!me && meStatus.error)
    return (
      <Card className="mx-auto max-w-lg">
        <Empty icon={<IconBuildingStore size={24} />} title="No se pudieron cargar tus datos">
          <ErrorNote error={meStatus.error} />
          <div className="mt-3">
            <Button onClick={meStatus.retry}>Reintentar</Button>
          </div>
        </Empty>
      </Card>
    )
  if (!me || (isOwner && branchesStatus.loading)) return <Loading label="Cargando sedes…" />

  let body: ReactNode
  if (isOwner && branchesStatus.error) {
    body = (
      <Empty icon={<IconBuildingStore size={24} />} title="No se pudieron cargar las sedes">
        <ErrorNote error={branchesStatus.error} />
        <div className="mt-3">
          <Button onClick={branchesStatus.retry}>Reintentar</Button>
        </div>
      </Empty>
    )
  } else if (isOwner) {
    body = (
      <Empty icon={<IconBuildingStore size={24} />} title="No hay sedes activas">
        Crea o activa una sede para abrir turnos y comprar.
        <div className="mt-4">
          <Link to="/sedes" className="inline-flex h-10 items-center rounded-lg bg-primary px-4 font-semibold text-on-primary hover:bg-primary-hover">
            Ir a Sedes
          </Link>
        </div>
      </Empty>
    )
  } else {
    body = (
      <Empty icon={<IconBuildingStore size={24} />} title="Tu usuario no tiene sede asignada">
        Pídele al dueño que te asigne una sede.
      </Empty>
    )
  }
  return <Card className="mx-auto max-w-lg">{body}</Card>
}
