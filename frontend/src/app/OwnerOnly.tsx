// Administration screens: the server refuses anyone else, and here the screen says so instead of failing.
import type { ReactNode } from 'react'
import { IconLock } from '@tabler/icons-react'
import { useSession } from './session'
import { Button, Card, Empty, ErrorNote, Loading } from '../ui/kit'

export default function OwnerOnly({ children }: { children: ReactNode }) {
  const { isOwner, me, meStatus } = useSession()
  if (isOwner) return <>{children}</>
  if (!me && !meStatus.error) return <Loading />
  return (
    <Card className="mx-auto max-w-lg">
      {me ? (
        <Empty icon={<IconLock size={24} />} title="Esta sección es solo para el dueño" />
      ) : (
        <Empty icon={<IconLock size={24} />} title="No se pudieron cargar tus datos">
          <ErrorNote error={meStatus.error} />
          <div className="mt-3">
            <Button onClick={meStatus.retry}>Reintentar</Button>
          </div>
        </Empty>
      )}
    </Card>
  )
}
