// Name of the business shown in the app. It comes from Ajustes (company name); before signing in, the last one seen
// in this browser, and the first time the one the site was built with (VITE_APP_NAME).
import { useEffect } from 'react'
import { useQuery } from '@tanstack/react-query'
import { settingsQuery } from '../api/queries'
import { useSession } from './session'

const KEY = 'pos.brand'

export const defaultBrand = (): string => localStorage.getItem(KEY) || import.meta.env.VITE_APP_NAME || 'Compraventa de oro'

export function useBrand() {
  const { session } = useSession()
  const settings = useQuery({ ...settingsQuery, enabled: !!session })
  const name = settings.data?.company?.name?.trim() || defaultBrand()
  useEffect(() => {
    document.title = name
    if (settings.data?.company?.name?.trim()) localStorage.setItem(KEY, name)
  }, [name, settings.data])
  return name
}
