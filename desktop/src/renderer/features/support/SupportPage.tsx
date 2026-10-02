import { Link } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { useNotify } from '../../shared/notifications'
import { supportContact } from './supportContact'

const icons = {
  phone: <path d="M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2Z" />,
  mail: <><rect x="3" y="5" width="18" height="14" rx="2" /><path d="m3 7 9 6 9-6" /></>,
  help: <><circle cx="12" cy="12" r="9" /><path d="M9.5 9.5a2.5 2.5 0 1 1 3.5 2.3c-.7.4-1 1-1 1.7" /><path d="M12 17h.01" /></>
}

function CardIcon({ name }: { name: keyof typeof icons }): React.JSX.Element {
  return (
    <span className="contact-icon" aria-hidden="true">
      <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round">{icons[name]}</svg>
    </span>
  )
}

/** Support contact details. The mail link opens the user's own e-mail program with their details filled in. */
export function SupportPage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const notify = useNotify()
  const mailBody = [
    'Merhaba,', '', 'Yardıma ihtiyacım var:', '', '', '—',
    `Organizasyon: ${[currentUser?.organizationName, currentUser?.organizationCode].filter(Boolean).join(' · ') || '—'}`,
    `Kullanıcı: ${currentUser ? `${currentUser.firstName} ${currentUser.lastName} (${currentUser.username})` : '—'}`,
    `Şube: ${selectedBranch ? `${selectedBranch.code} · ${selectedBranch.name}` : '—'}`
  ].join('\n')
  const mailSubject = `HAL ERP Destek${currentUser?.organizationCode ? ` - ${currentUser.organizationCode}` : ''}`
  const mailto = `mailto:${supportContact.email.address}?subject=${encodeURIComponent(mailSubject)}&body=${encodeURIComponent(mailBody)}`

  function composeMail(event: React.MouseEvent<HTMLAnchorElement>): void {
    // The desktop shell opens the default mail program; a plain link click would be blocked by the window guard.
    event.preventDefault()
    const failed = (): void => notify.error(`E-posta uygulaması açılamadı. Adresi seçip kopyalayabilirsiniz: ${supportContact.email.address}`)
    window.desktop.composeMail(supportContact.email.address, mailSubject, mailBody).then(opened => { if (!opened) failed() }, failed)
  }

  return (
    <div className="feature-page support-page support-home">
      <header className="page-header">
        <div>
          <h1>Destek</h1>
          <p className="receipt-number-note">Bir sorunla karşılaştığınızda ya da yardıma ihtiyaç duyduğunuzda bize ulaşın.</p>
        </div>
        <span className="availability-badge"><span className="status-dot ok" aria-hidden="true" />{supportContact.availability}</span>
      </header>

      <div className="support-contact-grid">
        <article className="contact-card">
          <CardIcon name="phone" />
          <h2>Telefon</h2>
          <p className="contact-value">{supportContact.phone.number}</p>
          <p className="contact-note">{supportContact.phone.note}</p>
        </article>
        <article className="contact-card">
          <CardIcon name="mail" />
          <h2>E-posta</h2>
          <a className="contact-value contact-link" href={mailto} onClick={composeMail}>{supportContact.email.address}</a>
          <p className="contact-note">{supportContact.email.note}</p>
        </article>
        <Link className="contact-card contact-card-link" to="/app/support/faq">
          <CardIcon name="help" />
          <h2>Sık sorulan sorular</h2>
          <p className="contact-value">Cevapları görün</p>
          <p className="contact-note">Yaygın soruların yanıtları burada</p>
        </Link>
        <Link className="contact-card contact-card-link" to="/app/support/diagnostics">
          <CardIcon name="help" />
          <h2>Bağlantı ve Tanılama</h2>
          <p className="contact-value">Bağlantıyı kontrol edin</p>
          <p className="contact-note">Sürüm bilgilerini görün ve güvenli destek JSON dosyasını kaydedin.</p>
        </Link>
      </div>
      <p className="support-footnote">E-posta gönderdiğinizde organizasyon, kullanıcı ve şube bilgileriniz iletiye otomatik eklenir.</p>
    </div>
  )
}
