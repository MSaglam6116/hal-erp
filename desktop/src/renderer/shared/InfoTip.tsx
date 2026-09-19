import { useEffect, useId, useState } from 'react'

interface InfoTipProps {
  /** Supplementary explanation. Warnings and rules the user must see belong in the page, not here. */
  text: string
  label?: string
  align?: 'start' | 'center' | 'end'
}

/** Small "i" that explains a card or field on hover, keyboard focus, or click; Escape closes it. */
export function InfoTip({ text, label = 'Açıklamayı göster', align = 'center' }: InfoTipProps): React.JSX.Element {
  const [hover, setHover] = useState(false)
  const [focus, setFocus] = useState(false)
  const [pinned, setPinned] = useState(false)
  const id = useId()
  const visible = hover || focus || pinned

  useEffect(() => {
    if (!visible) return
    const close = (event: KeyboardEvent): void => {
      if (event.key === 'Escape') { setHover(false); setPinned(false); setFocus(false) }
    }
    document.addEventListener('keydown', close)
    return () => document.removeEventListener('keydown', close)
  }, [visible])

  return (
    <span className="info-tip" onMouseEnter={() => setHover(true)} onMouseLeave={() => setHover(false)}>
      <button type="button" className="info-tip-button" aria-label={label} aria-describedby={visible ? id : undefined}
        aria-expanded={visible} onFocus={() => setFocus(true)} onBlur={() => { setFocus(false); setPinned(false) }}
        onClick={() => setPinned(value => !value)}>
        <svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <circle cx="12" cy="12" r="9" /><path d="M12 11v5" /><path d="M12 8h.01" />
        </svg>
      </button>
      {visible && <span role="tooltip" id={id} className={`info-tip-bubble align-${align}`}>{text}</span>}
    </span>
  )
}
