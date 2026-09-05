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
    {loading&&!summary?<div className="loading-state dashboard-loading">Operasyon özeti yükleniyor…</div>:summary&&<>
      {single?<section className="dashboard-section"><div className="dashboard-section-heading"><div><p className="eyebrow">Genel Durum</p><h2>{summary.branch.code} · {summary.branch.name}</h2></div><span>Şube operasyonları ve yetkili organizasyon göstergeleri tek özette sunulur.</span></div><div className="dashboard-metrics"><OperationalMetrics summary={summary} scope="Şube operasyonu"/><FinancialMetrics summary={summary}/></div></section>:<><section className="dashboard-section"><div className="dashboard-section-heading"><div><p className="eyebrow">Seçili Şube</p><h2>Şube Operasyonu</h2></div><span>Veriler yalnız {summary.branch.code} şubesine aittir.</span></div><div className="dashboard-metrics"><OperationalMetrics summary={summary} scope="Seçili şube"/></div></section>{summary.financials&&<section className="dashboard-section"><div className="dashboard-section-heading"><div><p className="eyebrow">Organizasyon Geneli</p><h2>Cari Durum</h2></div><span>Şube seçimine bağlı değildir.</span></div><div className="dashboard-metrics financial-metrics"><FinancialMetrics summary={summary}/></div></section>}</>}
    </>}
    <ReminderWidget/><QuickActions roles={currentUser.roles}/></div>
}

function OperationalMetrics({summary,scope}:{summary:DashboardResponse;scope:string}):React.JSX.Element {
  return <>{summary.today.completedSaleCount!==null&&<MetricCard label="Bugünkü Satış" scope={scope} value={`${summary.today.completedSaleCount} · ${formatMoney(summary.today.completedSaleTotal??0)}`} description="Bugün tamamlanan satışlar." to="/app/sales"/>}{summary.today.completedReceiptCount!==null&&<MetricCard label="Bugünkü Mal Kabul" scope={scope} value={`${summary.today.completedReceiptCount} · ${formatMoney(summary.today.completedReceiptTotal??0)}`} description="Bugün tamamlanan mal kabuller." to="/app/receiving"/>}{summary.operations.draftGoodsReceiptCount!==null&&<MetricCard label="Taslak Mal Kabul" scope={scope} value={summary.operations.draftGoodsReceiptCount} description={summary.operations.draftGoodsReceiptCount?'Tamamlanmayı bekleyen mal kabuller.':'Bekleyen mal kabul bulunmuyor.'} to="/app/receiving"/>}{summary.operations.draftSaleCount!==null&&<MetricCard label="Taslak Satış" scope={scope} value={summary.operations.draftSaleCount} description={summary.operations.draftSaleCount?'Tamamlanmayı bekleyen satışlar.':'Bekleyen satış bulunmuyor.'} to="/app/sales"/>}{summary.inventory&&<MetricCard label="Stok Kalemi" scope={scope} value={summary.inventory.rowCount} description={summary.inventory.rowCount?`${summary.inventory.positiveRowCount} stokta · ${summary.inventory.zeroRowCount} sıfır bakiye`:'Bu şubede stok hareketi bulunmuyor.'} to="/app/inventory"/>}</>
}

function FinancialMetrics({summary}:{summary:DashboardResponse}):React.JSX.Element {
  if(!summary.financials)return <></>
  return <>{summary.today.customerCollections!==null&&<MetricCard tone="financial" label="Bugünkü Tahsilat" scope="Organizasyon geneli" value={formatMoney(summary.today.customerCollections)} description="Bugün kaydedilen müşteri tahsilatları." to="/app/current-accounts/customers"/>}{summary.today.producerPayments!==null&&<MetricCard tone="financial" label="Bugünkü Müstahsil Ödemesi" scope="Organizasyon geneli" value={formatMoney(summary.today.producerPayments)} description="Bugün kaydedilen müstahsil ödemeleri." to="/app/current-accounts/producers"/>}{summary.financials.customerPositiveBalanceTotal!==null&&<MetricCard tone="financial" label="Müşteriden Alacak" scope="Organizasyon geneli" value={formatMoney(summary.financials.customerPositiveBalanceTotal)} description={summary.financials.customerPositiveBalanceCount?`${summary.financials.customerPositiveBalanceCount} müşteride pozitif alacak`:'Müşteri alacağı bulunmuyor.'} to="/app/current-accounts/customers"/>}{summary.financials.producerPositiveBalanceTotal!==null&&<MetricCard tone="financial" label="Müstahsile Borç" scope="Organizasyon geneli" value={formatMoney(summary.financials.producerPositiveBalanceTotal)} description={summary.financials.producerPositiveBalanceCount?`${summary.financials.producerPositiveBalanceCount} müstahsilde pozitif borç`:'Müstahsil borcu bulunmuyor.'} to="/app/current-accounts/producers"/>}</>
}

function greeting():string{const hour=new Date().getHours();return hour<12?'Günaydın':hour<18?'İyi günler':'İyi akşamlar'}
function dashboardError(error:unknown):string{if(error instanceof ApiClientError){if(error.details.status===403)return 'Bu şubenin dashboard verilerini görüntüleme yetkiniz bulunmuyor.';if(error.details.status===404)return 'Seçili şube bulunamadı.';return error.details.message}return 'Dashboard bilgileri yüklenemedi.'}
