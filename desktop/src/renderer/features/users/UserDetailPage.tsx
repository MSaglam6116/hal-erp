import { useCallback, useEffect, useRef, useState } from 'react'
import { KeyFigures } from '../../shared/KeyFigures'
import { DetailCard } from '../../shared/DetailCard'
import { InfoTip } from '../../shared/InfoTip'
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
import { RouteIdentityGuard, type RouteRequest } from '../definitions/routeIdentity'

export function UserDetailPage(): React.JSX.Element {
  const notify = useNotify()
  const { userId } = useParams(); const { currentUser } = useAuth()
  const [loaded,setLoaded]=useState<{user:UserResponse;request:RouteRequest}|null>(null); const [loading,setLoading]=useState(true); const [busy,setBusy]=useState(false); const [confirm,setConfirm]=useState(false); const [resetting,setResetting]=useState(false); const [newPassword,setNewPassword]=useState(''); const [success,setSuccess]=useState<string|null>(null); const [error,setError]=useState<string|null>(null)
  const allowed=currentUser?.roles.includes('ORG_ADMIN')??false
  const identity=useRef(new RouteIdentityGuard()).current;identity.routeTo(allowed?userId:undefined)
  const user=loaded&&loaded.request.accepts(loaded.user.id)&&loaded.user.id===userId?loaded.user:null
  const load=useCallback(()=>{
    if(!allowed||!userId)return
    const request=identity.request(userId)
    setLoaded(null);setLoading(true);setError(null);setSuccess(null);setBusy(false);setConfirm(false);setResetting(false);setNewPassword('')
    void usersApi.get(userId).then(value=>{if(request.accepts(value.id))setLoaded({user:value,request})})
      .catch(caught=>{if(request.isCurrent())setError(userError(caught,'Kullanıcı yüklenemedi.'))})
      .finally(()=>{if(request.isCurrent())setLoading(false)})
    return ()=>request.cancel()
  },[allowed,userId,identity]);useEffect(load,[load])
  if(!allowed)return <Navigate to="/app" replace/>
  async function toggle():Promise<void>{
    if(!userId||!user||!identity.matches(userId,user.id))return
    const request=identity.request(userId);setBusy(true);setError(null)
    try{const changed=await usersApi.setActive(user.id,!user.active);if(request.accepts(changed.id)){setLoaded({user:changed,request});notify.success(changed.active?'Kullanıcı aktifleştirildi.':'Kullanıcı pasife alındı.');setConfirm(false)}}
    catch(caught){if(request.isCurrent())setError(userError(caught,'Kullanıcı durumu değiştirilemedi.'))}finally{if(request.isCurrent())setBusy(false)}
  }
  async function resetPassword():Promise<void>{
    if(!userId||!user||!identity.matches(userId,user.id))return
    const weak=passwordViolation(newPassword,user.username);if(weak){setError(weak);return}
    const request=identity.request(userId);setBusy(true);setError(null)
    try{await usersApi.resetPassword(user.id,newPassword);if(request.isCurrent()){setSuccess('Kullanıcının şifresi yenilendi; mevcut oturumları geçersizdir.');setResetting(false)}}
    catch(caught){if(request.isCurrent())setError(userError(caught,'Şifre sıfırlanamadı.'))}finally{if(request.isCurrent()){setNewPassword('');setBusy(false)}}
  }
  if(loading&&!user)return <div className="loading-state page-loading">Kullanıcı yükleniyor…</div>
  if(!user)return <div className="feature-page"><header className="page-header"><h1>Kullanıcı</h1></header>{error&&<div className="page-error">{error}</div>}</div>
  const self=user.id===currentUser?.id;const admin=user.roles.includes('ORG_ADMIN')
  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Kullanıcı Detayı</p><div className="title-with-status"><h1>{user.username}</h1><UserStatusBadge active={user.active}/><InfoTip align="start" text="Pasif kullanıcı sisteme giriş yapamaz ve mevcut oturumları sonraki doğrulamalarda reddedilir. Kullanıcı kaydı silinmez." />{self&&<span className="self-badge">Bu sizsiniz</span>}</div><p>{user.firstName} {user.lastName}</p></div><div className="toolbar-actions"><Link className="secondary-link" to={`/app/users/${user.id}/profile`}>Profili Düzenle</Link>{self?<Link className="primary-link" to="/app/profile/security">Şifremi Değiştir</Link>:<><Link className="secondary-link" to={`/app/users/${user.id}/access`}>Erişimi Düzenle</Link><button className="secondary-button" onClick={()=>setResetting(true)}>Şifre Sıfırla</button>{user.active?<button className="danger-button" onClick={()=>setConfirm(true)}>Pasife Al</button>:<button className="primary-button compact" disabled={busy} onClick={()=>void toggle()}>Aktif Et</button>}</>}</div></header>
    {self&&<div className="organization-notice">Kendi hesabınızın rol/şube erişimi ve aktiflik durumu bu oturumdan değiştirilemez. Başka bir ORG_ADMIN gerekir.</div>}{error&&<div className="page-error">{error}</div>}{success&&<div className="success-message">{success}</div>}
    <KeyFigures items={[{label:'Kullanıcı adı',value:user.username},{label:'Ad soyad',value:`${user.firstName} ${user.lastName}`},{label:'E-posta',value:user.email||'—'},{label:'Durum',value:user.active?'Aktif':'Pasif'}]}/><div className="detail-cards"><DetailCard title="Roller" rows={[['Atanmış roller',<div className="access-chips" key="roles">{user.roles.map(role=><RoleBadge role={role} key={role}/>)}</div>]]}/><DetailCard title="Kayıt bilgisi" rows={[['Oluşturma',formatDateTime(user.createdAt)],['Son güncelleme',formatDateTime(user.updatedAt)]]}/><DetailCard wide title="Şube erişimi" rows={[['Atanmış şubeler',<BranchAccessList branches={user.assignedBranches} key="assigned"/>],['Etkin erişim',<BranchAccessList branches={user.accessibleBranches} key="effective"/>]]}/></div>
    <div className="readonly-note rule-notice">{admin?'ORG_ADMIN organizasyondaki tüm aktif şubelere erişir; kayıtlı şube atamaları bu erişimi kısıtlamaz.':'Rol ve şube erişimi yalnız ORG_ADMIN tarafından transaction içinde güncellenir.'}</div>
    {confirm&&<ConfirmDialog title="Kullanıcı pasife alınsın mı?" confirmLabel="Pasife Al" busyLabel="İşleniyor…" danger busy={busy} onClose={()=>setConfirm(false)} onConfirm={()=>void toggle()}><p>Pasif kullanıcı sisteme giriş yapamaz ve mevcut JWT oturumları sonraki doğrulamalarda reddedilir.</p>{admin&&<p className="admin-risk"><strong>Dikkat:</strong> Backend organizasyonda en az bir aktif ORG_ADMIN kalmasını zorunlu tutar.</p>}<p>Kullanıcı fiziksel olarak silinmez.</p></ConfirmDialog>}{resetting&&<ConfirmDialog title="Kullanıcı Şifresini Sıfırla" confirmLabel="Şifreyi Sıfırla" busy={busy} onClose={()=>{setNewPassword('');setResetting(false)}} onConfirm={()=>void resetPassword()}><p>Yeni şifre 10-64 karakter olmalı ve kullanıcı adını içermemelidir. Mevcut oturumlar geçersiz kılınır.</p><label className="field">Yeni Geçici Şifre<PasswordInput autoComplete="new-password" value={newPassword} onChange={e=>setNewPassword(e.target.value)}/></label><p>Şifre değeri denetim kaydına yazılmaz.</p></ConfirmDialog>}</div>
}
