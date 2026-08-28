import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import type { PropsWithChildren } from 'react'
import { useNavigate } from 'react-router-dom'
import { ConfirmDialog } from './ConfirmDialog'

interface UnsavedChangesState {
  dirty: boolean
  setDirty: (dirty: boolean) => void
  guardAction: (action: () => void) => void
}

const UnsavedChangesContext = createContext<UnsavedChangesState | null>(null)
const warning = 'Kaydedilmemiş değişiklikler var. Sayfadan ayrılırsanız değişiklikler kaybolacak.'

export function UnsavedChangesProvider({ children }: PropsWithChildren): React.JSX.Element {
  const navigate = useNavigate()
  const [dirty, setDirtyState] = useState(false)
  const [pendingAction, setPendingAction] = useState<(() => void) | null>(null)
  const setDirty = useCallback((value: boolean) => {
    setDirtyState(value)
    window.desktop.setUnsavedChanges(value)
  }, [])
  const guardAction = useCallback((action: () => void) => {
    if (!dirty) action()
    else setPendingAction(() => action)
  }, [dirty])

  useEffect(() => {
    const guardLinks = (event: MouseEvent): void => {
      if (!dirty || event.defaultPrevented || event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey) return
      const anchor = (event.target as Element | null)?.closest('a[href]') as HTMLAnchorElement | null
      if (!anchor) return
      const url = new URL(anchor.href, window.location.href)
      if (url.origin !== window.location.origin) return
      event.preventDefault()
      event.stopPropagation()
      setPendingAction(() => () => navigate(`${url.pathname}${url.search}${url.hash}`))
    }
    document.addEventListener('click', guardLinks, true)
    return () => document.removeEventListener('click', guardLinks, true)
  }, [dirty, navigate])

  useEffect(() => () => window.desktop.setUnsavedChanges(false), [])
  const value = useMemo(() => ({ dirty, setDirty, guardAction }), [dirty, setDirty, guardAction])
  return <UnsavedChangesContext.Provider value={value}>{children}
    {pendingAction && <ConfirmDialog title="Kaydedilmemiş değişiklikler" confirmLabel="Değişiklikleri Kaybet"
      danger busy={false} onClose={() => setPendingAction(null)} onConfirm={() => {
        const action = pendingAction
        setPendingAction(null)
        setDirty(false)
        action()
      }}><p>{warning}</p><p>Devam etmek için değişiklikleri kaybetmeyi onaylayın.</p></ConfirmDialog>}
  </UnsavedChangesContext.Provider>
}

export function useUnsavedChanges(dirty?: boolean): UnsavedChangesState {
  const context = useContext(UnsavedChangesContext)
  if (!context) throw new Error('useUnsavedChanges must be used within UnsavedChangesProvider')
  useEffect(() => {
    if (dirty === undefined) return
    context.setDirty(dirty)
    return () => context.setDirty(false)
  }, [dirty, context.setDirty])
  return context
}
