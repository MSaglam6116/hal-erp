import { useCallback, useEffect, useRef, useState } from 'react'
import { Link, Navigate, useNavigate, useParams } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { useNotify } from '../../shared/notifications'
import { salesApi } from './api'
import { SaleForm } from './components/SaleForm'
import type { BranchInventoryResponse, SaleFormValues, SaleResponse } from './types'
import { identityKey, RouteIdentityGuard } from '../definitions/routeIdentity'

interface LoadedEdit { sale: SaleResponse; values: SaleFormValues }

export function EditSalePage(): React.JSX.Element {
  const notify = useNotify()
  const { saleId } = useParams()
  const { currentUser, selectedBranch } = useAuth()
  const navigate = useNavigate()
  const [loaded, setLoaded] = useState<LoadedEdit | null>(null)
  const [loadedContext, setLoadedContext] = useState('')
  const [inventory, setInventory] = useState(new Map<string, BranchInventoryResponse>())
  const [loading, setLoading] = useState(true)
  const [refreshingStock, setRefreshingStock] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const identity=useRef(new RouteIdentityGuard()),routeKey=identityKey(saleId,selectedBranch?.id);identity.current.routeTo(routeKey)

  const load = useCallback(async () => {
    if (!saleId || !currentUser || !selectedBranch) return
    const request=identity.current.request(routeKey);setLoaded(null);setLoadedContext('');setInventory(new Map());setLoading(true); setError(null)
    try {
      const [sale,stockRows] = await Promise.all([salesApi.getSale(saleId), salesApi.getInventory(selectedBranch.id)])
      if(!request.isCurrent()||sale.id!==saleId)return
      if (sale.branchId !== selectedBranch.id) { navigate('/app/sales', { replace: true }); return }
      setInventory(new Map(stockRows.map(row => [row.productId, row])))
      setLoadedContext(routeKey)
      setLoaded({ sale,values: {
        customerId: sale.customerId, saleNumber: sale.saleNumber, saleDate: sale.saleDate,
        notes: sale.notes ?? '', items: sale.items.map(item => ({ key: item.id, productId: item.productId,
          quantity: String(item.quantity), unit: item.unit, unitPrice: String(item.unitPrice), notes: item.notes ?? '' }))
        ,selectedManualCommercialRuleIds:sale.selectedManualCommercialRules.map(rule=>rule.id)
      } })
    } catch (caught) { if(request.isCurrent())setError(loadError(caught)) }
    finally { if(request.isCurrent())setLoading(false) }
  }, [saleId, currentUser, selectedBranch, navigate,routeKey])

  const refreshInventory = useCallback(async () => {
    if (!selectedBranch||loadedContext!==routeKey) return
    setRefreshingStock(true)
    try {
      const rows = await salesApi.getInventory(selectedBranch.id)
      if(identity.current.matches(routeKey,routeKey))setInventory(new Map(rows.map(row => [row.productId, row])))
    } catch (caught) { if(identity.current.matches(routeKey,routeKey))setError(loadError(caught)) }
    finally { if(identity.current.matches(routeKey,routeKey))setRefreshingStock(false) }
  }, [selectedBranch,routeKey,loadedContext])

  useEffect(() => { void load() }, [load])
  if (!saleId) return <Navigate to="/app/sales" replace />
  if (!selectedBranch) return <Navigate to="/app/sales" replace />
  if (loading && (!loaded||loadedContext!==routeKey)) return <div className="loading-state page-loading">Satış taslağı yükleniyor…</div>
  if (error && (!loaded||loadedContext!==routeKey)) return <State title="Satış taslağı yüklenemedi" message={error} saleId={saleId} onReload={() => void load()} />
  if (!loaded||loadedContext!==routeKey) return <State title="Satış bulunamadı" message="Satış kaydı yüklenemedi." saleId={saleId} onReload={() => void load()} />
  if (loaded.sale.status !== 'DRAFT') return <State title="Bu satış düzenlenemez"
    message={`Yalnızca Taslak satışlar düzenlenebilir. Bu kaydın durumu: ${loaded.sale.status === 'COMPLETED' ? 'Tamamlandı' : 'İptal'}.`}
    saleId={saleId} onReload={() => void load()} />

  return <SaleForm key={`${loaded.sale.id}:${loaded.sale.updatedAt}`} mode="edit" branchId={loaded.sale.branchId}
    branchLabel={`${selectedBranch.code} · ${selectedBranch.name}`} organizationId={currentUser!.organizationId} initialValues={loaded.values} persistedManualRules={loaded.sale.selectedManualCommercialRules}
    inventory={inventory} loadingLookups={loading}
    refreshingStock={refreshingStock} onRefreshStock={() => void refreshInventory()}
    onSubmit={async payload => {if(loaded.sale.id!==saleId||loadedContext!==routeKey)throw new Error('Yüklü satış geçerli rota ile eşleşmiyor.');const request=identity.current.request(routeKey);const saved=await salesApi.updateSale(loaded.sale.id,payload);if(!request.isCurrent()||saved.id!==loaded.sale.id)throw new Error('Satış rotası değişti; eski yanıt uygulanmadı.');return saved}}
    onSaved={saved => { if(saved.id!==saleId||!identity.current.matches(routeKey,routeKey))return;notify.success('Satış güncellendi.'); navigate(`/app/sales/${saved.id}`) }} onReload={() => void load()} />
}

function State({ title, message, saleId, onReload }: { title: string, message: string, saleId: string, onReload: () => void }): React.JSX.Element {
  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Satış</p><h1>{title}</h1><p>{message}</p></div>
    <div className="toolbar-actions"><Link className="secondary-link" to={`/app/sales/${saleId}`}>Detaya Dön</Link>
      <button type="button" className="secondary-button" onClick={onReload}>Kaydı Yenile</button></div></header></div>
}
function loadError(error: unknown): string {
  if (error instanceof ApiClientError) {
    if (error.details.status === 403) return 'Bu satış kaydını görüntüleme veya değiştirme yetkiniz bulunmuyor.'
    if (error.details.status === 404) return 'Satış kaydı bulunamadı.'
    return error.details.message
  }
  return 'Sunucuya ulaşılamıyor.'
}
