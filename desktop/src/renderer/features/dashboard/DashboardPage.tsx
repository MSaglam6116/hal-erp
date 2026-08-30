import { useCallback, useEffect, useState } from 'react'
import { useAuth } from '../../auth/AuthContext'
import { ApiClientError } from '../../api/client'
import { formatMoney } from '../../shared/format'
import { dashboardApi } from './api'
import { MetricCard } from './components/MetricCard'
import { QuickActions } from './components/QuickActions'
import type { DashboardResponse } from './types'
import { ReminderWidget } from '../operational/ReminderWidget'

export function DashboardPage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const [summary,setSummary]=useState<DashboardResponse|null>(null); const [loading,setLoading]=useState(false); const [error,setError]=useState<string|null>(null); const [refreshedAt,setRefreshedAt]=useState<Date|null>(null)
  const load=useCallback(async()=>{if(!selectedBranch)return;setLoading(true);setError(null);try{setSummary(await dashboardApi.get(selectedBranch.id));setRefreshedAt(new Date())}catch(caught){setSummary(null);setError(dashboardError(caught))}finally{setLoading(false)}},[selectedBranch])
  useEffect(()=>{void load()},[load])
  if(!currentUser)return <></>
  if(!selectedBranch)return <div className="feature-page"><div className="empty-state table-card"><strong>Şube erişimi bulunmuyor.</strong><p>Dashboard operasyon özeti için erişilebilir bir şube gereklidir.</p></div><QuickActions roles={currentUser.roles}/></div>
  return <div className="dashboard-page"><header className="dashboard-header"><div><p className="eyebrow">Ana Sayfa</p><h1>{greeting()}, {currentUser.firstName}</h1><p><strong>{selectedBranch.code}</strong> · {selectedBranch.name}</p></div><div className="dashboard-refresh"><button className="secondary-button" disabled={loading} onClick={()=>void load()}>{loading?'Yenileniyor…':'Yenile'}</button>{refreshedAt&&<small>Son yenileme {refreshedAt.toLocaleTimeString('tr-TR',{hour:'2-digit',minute:'2-digit'})}</small>}</div></header>
    <div className="dashboard-context"><span>Seçili çalışma şubesi</span><strong>{summary?.branch.code??selectedBranch.code} · {summary?.branch.name??selectedBranch.name}</strong><span className="context-divider">Kullanıcı</span><strong>{currentUser.firstName} {currentUser.lastName}</strong><small>{currentUser.roles.join(' · ')}</small></div>
    {error&&<div className="dashboard-error" role="alert"><div><strong>Dashboard yüklenemedi</strong><p>{error}</p></div><button className="secondary-button" onClick={()=>void load()}>Tekrar Dene</button></div>}
    {loading&&!summary?<div className="loading-state dashboard-loading">Operasyon özeti yükleniyor…</div>:summary&&<>
      <section className="dashboard-section"><div className="dashboard-section-heading"><div><p className="eyebrow">Seçili Şube</p><h2>Şube Operasyonu</h2></div><span>Veriler yalnız {summary.branch.code} şubesine aittir.</span></div><div className="dashboard-metrics">
        {summary.today.completedSaleCount!==null&&<MetricCard label="Bugünkü Satış" scope="Seçili şube" value={`${summary.today.completedSaleCount} · ${formatMoney(summary.today.completedSaleTotal??0)}`} description="Bugün tamamlanan satışlar." to="/app/sales"/>}
        {summary.today.completedReceiptCount!==null&&<MetricCard label="Bugünkü Mal Kabul" scope="Seçili şube" value={`${summary.today.completedReceiptCount} · ${formatMoney(summary.today.completedReceiptTotal??0)}`} description="Bugün tamamlanan mal kabuller." to="/app/receiving"/>}
        {summary.operations.draftGoodsReceiptCount!==null&&<MetricCard label="Taslak Mal Kabul" scope="Seçili şube" value={summary.operations.draftGoodsReceiptCount} description={summary.operations.draftGoodsReceiptCount?'Tamamlanmayı bekleyen mal kabuller.':'Bekleyen mal kabul bulunmuyor.'} to="/app/receiving"/>}
        {summary.operations.draftSaleCount!==null&&<MetricCard label="Taslak Satış" scope="Seçili şube" value={summary.operations.draftSaleCount} description={summary.operations.draftSaleCount?'Tamamlanmayı bekleyen satışlar.':'Bekleyen satış bulunmuyor.'} to="/app/sales"/>}
        {summary.inventory&&<MetricCard label="Stok Kalemi" scope="Seçili şube" value={summary.inventory.rowCount} description={summary.inventory.rowCount?`${summary.inventory.positiveRowCount} stokta · ${summary.inventory.zeroRowCount} sıfır bakiye`:'Bu şubede stok hareketi bulunmuyor.'} to="/app/inventory"/>}
      </div></section>
      {summary.financials&&<section className="dashboard-section"><div className="dashboard-section-heading"><div><p className="eyebrow">Organizasyon Geneli</p><h2>Cari Durum</h2></div><span>Şube seçimine bağlı değildir.</span></div><div className="dashboard-metrics financial-metrics">
        {summary.today.customerCollections!==null&&<MetricCard tone="financial" label="Bugünkü Tahsilat" scope="Organizasyon geneli" value={formatMoney(summary.today.customerCollections)} description="Bugün kaydedilen müşteri tahsilatları." to="/app/current-accounts/customers"/>}
        {summary.today.producerPayments!==null&&<MetricCard tone="financial" label="Bugünkü Müstahsil Ödemesi" scope="Organizasyon geneli" value={formatMoney(summary.today.producerPayments)} description="Bugün kaydedilen müstahsil ödemeleri." to="/app/current-accounts/producers"/>}
        {summary.financials.customerPositiveBalanceTotal!==null&&<MetricCard tone="financial" label="Müşteriden Alacak" scope="Organizasyon geneli" value={formatMoney(summary.financials.customerPositiveBalanceTotal)} description={summary.financials.customerPositiveBalanceCount?`${summary.financials.customerPositiveBalanceCount} müşteride pozitif alacak`:'Müşteri alacağı bulunmuyor.'} to="/app/current-accounts/customers"/>}
        {summary.financials.producerPositiveBalanceTotal!==null&&<MetricCard tone="financial" label="Müstahsile Borç" scope="Organizasyon geneli" value={formatMoney(summary.financials.producerPositiveBalanceTotal)} description={summary.financials.producerPositiveBalanceCount?`${summary.financials.producerPositiveBalanceCount} müstahsilde pozitif borç`:'Müstahsil borcu bulunmuyor.'} to="/app/current-accounts/producers"/>}
      </div></section>}
    </>}
    <ReminderWidget/><QuickActions roles={currentUser.roles}/></div>
}
function greeting():string{const hour=new Date().getHours();return hour<12?'Günaydın':hour<18?'İyi günler':'İyi akşamlar'}
function dashboardError(error:unknown):string{if(error instanceof ApiClientError){if(error.details.status===403)return 'Bu şubenin dashboard verilerini görüntüleme yetkiniz bulunmuyor.';if(error.details.status===404)return 'Seçili şube bulunamadı.';return error.details.message}return 'Dashboard bilgileri yüklenemedi.'}
