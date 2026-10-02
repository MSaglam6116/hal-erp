import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react'
import type { PropsWithChildren } from 'react'
import { useNavigate } from 'react-router-dom'
import { UnsavedChangesDialog } from './UnsavedChangesDialog'
import { isRendererNavigation } from '../../shared/rendererNavigation'

interface UnsavedChangesState {
  dirty: boolean
  setDirty: (dirty: boolean) => void
  guardAction: (action: () => void) => void
}

const UnsavedChangesContext = createContext<UnsavedChangesState | null>(null)

export function UnsavedChangesProvider({ children }: PropsWithChildren): React.JSX.Element {
  const navigate = useNavigate()
  const [dirty, setDirtyState] = useState(false)
  const dirtyRef = useRef(false)
  const [pendingAction, setPendingAction] = useState<(() => void) | null>(null)
  const setDirty = useCallback((value: boolean) => {
    dirtyRef.current = value
    setDirtyState(value)
    if (!value) setPendingAction(null)
    window.desktop.setUnsavedChanges(value)
  }, [])
  const guardAction = useCallback((action: () => void) => {
    if (!dirtyRef.current) action()
    else setPendingAction(() => action)
  }, [])

  useEffect(() => {
    const guardLinks = (event: MouseEvent): void => {
      if (!dirtyRef.current || event.defaultPrevented || event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey) return
      const anchor = (event.target as Element | null)?.closest('a[href]') as HTMLAnchorElement | null
      if (!anchor) return
      const url = new URL(anchor.href, window.location.href)
      if (!isRendererNavigation(url.href, window.location.href)) return
      event.preventDefault()
      event.stopPropagation()
      setPendingAction(() => () => navigate(`${url.pathname}${url.search}${url.hash}`))
    }
    document.addEventListener('click', guardLinks, true)
    return () => document.removeEventListener('click', guardLinks, true)
  }, [navigate])

  useEffect(() => () => window.desktop.setUnsavedChanges(false), [])
  const value = useMemo(() => ({ dirty, setDirty, guardAction }), [dirty, setDirty, guardAction])
  return <UnsavedChangesContext.Provider value={value}>{children}
    {pendingAction && <UnsavedChangesDialog onStay={() => setPendingAction(null)} onLeave={() => {
        const action = pendingAction
        setPendingAction(null)
        setDirty(false)
        action()
      }} />}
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
