import { useAuth } from '../auth/AuthContext'

interface SignatureParty {
  /** Role on the document, e.g. "Teslim eden". */
  title: string
  /** Pre-filled name; leave undefined for a blank line to be written by hand. */
  name?: string
  /** Second line under the title, e.g. the company the signer represents. */
  note?: string
}

interface PrintSignaturesProps {
  parties: [SignatureParty, SignatureParty]
  /** Fill the first party with the signed-in user (the person who prepared the document). */
  preparedByCurrentUser?: boolean
}

/** Signature block that appears only on paper / PDF, kept together at the end of the document. */
export function PrintSignatures({ parties, preparedByCurrentUser = false }: PrintSignaturesProps): React.JSX.Element {
  const { sessionUser } = useAuth()
  const preparer = sessionUser ? (`${sessionUser.firstName} ${sessionUser.lastName}`.trim() || sessionUser.username) : undefined
  const resolved = parties.map((party, index) => index === 0 && preparedByCurrentUser && !party.name ? { ...party, name: preparer } : party)
  return (
    <section className="print-signatures" aria-hidden="true">
      {resolved.map(party => (
        <div className="print-signature" key={party.title}>
          <strong>{party.title}</strong>
          {party.note && <small>{party.note}</small>}
          <dl>
            <div><dt>Ad Soyad</dt><dd>{party.name ?? ''}</dd></div>
            <div><dt>İmza / Kaşe</dt><dd /></div>
            <div><dt>Tarih</dt><dd /></div>
          </dl>
        </div>
      ))}
    </section>
  )
}
