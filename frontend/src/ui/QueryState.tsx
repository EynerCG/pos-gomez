// What a list shows while it loads, when it fails (with a way to try again) and when it has nothing.
import type { ReactNode } from 'react'
import { Button, ErrorNote, Loading } from './kit'

interface Query {
  isLoading: boolean
  error: unknown
  refetch: () => unknown
}

export default function QueryState({ query, empty, children }: { query: Query; empty?: ReactNode; children: ReactNode }) {
  if (query.isLoading) return <Loading />
  if (query.error)
    return (
      <div className="flex flex-col items-start gap-3 p-5">
        <ErrorNote error={query.error} />
        <Button onClick={() => query.refetch()}>Reintentar</Button>
      </div>
    )
  return <>{empty ?? children}</>
}
