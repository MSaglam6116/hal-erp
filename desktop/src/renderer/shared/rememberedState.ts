import { useCallback, useState, type Dispatch, type SetStateAction } from 'react'

/**
 * List filters and search terms survive a trip to a detail page and back. The values live only in this module's
 * memory, so nothing reaches browser storage and everything is dropped when the user signs out or the window closes.
 */
const store = new Map<string, unknown>()

export function clearRememberedState(): void { store.clear() }

export function useRememberedState<T>(key: string, initial: T | (() => T)): [T, Dispatch<SetStateAction<T>>] {
  const [value, setValue] = useState<T>(() => {
    if (store.has(key)) return store.get(key) as T
    return typeof initial === 'function' ? (initial as () => T)() : initial
  })
  const update: Dispatch<SetStateAction<T>> = useCallback(action => {
    setValue(previous => {
      const next = typeof action === 'function' ? (action as (value: T) => T)(previous) : action
      store.set(key, next)
      return next
    })
  }, [key])
  return [value, update]
}
