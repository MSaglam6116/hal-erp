import { useAuth } from '../auth/AuthContext'

interface PrintLetterheadProps {
  /** Document name, e.g. "Satış SAT-000012". */
  title: string
  /** Second line, e.g. the period or party. */
  subtitle?: string
}

/** Letterhead that appears only on paper / PDF: organization, branch, document, who printed it and when. */
export function PrintLetterhead({ title, subtitle }: PrintLetterheadProps): React.JSX.Element {
  const { sessionUser, selectedBranch } = useAuth()
  const organization = sessionUser && 'organizationName' in sessionUser ? sessionUser.organizationName : null
  const printedAt = new Date().toLocaleString('tr-TR', { dateStyle: 'medium', timeStyle: 'short' })
  return (
    <div className="print-letterhead" aria-hidden="true">
      <div className="print-brand"><strong>HAL ERP</strong><span>{organization ?? ''}</span>{selectedBranch && <span>{selectedBranch.code} · {selectedBranch.name}</span>}</div>
      <div className="print-title"><strong>{title}</strong>{subtitle && <span>{subtitle}</span>}<span>Oluşturan: {sessionUser ? `${sessionUser.firstName} ${sessionUser.lastName}`.trim() || sessionUser.username : '—'} · {printedAt}</span></div>
    </div>
  )
}
