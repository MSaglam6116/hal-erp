import { useEffect, useRef, useState, type Dispatch, type RefObject, type SetStateAction } from 'react'

/** Open/close state for a small anchored panel: closes on outside click and on Escape. */
export function usePopover(): { open: boolean; setOpen: Dispatch<SetStateAction<boolean>>; ref: RefObject<HTMLDivElement | null> } {
  const [open, setOpen] = useState(false)
  const ref = useRef<HTMLDivElement>(null)
  useEffect(() => {
    if (!open) return
    const closeOutside = (event: MouseEvent): void => {
      if (!ref.current?.contains(event.target as Node)) setOpen(false)
    }
    const closeOnEscape = (event: KeyboardEvent): void => { if (event.key === 'Escape') setOpen(false) }
    document.addEventListener('mousedown', closeOutside)
    document.addEventListener('keydown', closeOnEscape)
    return () => {
      document.removeEventListener('mousedown', closeOutside)
      document.removeEventListener('keydown', closeOnEscape)
    }
  }, [open])
  return { open, setOpen, ref }
}
