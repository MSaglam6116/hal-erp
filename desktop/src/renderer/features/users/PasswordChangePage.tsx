import { useState } from 'react'
import { PasswordInput } from '../../shared/PasswordInput'
import { useNavigate } from 'react-router-dom'
import { authApi } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { useUnsavedChanges } from '../../shared/UnsavedChangesContext'
import { userError } from './shared'
import { passwordViolation } from '../../shared/validation'

export function PasswordChangePage():React.JSX.Element{const {logout,sessionUser}=useAuth();const navigate=useNavigate();const [current,setCurrent]=useState(''),[next,setNext]=useState(''),[confirmation,setConfirmation]=useState(''),[busy,setBusy]=useState(false),[error,setError]=useState<string|null>(null);const dirty=!!(current||next||confirmation);const {setDirty,guardAction}=useUnsavedChanges(dirty)
 const save=async():Promise<void>=>{const weak=passwordViolation(next,sessionUser?.username);if(weak){setError(weak);return}if(next!==confirmation){setError('Yeni şifre doğrulaması eşleşmiyor.');return}setBusy(true);setError(null);try{await authApi.changePassword(current,next);setDirty(false);logout()}catch(e){setError(userError(e,'Şifre değiştirilemedi.'))}finally{setCurrent('');setNext('');setConfirmation('');setBusy(false)}}
 return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Profil Güvenliği</p><h1>Şifremi Değiştir</h1><p>Başarılı değişiklik tüm mevcut oturumları geçersiz kılar ve yeniden giriş gerektirir.</p></div></header>{error&&<div className="page-error">{error}</div>}<form className="form-card definition-form" onSubmit={e=>{e.preventDefault();void save()}}><label className="field field-wide">Mevcut Şifre<PasswordInput autoComplete="current-password" value={current} onChange={e=>setCurrent(e.target.value)}/></label><label className="field">Yeni Şifre<PasswordInput autoComplete="new-password" value={next} onChange={e=>setNext(e.target.value)}/></label><label className="field">Yeni Şifre Tekrar<PasswordInput autoComplete="new-password" value={confirmation} onChange={e=>setConfirmation(e.target.value)}/></label><div className="form-actions"><button type="button" className="secondary-button" onClick={()=>guardAction(()=>navigate('/app'))}>Vazgeç</button><button className="primary-button compact" disabled={busy}>{busy?'Değiştiriliyor…':'Şifremi Değiştir'}</button></div></form></div>}
