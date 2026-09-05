import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react'
import type { PropsWithChildren, RefObject } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { useUnsavedChanges } from '../shared/UnsavedChangesContext'
import { roleAllowed } from '../navigation'
import { shortcutDefinitions, shortcutDisplay } from './shortcutDefinitions'

export interface ShortcutActions { save?: () => void; cancel?: () => void; refresh?: () => void; focusSearch?: () => void }
interface Registry { register: (actions: RefObject<ShortcutActions>) => () => void; openHelp: () => void }
const Context = createContext<Registry | null>(null)

export function isEditableTarget(target: EventTarget | null): boolean {
  const element = target instanceof Element ? target : null
  return !!element?.closest('input, textarea, select, [contenteditable="true"], [role="combobox"]')
}

export function KeyboardShortcutsProvider({ children }: PropsWithChildren): React.JSX.Element {
  const { currentUser, sessionUser, subscription } = useAuth()
  const { guardAction } = useUnsavedChanges()
  const navigate = useNavigate()
  const location = useLocation()
  const stack = useRef<RefObject<ShortcutActions>[]>([])
  const submittedForms = useRef(new WeakSet<HTMLFormElement>())
  const [helpOpen, setHelpOpen] = useState(false)
  const register = useCallback((actions: RefObject<ShortcutActions>) => {
    stack.current.push(actions)
    return () => { stack.current = stack.current.filter(value => value !== actions) }
  }, [])
  const currentActions = useCallback(() => stack.current.at(-1)?.current ?? {}, [])

  useEffect(() => {
    const handler = (event: KeyboardEvent): void => {
      if (!sessionUser || event.repeat) return
      const key = event.key.length === 1 ? event.key.toLowerCase() : event.key
      const primary = event.ctrlKey || event.metaKey
      if (key === 'F1' && !primary && !event.altKey && !event.shiftKey) {
        if (!helpOpen && document.querySelector('[role="dialog"][aria-modal="true"]')) return
        event.preventDefault(); setHelpOpen(true); return
      }
      if (helpOpen) { if (key === 'Escape') { event.preventDefault(); setHelpOpen(false) }; return }
      const modalOpen = document.querySelector('[role="dialog"][aria-modal="true"]') !== null
      if (modalOpen) return
      const actions = currentActions()
      if (primary && !event.altKey && !event.shiftKey && key === 's') {
        if (actions.save) { event.preventDefault(); actions.save(); return }
        const form = document.activeElement instanceof Element ? document.activeElement.closest('form') : null
        if (form instanceof HTMLFormElement && !submittedForms.current.has(form)) {
          const submitter = [...form.elements].find(element => element instanceof HTMLButtonElement
            && (element.type === 'submit' || !element.hasAttribute('type')) && !element.disabled) as HTMLButtonElement | undefined
          if (submitter) {
            event.preventDefault(); submittedForms.current.add(form); form.requestSubmit(submitter)
            window.setTimeout(() => submittedForms.current.delete(form), 500)
          }
        }
        return
      }
      if (key === 'Escape' && !primary && !event.altKey && !event.shiftKey) {
        if (actions.cancel) { event.preventDefault(); actions.cancel(); return }
        const formFocused = document.activeElement instanceof Element && document.activeElement.closest('form') !== null
        const destination = formFocused ? cancelDestination(location.pathname) : null
        if (destination) { event.preventDefault(); guardAction(() => navigate(destination)); return }
      }
      if (primary && !event.altKey && !event.shiftKey && key === 'k' && actions.focusSearch) {
        event.preventDefault(); actions.focusSearch(); return
      }
      if (primary && event.shiftKey && !event.altKey && key === 'e' && actions.refresh) {
        event.preventDefault(); actions.refresh(); return
      }
      if (isEditableTarget(event.target) && !/^F[2-9]$/.test(key)) return
      const definition = shortcutDefinitions.find(item => item.path && item.key.toLowerCase() === key.toLowerCase()
        && !!item.primary === primary && !!item.alt === event.altKey && !!item.shift === event.shiftKey)
      if (!definition || !roleAllowed(sessionUser.roles, definition.roles)
        || (currentUser && !subscription?.usable)) return
      event.preventDefault()
      guardAction(() => navigate(definition.path!))
    }
    window.addEventListener('keydown', handler)
    return () => window.removeEventListener('keydown', handler)
  }, [currentUser, sessionUser, subscription, currentActions, guardAction, helpOpen, location.pathname, navigate])

  const value = useMemo(() => ({ register, openHelp: () => setHelpOpen(true) }), [register])
  const available = shortcutDefinitions.filter(item => roleAllowed(sessionUser?.roles ?? [], item.roles)
    && (!item.path || !currentUser || subscription?.usable))
  return <Context.Provider value={value}>{children}{helpOpen && <ShortcutHelp definitions={available} onClose={() => setHelpOpen(false)} />}</Context.Provider>
}

function cancelDestination(pathname: string): string | null {
  const fixed: Record<string,string> = {
    '/app/definitions/customers/new': '/app/definitions/customers',
    '/app/definitions/producers/new': '/app/definitions/producers',
    '/app/definitions/products/new': '/app/definitions/products',
    '/app/definitions/companies/new': '/app/definitions/companies',
    '/app/definitions/branches/new': '/app/definitions/branches',
    '/app/definitions/commercial-rules/new': '/app/definitions/commercial-rules',
    '/app/users/new': '/app/users', '/app/treasury/new': '/app/treasury',
    '/app/treasury/transfers/new': '/app/treasury/transfers', '/app/profile/security': '/app'
  }
  if (fixed[pathname]) return fixed[pathname]
  const detailEdit = pathname.match(/^\/app\/(definitions\/(?:customers|producers|products)\/[^/]+)\/edit$/)
  if (detailEdit) return `/app/${detailEdit[1]}`
  const userAccess = pathname.match(/^\/app\/users\/([^/]+)\/access$/)
  if (userAccess) return `/app/users/${userAccess[1]}`
  const ruleClone = pathname.match(/^\/app\/definitions\/commercial-rules\/([^/]+)\/clone$/)
  return ruleClone ? `/app/definitions/commercial-rules/${ruleClone[1]}` : null
}

export function useShortcutActions(actions: ShortcutActions): void {
  const context = useContext(Context)
  if (!context) throw new Error('useShortcutActions must be used within KeyboardShortcutsProvider')
  const latest = useRef(actions); latest.current = actions
  useEffect(() => context.register(latest), [context])
}

export function useShortcutHelp(): () => void {
  const context = useContext(Context)
  if (!context) throw new Error('useShortcutHelp must be used within KeyboardShortcutsProvider')
  return context.openHelp
}

function ShortcutHelp({ definitions, onClose }: { definitions: typeof shortcutDefinitions; onClose: () => void }): React.JSX.Element {
  const closeRef = useRef<HTMLButtonElement>(null)
  useEffect(() => { closeRef.current?.focus() }, [])
  return <div className="modal-backdrop" role="presentation"><section className="shortcut-help" role="dialog" aria-modal="true" aria-labelledby="shortcut-help-title">
    <header><div><p className="eyebrow">Hızlı Operasyon</p><h2 id="shortcut-help-title">Klavye Kısayolları</h2></div><button ref={closeRef} type="button" className="secondary-button" onClick={onClose}>Kapat</button></header>
    {(['Navigasyon','Yeni Kayıt','Form İşlemleri','Liste İşlemleri'] as const).map(category => <section key={category}><h3>{category}</h3><dl>{definitions.filter(item => item.category === category).map(item => <div key={item.id}><dt><kbd>{shortcutDisplay(item, window.desktop.platform)}</kbd></dt><dd><strong>{item.label}</strong><span>{item.description}</span></dd></div>)}</dl></section>)}
  </section></div>
}
