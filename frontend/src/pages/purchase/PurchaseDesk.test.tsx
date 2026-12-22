// Paying from the desk: the receipt goes to the purchase that was paid, and the shortcut obeys the same rules as the button.
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { loadDrafts, newDraft, newLine, saveDrafts, type LineDraft } from './draft'
import { RATES, SETTINGS } from './testRates'

const api = vi.hoisted(() => vi.fn())
vi.mock('../../api/client', async (original) => ({ ...(await original<object>()), api }))
vi.mock('../../app/session', () => ({ useSession: () => ({ branchId: 'b-1', isOwner: false, session: { user: { id: 'u-1' } } }) }))
const { default: PurchaseDesk } = await import('./PurchaseDesk')

let finishPayment: (purchase: object) => void
const paid = () => api.mock.calls.filter(([method, path]) => method === 'POST' && path === '/api/purchases')

function open(...drafts: { name: string; line: Partial<LineDraft> }[]) {
  saveDrafts(
    'u-1',
    drafts.map(({ name, line }) => {
      const d = newDraft('k-18K')
      return { ...d, seller: { ...d.seller, documentNumber: '1020300', name, dataConsent: true }, lines: [{ ...newLine('k-18K'), ...line }] }
    }),
  )
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <MemoryRouter>
        <PurchaseDesk />
      </MemoryRouter>
    </QueryClientProvider>,
  )
}
const payShortcut = () => fireEvent.keyDown(window, { key: 'Enter', ctrlKey: true })

beforeEach(() => {
  sessionStorage.clear()
  api.mockReset()
  api.mockImplementation((method: string, path: string) => {
    if (method === 'POST') return new Promise((resolve) => (finishPayment = resolve))
    if (path === '/api/gold/rates') return Promise.resolve(RATES)
    if (path === '/api/settings') return Promise.resolve(SETTINGS)
    if (path === '/api/shifts/current') return Promise.resolve({ id: 's-1', expectedCash: 50_000_000 })
    return Promise.resolve(null)
  })
})
afterEach(cleanup)

it('gives the receipt to the purchase that was paid after moving to another tab', async () => {
  open({ name: 'Ana', line: { purity: '750', weight: '10' } }, { name: 'Luis', line: { purity: '750', weight: '2' } })
  await screen.findByRole('button', { name: 'Ana' })
  payShortcut()
  await waitFor(() => expect(paid()).toHaveLength(1))
  fireEvent.click(screen.getByRole('button', { name: 'Luis' }))
  finishPayment({ id: 'p-1', number: 'C1-000001' })
  await waitFor(() => expect(loadDrafts('u-1')[0].purchaseId).toBe('p-1'))
  expect(loadDrafts('u-1')[1].purchaseId).toBeUndefined()
})

it('does not pay with the shortcut a purchase whose button is blocked', async () => {
  open({ name: 'Ana', line: { purity: '750', weight: '10', deduction: '150' } })
  const button = await screen.findByRole('button', { name: /^Pagar/ })
  expect((button as HTMLButtonElement).disabled).toBe(true)
  payShortcut()
  expect(paid()).toHaveLength(0)
})
