import { apiRequest } from '../../api/client'
import type { HksAccount, HksHealth, HksQueryResult, HksQueryType, HksReferenceSync } from './types'

interface Credentials { username:string; password:string; servicePassword:string }
export const hksApi = {
  accounts: () => apiRequest<HksAccount[]>('/api/hks/accounts'),
  createAccount: (label:string,environmentProfile:string|null,credentials:Credentials) =>
    apiRequest<HksAccount>('/api/hks/accounts',{method:'POST',body:JSON.stringify({label,environmentProfile,credentials})}),
  rotateCredentials: (id:string, credentials:Credentials) =>
    apiRequest<HksAccount>(`/api/hks/accounts/${id}/credentials`,{method:'POST',body:JSON.stringify(credentials)}),
  setEnabled: (id:string,enabled:boolean) => apiRequest<HksAccount>(`/api/hks/accounts/${id}/enabled`,{
    method:'PATCH',body:JSON.stringify({enabled})}),
  forceReadOnly: (id:string) => apiRequest<HksAccount>(`/api/hks/accounts/${id}/mode`,{
    method:'PATCH',body:JSON.stringify({mode:'READ_ONLY'})}),
  health: (id:string) => apiRequest<HksHealth>(`/api/hks/accounts/${id}/connection-check`,{method:'POST'}),
  sync: (id:string,dataset:string,criteria:Record<string,string>) => apiRequest<HksReferenceSync>(
    `/api/hks/accounts/${id}/references/${dataset}/sync`,{method:'POST',body:JSON.stringify({criteria})}),
  query: (id:string,type:HksQueryType,criteria:Record<string,string>) => apiRequest<HksQueryResult>(
    `/api/hks/accounts/${id}/queries/${type}`,{method:'POST',body:JSON.stringify({criteria})})
}
