import { useCallback, useEffect, useState } from 'react'
import { Link, Navigate, useParams } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { ConfirmDialog } from '../../shared/ConfirmDialog'
import { formatDateTime } from '../../shared/format'
import { usersApi } from './api'
import { BranchAccessList } from './components/BranchAccessList'
import { RoleBadge } from './components/RoleBadge'
import { UserStatusBadge } from './components/UserStatusBadge'
import { userError } from './shared'
import type { UserResponse } from './types'

export function UserDetailPage(): React.JSX.Element {
  const { userId } = useParams(); const { currentUser } = useAuth()
  const [user,setUser]=useState<UserResponse|null>(null); const [loading,setLoading]=useState(true); const [busy,setBusy]=useState(false); const [confirm,setConfirm]=useState(false); const [error,setError]=useState<string|null>(null)
  const allowed=currentUser?.roles.includes('ORG_ADMIN')??false
  const load=useCallback(async()=>{if(!userId)return;setLoading(true);setError(null);try{setUser(await usersApi.get(userId))}catch(caught){setError(userError(caught,'Kullanıcı yüklenemedi.'))}finally{setLoading(false)}},[userId]);useEffect(()=>{if(allowed)void load()},[allowed,load])
  if(!allowed)return <Navigate to="/app" replace/>
  async function toggle():Promise<void>{if(!userId||!user)return;setBusy(true);setError(null);try{setUser(await usersApi.setActive(userId,!user.active));setConfirm(false)}catch(caught){setError(userError(caught,'Kullanıcı durumu değiştirilemedi.'))}finally{setBusy(false)}}
  if(loading&&!user)return <div className="loading-state page-loading">Kullanıcı yükleniyor…</div>
  if(!user)return <div className="feature-page"><header className="page-header"><h1>Kullanıcı</h1><Link className="secondary-link" to="/app/users">Listeye Dön</Link></header>{error&&<div className="page-error">{error}</div>}</div>
  const self=user.id===currentUser?.id;const admin=user.roles.includes('ORG_ADMIN')
  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Kullanıcı Detayı</p><div className="title-with-status"><h1>{user.username}</h1><UserStatusBadge active={user.active}/>{self&&<span className="self-badge">Bu sizsiniz</span>}</div><p>{user.firstName} {user.lastName}</p></div><div className="toolbar-actions"><Link className="secondary-link" to="/app/users">Listeye Dön</Link>{!self&&(user.active?<button className="danger-button" onClick={()=>setConfirm(true)}>Pasife Al</button>:<button className="primary-button compact" disabled={busy} onClick={()=>void toggle()}>Aktif Et</button>)}</div></header>
    {self&&<div className="organization-notice">Kendi hesabınızı pasife alma aksiyonu oturum ve yönetim erişimi kaybını önlemek için bu arayüzde sunulmaz.</div>}{error&&<div className="page-error">{error}</div>}
    <section className="form-card detail-grid"><div className="detail-item"><span>Kullanıcı Adı</span><strong>{user.username}</strong></div><div className="detail-item"><span>Ad Soyad</span><strong>{user.firstName} {user.lastName}</strong></div><div className="detail-item"><span>E-posta</span><strong>{user.email||'—'}</strong></div><div className="detail-item"><span>Organizasyon</span><strong>Mevcut organizasyon</strong></div><div className="detail-item"><span>Oluşturma</span><strong>{formatDateTime(user.createdAt)}</strong></div><div className="detail-item"><span>Son Güncelleme</span><strong>{formatDateTime(user.updatedAt)}</strong></div><div className="detail-item detail-wide"><span>Roller</span><div className="access-chips">{user.roles.map(role=><RoleBadge role={role} key={role}/>)}</div></div><div className="detail-item detail-wide"><span>Erişilebilir Şubeler</span><BranchAccessList branches={user.accessibleBranches}/></div></section>
    <div className="readonly-note rule-notice">Rol ve şube atamaları mevcut sürümde kullanıcı oluşturulurken belirlenir; detay ekranı bu alanlar için salt okunurdur.</div><div className="info-panel"><h2>Pasif kullanıcı davranışı</h2><p>Pasif kullanıcı sisteme giriş yapamaz ve mevcut JWT oturumları sonraki doğrulamalarda reddedilir. Kullanıcı kaydı silinmez.</p></div>
    {confirm&&<ConfirmDialog title="Kullanıcı pasife alınsın mı?" confirmLabel="Pasife Al" busyLabel="İşleniyor…" danger busy={busy} onClose={()=>setConfirm(false)} onConfirm={()=>void toggle()}><p>Pasif kullanıcı sisteme giriş yapamaz ve mevcut JWT oturumları sonraki doğrulamalarda reddedilir.</p>{admin&&<p className="admin-risk"><strong>Dikkat:</strong> Bu kullanıcı organizasyon yönetim yetkisine sahip. Son aktif organizasyon yöneticisini pasife almak yönetim erişimini engelleyebilir.</p>}<p>Kullanıcı fiziksel olarak silinmez.</p></ConfirmDialog>}</div>
}
