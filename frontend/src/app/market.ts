// Asking the market now for the international gold price and the TRM (cloud only). Used by the ribbon and by
// "Actualizar referencia" when calculating a new base.
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { api } from '../api/client'
import type { MarketCheck } from '../api/types'
import { useToast } from './toast'

export function useRefreshMarket() {
  const queries = useQueryClient()
  const notify = useToast()
  return useMutation({
    mutationFn: () => api<MarketCheck>('POST', '/api/gold/market/refresh'),
    onSuccess: (check) => {
      queries.setQueryData(['market'], check)
      // Show the new quote right away: refetching it from a slow server left the old time on screen for a while.
      if (check.quote) queries.setQueryData(['quote-latest'], check.quote)
      queries.invalidateQueries({ queryKey: ['quote-latest'] })
      queries.invalidateQueries({ queryKey: ['analytics'] })
      notify(check.quote ? 'Precio del oro actualizado' : (check.problem ?? 'No se pudo consultar el mercado'), check.quote ? 'ok' : 'error')
    },
    onError: () => notify('No se pudo consultar el mercado. Intenta de nuevo o regístralo a mano.', 'error'),
  })
}
