import { useCallback, useEffect, useState } from 'react'
import { PasswordInput } from '../../shared/PasswordInput'
import { useNotify } from '../../shared/notifications'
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
import { passwordViolation } from '../../shared/validation'

export function UserDetailPage(): React.JSX.Element {
  const notify = useNotify()
  const { userId } = useParams(); const { currentUser } = useAuth()
  const [user,setUser]=useState<UserResponse|null>(null); const [loading,setLoading]=useState(true); const [busy,setBusy]=useState(false); const [confirm,setConfirm]=useState(false); const [resetting,setResetting]=useState(false); const [newPassword,setNewPassword]=useState(''); const [success,setSuccess]=useState<string|null>(null); const [error,setError]=useState<string|null>(null)
  const allowed=currentUser?.roles.includes('ORG_ADMIN')??false
  const load=useCallback(async()=>{if(!userId)return;setLoading(true);setError(null);try{setUser(await usersApi.get(userId))}catch(caught){setError(userError(caught,'Kullanıcı yüklenemedi.'))}finally{setLoading(false)}},[userId]);useEffect(()=>{if(allowed)void load()},[allowed,load])
  if(!allowed)return <Navigate to="/app" replace/>
  async function toggle():Promise<void>{if(!userId||!user)return;setBusy(true);setError(null);try{const changed=await usersApi.setActive(userId,!user.active);setUser(changed);notify.success(changed.active?'Kullanıcı aktifleştirildi.':'Kullanıcı pasife alındı.');setConfirm(false)}catch(caught){setError(userError(caught,'Kullanıcı durumu değiştirilemedi.'))}finally{setBusy(false)}}
  async function resetPassword():Promise<void>{const weak=passwordViolation(newPassword);if(!userId||weak){setError(weak??'Kullanıcı bulunamadı.');return}setBusy(true);setError(null);try{await usersApi.resetPassword(userId,newPassword);setSuccess('Kullanıcının şifresi yenilendi; mevcut oturumları geçersizdir.');setResetting(false)}catch(caught){setError(userError(caught,'Şifre sıfırlanamadı.'))}finally{setNewPassword('');setBusy(false)}}
  if(loading&&!user)return <div className="loading-state page-loading">Kullanıcı yükleniyor…</div>
  if(!user)return <div className="feature-page"><header className="page-header"><h1>Kullanıcı</h1></header>{error&&<div className="page-error">{error}</div>}</div>
  const self=user.id===currentUser?.id;const admin=user.roles.includes('ORG_ADMIN')
  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Kullanıcı Detayı</p><div className="title-with-status"><h1>{user.username}</h1><UserStatusBadge active={user.active}/>{self&&<span className="self-badge">Bu sizsiniz</span>}</div><p>{user.firstName} {user.lastName}</p></div><div className="toolbar-actions"><Link className="secondary-link" to={`/app/users/${user.id}/profile`}>Profili Düzenle</Link>{self?<Link className="primary-link" to="/app/profile/security">Şifremi Değiştir</Link>:<><Link className="secondary-link" to={`/app/users/${user.id}/access`}>Erişimi Düzenle</Link><button className="secondary-button" onClick={()=>setResetting(true)}>Şifre Sıfırla</button>{user.active?<button className="danger-button" onClick={()=>setConfirm(true)}>Pasife Al</button>:<button className="primary-button compact" disabled={busy} onClick={()=>void toggle()}>Aktif Et</button>}</>}</div></header>
    {self&&<div className="organization-notice">Kendi hesabınızın rol/şube erişimi ve aktiflik durumu bu oturumdan değiştirilemez. Başka bir ORG_ADMIN gerekir.</div>}{error&&<div className="page-error">{error}</div>}{success&&<div className="success-message">{success}</div>}
    <section className="form-card detail-grid"><div className="detail-item"><span>Kullanıcı Adı</span><strong>{user.username}</strong></div><div className="detail-item"><span>Ad Soyad</span><strong>{user.firstName} {user.lastName}</strong></div><div className="detail-item"><span>E-posta</span><strong>{user.email||'—'}</strong></div><div className="detail-item"><span>Organizasyon</span><strong>Mevcut organizasyon</strong></div><div className="detail-item"><span>Oluşturma</span><strong>{formatDateTime(user.createdAt)}</strong></div><div className="detail-item"><span>Son Güncelleme</span><strong>{formatDateTime(user.updatedAt)}</strong></div><div className="detail-item detail-wide"><span>Roller</span><div className="access-chips">{user.roles.map(role=><RoleBadge role={role} key={role}/>)}</div></div><div className="detail-item detail-wide"><span>Atanmış Şubeler</span><BranchAccessList branches={user.assignedBranches}/></div><div className="detail-item detail-wide"><span>Etkin Erişim</span><BranchAccessList branches={user.accessibleBranches}/></div></section>
    <div className="readonly-note rule-notice">{admin?'ORG_ADMIN organizasyondaki tüm aktif şubelere erişir; kayıtlı şube atamaları bu erişimi kısıtlamaz.':'Rol ve şube erişimi yalnız ORG_ADMIN tarafından transaction içinde güncellenir.'}</div><div className="info-panel"><h2>Pasif kullanıcı davranışı</h2><p>Pasif kullanıcı sisteme giriş yapamaz ve mevcut JWT oturumları sonraki doğrulamalarda reddedilir. Kullanıcı kaydı silinmez.</p></div>
    {confirm&&<ConfirmDialog title="Kullanıcı pasife alınsın mı?" confirmLabel="Pasife Al" busyLabel="İşleniyor…" danger busy={busy} onClose={()=>setConfirm(false)} onConfirm={()=>void toggle()}><p>Pasif kullanıcı sisteme giriş yapamaz ve mevcut JWT oturumları sonraki doğrulamalarda reddedilir.</p>{admin&&<p className="admin-risk"><strong>Dikkat:</strong> Backend organizasyonda en az bir aktif ORG_ADMIN kalmasını zorunlu tutar.</p>}<p>Kullanıcı fiziksel olarak silinmez.</p></ConfirmDialog>}{resetting&&<ConfirmDialog title="Kullanıcı Şifresini Sıfırla" confirmLabel="Şifreyi Sıfırla" busy={busy} onClose={()=>{setNewPassword('');setResetting(false)}} onConfirm={()=>void resetPassword()}><p>Yeni şifre 8-64 karakter olmalıdır. Mevcut oturumlar geçersiz kılınır.</p><label className="field">Yeni Geçici Şifre<PasswordInput autoComplete="new-password" value={newPassword} onChange={e=>setNewPassword(e.target.value)}/></label><p>Şifre değeri denetim kaydına yazılmaz.</p></ConfirmDialog>}</div>
}
