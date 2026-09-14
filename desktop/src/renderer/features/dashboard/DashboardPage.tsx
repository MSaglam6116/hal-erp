import { useCallback, useEffect, useRef, useState } from 'react'
import { useAuth } from '../../auth/AuthContext'
import { ApiClientError } from '../../api/client'
import { formatMoney } from '../../shared/format'
import { dashboardApi } from './api'
import { MetricCard } from './components/MetricCard'
import { QuickActions } from './components/QuickActions'
import { dashboardLayout } from './presentation'
import type { DashboardResponse } from './types'
import { ReminderWidget } from '../operational/ReminderWidget'

export function DashboardPage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const [summary,setSummary]=useState<DashboardResponse|null>(null); const [loading,setLoading]=useState(false); const [error,setError]=useState<string|null>(null); const [refreshedAt,setRefreshedAt]=useState<Date|null>(null); const requestSequence=useRef(0)
  const branchId=selectedBranch?.id
  const load=useCallback(async()=>{if(!branchId)return;const sequence=++requestSequence.current;setLoading(true);setError(null);setSummary(null);try{const response=await dashboardApi.get(branchId);if(sequence===requestSequence.current){setSummary(response);setRefreshedAt(new Date())}}catch(caught){if(sequence===requestSequence.current){setSummary(null);setError(dashboardError(caught))}}finally{if(sequence===requestSequence.current)setLoading(false)}},[branchId])
  useEffect(()=>{void load();return()=>{requestSequence.current++}},[load])
  if(!currentUser)return <></>
  const layout=dashboardLayout(currentUser.accessibleBranches.length)
  if(layout==='EMPTY'||!selectedBranch)return <div className="feature-page"><div className="empty-state table-card"><strong>Şube erişimi bulunmuyor.</strong><p>Dashboard operasyon özeti için erişilebilir bir şube gereklidir.</p></div><QuickActions roles={currentUser.roles}/></div>
  const single=layout==='SINGLE_BRANCH'
  return <div className="dashboard-page"><header className="dashboard-header"><div><p className="eyebrow">Ana Sayfa</p><h1>{greeting()}, {currentUser.firstName}</h1><p><strong>{selectedBranch.code}</strong> · {selectedBranch.name}</p></div><div className="dashboard-refresh"><button className="secondary-button" disabled={loading} onClick={()=>void load()}>{loading?'Yenileniyor…':'Yenile'}</button>{refreshedAt&&<small>Son yenileme {refreshedAt.toLocaleTimeString('tr-TR',{hour:'2-digit',minute:'2-digit'})}</small>}</div></header>
    <div className="dashboard-context"><span>{single?'Genel durum':'Seçili çalışma şubesi'}</span><strong>{summary?.branch.code??selectedBranch.code} · {summary?.branch.name??selectedBranch.name}</strong><span className="context-divider">Kullanıcı</span><strong>{currentUser.firstName} {currentUser.lastName}</strong><small>{currentUser.roles.join(' · ')}</small></div>
    {error&&<div className="dashboard-error" role="alert"><div><strong>Dashboard yüklenemedi</strong><p>{error}</p></div><button className="secondary-button" onClick={()=>void load()}>Tekrar Dene</button></div>}
    {loading&&!summary?<div className="loading-state dashboard-loading">Operasyon özeti yükleniyor…</div>:summary&&<DashboardSummary summary={summary} single={single}/>}
    <ReminderWidget/><QuickActions roles={currentUser.roles}/></div>
}

function DashboardSummary({summary,single}:{summary:DashboardResponse;single:boolean}):React.JSX.Element {
 const branchScope=single?'Şube':'Seçili şube'
 return <>
  <section className="dashboard-section dashboard-today"><div className="dashboard-section-heading"><div><p className="eyebrow">Bugünkü Durum</p><h2>Günün ticari akışı</h2></div><span>Satış ve mal kabul şube; tahsilat ve ödeme organizasyon kapsamındadır.</span></div><div className="dashboard-today-grid">
   {summary.today.completedSaleCount!==null&&<MetricCard label="Bugünkü Satış" scope={branchScope} value={formatMoney(summary.today.completedSaleTotal)} supporting={`${summary.today.completedSaleCount} tamamlanan satış`} tone="inflow" to="/app/sales"/>}
   {summary.today.completedReceiptCount!==null&&<MetricCard label="Bugünkü Mal Kabul" scope={branchScope} value={formatMoney(summary.today.completedReceiptTotal)} supporting={`${summary.today.completedReceiptCount} tamamlanan mal kabul`} to="/app/receiving"/>}
   {summary.financials&&summary.today.customerCollections!==null&&<MetricCard label="Bugünkü Tahsilat" scope="Organizasyon" value={formatMoney(summary.today.customerCollections)} supporting="Kaydedilen müşteri tahsilatı" tone="inflow" to="/app/current-accounts/customers"/>}
   {summary.financials&&summary.today.producerPayments!==null&&<MetricCard label="Bugünkü Müstahsil Ödemesi" scope="Organizasyon" value={formatMoney(summary.today.producerPayments)} supporting="Kaydedilen müstahsil ödemesi" tone="outflow" to="/app/current-accounts/producers"/>}
  </div></section>
  <div className="dashboard-overview-grid">
   <section className="dashboard-panel"><div className="dashboard-section-heading"><div><p className="eyebrow">Operasyon</p><h2>Bekleyen işler ve stok</h2></div><span>{summary.branch.code} · {summary.branch.name}</span></div><div className="dashboard-compact-grid">
    {summary.operations.draftGoodsReceiptCount!==null&&<MetricCard variant="compact" label="Taslak Mal Kabul" scope={branchScope} value={summary.operations.draftGoodsReceiptCount} supporting={summary.operations.draftGoodsReceiptCount?'Tamamlanmayı bekliyor':'Bekleyen kayıt yok'} to="/app/receiving"/>}
    {summary.operations.draftSaleCount!==null&&<MetricCard variant="compact" label="Taslak Satış" scope={branchScope} value={summary.operations.draftSaleCount} supporting={summary.operations.draftSaleCount?'Tamamlanmayı bekliyor':'Bekleyen kayıt yok'} to="/app/sales"/>}
    {summary.inventory&&<MetricCard variant="compact" label="Stok Kalemi" scope={branchScope} value={summary.inventory.rowCount} supporting={`${summary.inventory.positiveRowCount} stokta · ${summary.inventory.zeroRowCount} sıfır bakiye`} to="/app/inventory"/>}
   </div></section>
   {summary.financials&&<section className="dashboard-panel dashboard-position"><div className="dashboard-section-heading"><div><p className="eyebrow">Finansal Durum</p><h2>Güncel cari pozisyon</h2></div><span>Organizasyon geneli</span></div><div className="dashboard-position-grid">
    {summary.financials.customerPositiveBalanceTotal!==null&&<MetricCard variant="position" tone="financial" label="Müşteriden Alacak" scope="Pozisyon" value={formatMoney(summary.financials.customerPositiveBalanceTotal)} supporting={summary.financials.customerPositiveBalanceCount?`${summary.financials.customerPositiveBalanceCount} müşteride alacak`:'Müşteri alacağı yok'} to="/app/current-accounts/customers"/>}
    {summary.financials.producerPositiveBalanceTotal!==null&&<MetricCard variant="position" tone="outflow" label="Müstahsile Borç" scope="Pozisyon" value={formatMoney(summary.financials.producerPositiveBalanceTotal)} supporting={summary.financials.producerPositiveBalanceCount?`${summary.financials.producerPositiveBalanceCount} müstahside borç`:'Müstahsil borcu yok'} to="/app/current-accounts/producers"/>}
   </div></section>}
  </div>
 </>
}

function greeting():string{const hour=new Date().getHours();return hour<12?'Günaydın':hour<18?'İyi günler':'İyi akşamlar'}
function dashboardError(error:unknown):string{if(error instanceof ApiClientError){if(error.details.status===403)return 'Bu şubenin dashboard verilerini görüntüleme yetkiniz bulunmuyor.';if(error.details.status===404)return 'Seçili şube bulunamadı.';return error.details.message}return 'Dashboard bilgileri yüklenemedi.'}
