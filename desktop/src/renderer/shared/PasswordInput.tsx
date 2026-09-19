import { useState } from 'react'

type PasswordInputProps = Omit<React.InputHTMLAttributes<HTMLInputElement>, 'type'>

/** Password field with a show/hide eye, the same control the sign-in page uses. */
export function PasswordInput(props: PasswordInputProps): React.JSX.Element {
  const [visible, setVisible] = useState(false)
  const label = visible ? 'Şifreyi gizle' : 'Şifreyi göster'
  return (
    <span className="password-field">
      <input {...props} type={visible ? 'text' : 'password'} />
      <button type="button" className="password-toggle" aria-pressed={visible} aria-label={label} title={label} onClick={() => setVisible(value => !value)}>
        <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12Z" /><circle cx="12" cy="12" r="3" />{visible && <path d="M3 3l18 18" />}
        </svg>
      </button>
    </span>
  )
}
