// Short notices at the bottom right ("Compra registrada", "Turno abierto").
import { createContext, useCallback, useContext, useState, type ReactNode } from 'react'
import { IconAlertTriangle, IconCircleCheck } from '@tabler/icons-react'

type Tone = 'ok' | 'error'
interface Toast {
  id: number
  tone: Tone
  text: string
}

const ToastContext = createContext<(text: string, tone?: Tone) => void>(() => undefined)

export function ToastProvider({ children }: { children: ReactNode }) {
  const [toasts, setToasts] = useState<Toast[]>([])
  const notify = useCallback((text: string, tone: Tone = 'ok') => {
    const id = Date.now() + Math.random()
    setToasts((list) => [...list, { id, tone, text }])
    setTimeout(() => setToasts((list) => list.filter((t) => t.id !== id)), 4500)
  }, [])
  return (
    <ToastContext.Provider value={notify}>
      {children}
      <div className="fixed bottom-4 right-4 z-50 flex flex-col gap-2" aria-live="polite">
        {toasts.map((t) => (
          <div
            key={t.id}
            className={`flex items-center gap-2 rounded-xl px-4 py-3 text-sm font-semibold shadow-lg border ${
              t.tone === 'ok' ? 'bg-nav text-nav-ink border-nav-2' : 'bg-danger-soft text-danger border-danger/30'
            }`}
          >
            {t.tone === 'ok' ? <IconCircleCheck size={18} className="text-gold" /> : <IconAlertTriangle size={18} />}
            {t.text}
          </div>
        ))}
      </div>
    </ToastContext.Provider>
  )
}

export const useToast = () => useContext(ToastContext)
