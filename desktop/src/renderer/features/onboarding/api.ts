import {apiBlob,apiRequest} from '../../api/client'
import type {ImportBatch,ImportDecision,ImportRow,ImportType,Page,Reconciliation} from './types'
export const onboardingApi={
 upload:(type:ImportType,date:string,file:File)=>{const body=new FormData();body.append('file',file);const query=new URLSearchParams({type});if(date)query.set('adoptionDate',date);return apiRequest<ImportBatch>(`/api/admin/imports?${query}`,{method:'POST',body})},
 batch:(id:string)=>apiRequest<ImportBatch>(`/api/admin/imports/${id}`),
 list:(page=0)=>apiRequest<Page<ImportBatch>>(`/api/admin/imports?page=${page}&size=20`),
 rows:(id:string,page:number)=>apiRequest<Page<ImportRow>>(`/api/admin/imports/${id}/rows?page=${page}&size=50`),
 decide:(batchId:string,rowId:string,decision:ImportDecision)=>apiRequest<ImportBatch>(`/api/admin/imports/${batchId}/rows/${rowId}/decision`,{method:'PUT',body:JSON.stringify({decision})}),
 confirm:(id:string)=>apiRequest<ImportBatch>(`/api/admin/imports/${id}/confirm`,{method:'POST'}),
 cancel:(id:string)=>apiRequest<ImportBatch>(`/api/admin/imports/${id}/cancel`,{method:'POST'}),
 template:(type:ImportType)=>apiBlob(`/api/admin/imports/templates/${type}`),
 reconciliation:()=>apiRequest<Reconciliation>('/api/admin/imports/reconciliation')
}
