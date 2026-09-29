import { useCallback, useEffect, useRef, useState } from 'react'
import { ConfirmDialog } from '../../shared/ConfirmDialog'
import { EmptyState } from '../../shared/EmptyState'
import { formatDateTime } from '../../shared/format'
import { UnsavedChangesDialog } from '../../shared/UnsavedChangesDialog'
import { InfoTip } from '../../shared/InfoTip'
import { identityKey, RouteIdentityGuard } from '../definitions/routeIdentity'
import { operationalApi } from './api'
import type { Note, OperationalEntityType } from './types'

export function NotesSection({ entityType, entityId }: { entityType: OperationalEntityType; entityId: string }): React.JSX.Element {
  const contextKey = identityKey(entityType, entityId)
  const identity = useRef(new RouteIdentityGuard())
  identity.current.routeTo(contextKey)
  const [rows, setRows] = useState<Note[]>([]), [loadedContext, setLoadedContext] = useState('')
  const [open, setOpen] = useState(false), [editing, setEditing] = useState<Note | null>(null), [dialogContext, setDialogContext] = useState('')
  const [title, setTitle] = useState(''), [content, setContent] = useState(''), [busy, setBusy] = useState(false), [error, setError] = useState<string | null>(null)
  const [confirmingClose, setConfirmingClose] = useState(false), [archiving, setArchiving] = useState<Note | null>(null)

  const load = useCallback(async (): Promise<void> => {
    const request = identity.current.request(contextKey)
    try {
      const result = await operationalApi.notes(entityType, entityId)
      if (request.isCurrent()) { setRows(result); setLoadedContext(contextKey); setError(null) }
    } catch {
      if (request.isCurrent()) { setRows([]); setLoadedContext(''); setError('Notlar yüklenemedi.') }
    }
  }, [contextKey, entityId, entityType])

  useEffect(() => {
    setRows([]); setLoadedContext(''); setOpen(false); setEditing(null); setDialogContext(''); setTitle(''); setContent('')
    setBusy(false); setError(null); setConfirmingClose(false); setArchiving(null)
    void load()
  }, [load])

  function close(): void {
    if (busy || dialogContext !== contextKey) return
    if (title !== (editing?.title ?? '') || content !== (editing?.content ?? '')) setConfirmingClose(true)
    else setOpen(false)
  }

  function show(note?: Note): void {
    if (loadedContext !== contextKey || (note && !rows.some(row => row.id === note.id))) return
    setEditing(note ?? null); setTitle(note?.title ?? ''); setContent(note?.content ?? ''); setDialogContext(contextKey); setOpen(true)
  }

  async function save(): Promise<void> {
    if (!content.trim() || dialogContext !== contextKey || loadedContext !== contextKey) return
    const request = identity.current.request(contextKey)
    const target = editing && rows.some(row => row.id === editing.id) ? editing : null
    if (editing && !target) return
    const body = { entityType, entityId, title, content }
    setBusy(true); setError(null)
    try {
      if (target) await operationalApi.updateNote(target.id, body)
      else await operationalApi.createNote(body)
      if (!request.isCurrent()) return
      setOpen(false); setEditing(null); setDialogContext(''); await load()
    } catch { if (request.isCurrent()) setError('Not kaydedilemedi.') }
    finally { if (request.isCurrent()) setBusy(false) }
  }

  async function archive(note: Note): Promise<void> {
    if (loadedContext !== contextKey || !rows.some(row => row.id === note.id) || archiving?.id !== note.id) return
    const request = identity.current.request(contextKey)
    setBusy(true); setError(null)
    try {
      await operationalApi.archiveNote(note.id)
      if (!request.isCurrent()) return
      setArchiving(null); await load()
    } catch { if (request.isCurrent()) { setError('Not arşivlenemedi.'); setArchiving(null) } }
    finally { if (request.isCurrent()) setBusy(false) }
  }

  const currentRows = loadedContext === contextKey ? rows : []
  return <section className="table-card detail-section notes-section"><div className="section-heading"><div><h2>Notlar<InfoTip text="Bu kayda bağlı operasyon notları." /></h2></div><button className="primary-button compact" disabled={loadedContext !== contextKey || busy} onClick={() => show()}>Not Ekle</button></div>{error && <div className="page-error">{error}</div>}{currentRows.length === 0 ? <EmptyState title="Henüz not bulunmuyor" description="Bu kayda ilk operasyon notunu ekleyerek açıklamaları tek yerde tutabilirsiniz." compact /> : <div className="notes-list">{currentRows.map(note => <article key={note.id} className={note.archivedAt ? 'readonly-note' : 'form-card'}><div className="section-heading"><div><strong>{note.title || 'Başlıksız not'}</strong><small>{note.authorName} · {formatDateTime(note.createdAt)}{note.updatedAt !== note.createdAt ? ' · güncellendi' : ''}</small></div>{note.editable && <div className="toolbar-actions"><button className="secondary-button" disabled={busy} onClick={() => show(note)}>Düzenle</button><button className="danger-button" disabled={busy} onClick={() => setArchiving(note)}>Arşivle</button></div>}</div><p className="note-content">{note.content}</p>{note.archivedAt && <small>Arşivlendi: {formatDateTime(note.archivedAt)}</small>}</article>)}</div>}
    {open && dialogContext === contextKey && !confirmingClose && <ConfirmDialog title={editing ? 'Notu Düzenle' : 'Not Ekle'} confirmLabel="Kaydet" busy={busy} onClose={close} onConfirm={() => void save()}><label className="field"><span>Başlık (isteğe bağlı)</span><input maxLength={150} value={title} onChange={event => setTitle(event.target.value)} /></label><label className="field"><span>Not</span><textarea autoFocus maxLength={2000} rows={6} value={content} onChange={event => setContent(event.target.value)} /></label></ConfirmDialog>}
    {archiving && loadedContext === contextKey && currentRows.some(row => row.id === archiving.id) && <ConfirmDialog title="Not arşivlensin mi?" confirmLabel="Arşivle" busy={busy} onClose={() => setArchiving(null)} onConfirm={() => void archive(archiving)}><p>Bu not arşive taşınacak ve kayıt üzerinde artık listelenmeyecek.</p></ConfirmDialog>}
    {confirmingClose && dialogContext === contextKey && <UnsavedChangesDialog onStay={() => setConfirmingClose(false)} onLeave={() => { setConfirmingClose(false); setOpen(false); setEditing(null); setDialogContext('') }} />}
  </section>
}
