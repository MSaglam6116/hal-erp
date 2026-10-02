import { useEffect, useMemo, useRef, useState } from 'react'
import { useNotify } from '../../shared/notifications'
import { Navigate, useNavigate, useParams } from 'react-router-dom'
import type { TenantUserRole } from '../../auth/types'
import { useAuth } from '../../auth/AuthContext'
import { useUnsavedChanges } from '../../shared/UnsavedChangesContext'
import { roleLabels } from './components/RoleBadge'
import { usersApi } from './api'
import { userError } from './shared'
import type { UserResponse } from './types'
import { RouteIdentityGuard, type RouteRequest } from '../definitions/routeIdentity'

const roles: TenantUserRole[]=['ORG_ADMIN','MANAGER','SALES','RECEIVING','CASHIER']
export function UserAccessEditPage():React.JSX.Element{const notify=useNotify();
 const {userId}=useParams();const {currentUser}=useAuth();const navigate=useNavigate();const allowed=currentUser?.roles.includes('ORG_ADMIN')??false
 const [loaded,setLoaded]=useState<{user:UserResponse;request:RouteRequest}|null>(null),[selectedRoles,setRoles]=useState<TenantUserRole[]>([]),[branchIds,setBranches]=useState<string[]>([]),[initial,setInitial]=useState(''),[busy,setBusy]=useState(false),[error,setError]=useState<string|null>(null)
 const identity=useRef(new RouteIdentityGuard()).current;identity.routeTo(allowed?userId:undefined)
 const user=loaded&&loaded.request.accepts(loaded.user.id)&&loaded.user.id===userId?loaded.user:null
 useEffect(()=>{
  if(!allowed||!userId)return
  const request=identity.request(userId);setLoaded(null);setRoles([]);setBranches([]);setInitial('');setBusy(false);setError(null)
  void usersApi.get(userId).then(value=>{if(request.accepts(value.id)){setLoaded({user:value,request});setRoles(value.roles);setBranches(value.assignedBranches.map(b=>b.id));setInitial(signature(value.roles,value.assignedBranches.map(b=>b.id)))}})
   .catch(e=>{if(request.isCurrent())setError(userError(e,'Kullanıcı erişimi yüklenemedi.'))})
  return ()=>request.cancel()
 },[allowed,userId,identity])
 const dirty=useMemo(()=>!!user&&signature(selectedRoles,branchIds)!==initial,[user,selectedRoles,branchIds,initial]);const {setDirty,guardAction}=useUnsavedChanges(dirty)
 if(!allowed)return <Navigate to="/app" replace/>;if(user?.id===currentUser?.id)return <Navigate to={`/app/users/${userId}`} replace/>
 const toggleRole=(r:TenantUserRole):void=>setRoles(old=>old.includes(r)?old.filter(x=>x!==r):[...old,r]);const toggleBranch=(id:string):void=>setBranches(old=>old.includes(id)?old.filter(x=>x!==id):[...old,id])
 const save=async():Promise<void>=>{
  if(!userId||!user||!identity.matches(userId,user.id))return
  if(!selectedRoles.length){setError('En az bir rol seçin.');return}
  const request=identity.request(userId);setBusy(true);setError(null)
  try{await usersApi.updateAccess(user.id,{roles:selectedRoles,branchIds});if(request.isCurrent()){setDirty(false);notify.success('Rol ve şube erişimleri güncellendi.');navigate(`/app/users/${userId}`,{replace:true})}}
  catch(e){if(request.isCurrent())setError(userError(e,'Erişim güncellenemedi.'))}finally{if(request.isCurrent())setBusy(false)}
 }
 return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Kullanıcı Erişimi</p><h1>{user?.username??'Erişim Düzenle'}</h1><p>Roller ve şube atamaları tek işlemde tamamen değiştirilir.</p></div></header>{error&&<div className="page-error">{error}</div>}{user&&<><section className="form-card access-section"><div className="section-heading"><div><h2>Roller</h2><p>En az bir rol zorunludur.</p></div></div><div className="role-options">{roles.map(role=><label className={`selection-card${selectedRoles.includes(role)?' selected':''}`} key={role}><input type="checkbox" checked={selectedRoles.includes(role)} onChange={()=>toggleRole(role)}/><span><strong>{roleLabels[role]}</strong></span></label>)}</div>{user.roles.includes('ORG_ADMIN')&&!selectedRoles.includes('ORG_ADMIN')&&<p className="admin-risk">Bu kullanıcının yönetici yetkisini kaldırmak organizasyon yönetimini etkileyebilir. En az bir organizasyon yöneticisi kalması zorunludur.</p>}</section><section className="form-card access-section"><div className="section-heading"><div><h2>Şube Atamaları</h2><p>{selectedRoles.includes('ORG_ADMIN')?'Organizasyon yöneticisi tüm aktif şubelere erişir; bu atamalar erişimi kısıtlamaz.':'Kullanıcının operasyon yapacağı aktif şubeleri seçin.'}</p></div></div><div className="branch-options">{currentUser?.accessibleBranches.map(branch=><label className={`selection-card${branchIds.includes(branch.id)?' selected':''}`} key={branch.id}><input type="checkbox" checked={branchIds.includes(branch.id)} onChange={()=>toggleBranch(branch.id)}/><span><strong>{branch.code} · {branch.name}</strong></span></label>)}{user.assignedBranches.filter(branch=>!currentUser?.accessibleBranches.some(active=>active.id===branch.id)).map(branch=><label className="selection-card selected" key={branch.id}><input type="checkbox" checked disabled/><span><strong>{branch.code} · {branch.name} · Pasif</strong><small>Mevcut tarihsel atama korunur; yeni pasif atama yapılamaz.</small></span></label>)}</div></section><div className="form-actions"><button className="secondary-button" onClick={()=>guardAction(()=>navigate(`/app/users/${userId}`))}>Vazgeç</button><button className="primary-button compact" disabled={busy||!dirty} onClick={()=>void save()}>{busy?'Kaydediliyor…':'Erişimi Kaydet'}</button></div></>}</div>
}
function signature(roles:TenantUserRole[],branches:string[]):string{return `${[...roles].sort().join(',')}|${[...branches].sort().join(',')}`}
