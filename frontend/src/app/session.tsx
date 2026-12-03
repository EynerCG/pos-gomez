// Who is signed in and which branch they are working on. The owner picks a branch (all branches visible);
// an administrator always works on their own. On a station the cloud's branch list does not exist, so the
// server decides the branch.
import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { api, login as apiLogin, logout as apiLogout, readSession } from '../api/client'
import type { Branch, LoginResponse, Me } from '../api/types'

interface SessionValue {
  session: LoginResponse | null
  me: Me | undefined
  isOwner: boolean
  branches: Branch[]
  /** State of the owner's branch list: a failure is shown, never mistaken for "no branches". */
  branchesStatus: { loading: boolean; error: unknown; retry: () => void }
  branchId: string | undefined
  branchName: string | undefined
  setBranchId: (id: string) => void
  signIn: (username: string, password: string) => Promise<void>
  signOut: () => Promise<void>
}

const SessionContext = createContext<SessionValue | null>(null)
const BRANCH_KEY = 'pos.branch'

export function SessionProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState(readSession)
  const [chosenBranch, setChosenBranch] = useState(() => localStorage.getItem(BRANCH_KEY) ?? undefined)
  const queries = useQueryClient()

  useEffect(() => {
    const sync = () => setSession(readSession())
    window.addEventListener('pos-session', sync)
    return () => window.removeEventListener('pos-session', sync)
  }, [])

  const me = useQuery({
    queryKey: ['me', session?.user?.id],
    queryFn: () => api<Me>('GET', '/api/auth/me'),
    enabled: !!session,
    staleTime: 5 * 60_000,
  })

  const isOwner = me.data?.role === 'OWNER'
  const branches = useQuery({
    queryKey: ['branches'],
    queryFn: () => api<Branch[]>('GET', '/api/branches'),
    enabled: !!session && isOwner,
    staleTime: 60_000,
  })

  const active = (branches.data ?? []).filter((b) => b.active !== false)
  const branchId = isOwner
    ? active.find((b) => b.id === chosenBranch)?.id ?? active[0]?.id
    : me.data?.branchId
  const branchName = active.find((b) => b.id === branchId)?.name

  const value = useMemo<SessionValue>(
    () => ({
      session,
      me: me.data,
      isOwner,
      branches: active,
      branchesStatus: { loading: branches.isLoading, error: branches.error, retry: () => void branches.refetch() },
      branchId,
      branchName,
      setBranchId: (id) => {
        localStorage.setItem(BRANCH_KEY, id)
        setChosenBranch(id)
      },
      signIn: async (username, password) => {
        await apiLogin(username, password)
        queries.clear()
      },
      signOut: async () => {
        await apiLogout()
        queries.clear()
      },
    }),
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [session, me.data, isOwner, branches.data, branches.isLoading, branches.error, branchId, branchName],
  )
  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>
}

export function useSession() {
  const value = useContext(SessionContext)
  if (!value) throw new Error('useSession outside SessionProvider')
  return value
}
