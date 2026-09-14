import { useCallback, useRef, useState } from 'react'

/** Acquire synchronously, before React renders the disabled button. Always release in finally. */
export function useSubmissionLock(): readonly [boolean, (pending: boolean) => boolean] {
  const locked = useRef(false)
  const [pending, setPending] = useState(false)
  const set = useCallback((value: boolean): boolean => {
    if (value && locked.current) return false
    locked.current = value
    setPending(value)
    return true
  }, [])
  return [pending, set] as const
}
