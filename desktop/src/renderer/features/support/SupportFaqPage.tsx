import { useState } from 'react'
import { Link } from 'react-router-dom'
import { supportFaq } from './supportContact'

/** Frequently asked questions, grouped by topic and searchable. */
export function SupportFaqPage(): React.JSX.Element {
  const [query, setQuery] = useState('')
  const term = query.trim().toLocaleLowerCase('tr-TR')
  const groups = supportFaq
    .map(group => ({ ...group, items: group.items.filter(item => !term || `${item.question} ${item.answer}`.toLocaleLowerCase('tr-TR').includes(term)) }))
    .filter(group => group.items.length > 0)

  return (
    <div className="feature-page support-page">
      <nav className="report-crumb" aria-label="Konum"><Link to="/app/support">Destek</Link><span aria-hidden="true"> › </span><span>Sık sorulan sorular</span></nav>
      <header className="page-header">
        <h1>Sık sorulan sorular</h1>
        <label className="report-search"><span className="sr-only">Soru ara</span>
          <input type="search" value={query} maxLength={80} placeholder="Soru ara" onChange={event => setQuery(event.target.value)} /></label>
      </header>
      {groups.length === 0
        ? <p className="report-empty">Aramanızla eşleşen soru yok. Cevabı bulamadıysanız <Link to="/app/support">bize ulaşın</Link>.</p>
        : groups.map(group => <section className="dashboard-panel faq-group" key={group.title} aria-label={group.title}>
          <h2 className="report-section-title">{group.title}</h2>
          <div className="faq-list">
            {group.items.map(item => <details key={item.question}><summary>{item.question}</summary><p>{item.answer}</p></details>)}
          </div>
        </section>)}
    </div>
  )
}
