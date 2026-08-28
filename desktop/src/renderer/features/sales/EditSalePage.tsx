import { useCallback, useEffect, useState } from 'react'
import { Link, Navigate, useNavigate, useParams } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { salesApi } from './api'
import { SaleForm } from './components/SaleForm'
import type { BranchInventoryResponse, CustomerResponse, ProductResponse, SaleFormValues, SaleResponse } from './types'

interface LoadedEdit { sale: SaleResponse; values: SaleFormValues; customers: CustomerResponse[]; products: ProductResponse[] }

export function EditSalePage(): React.JSX.Element {
  const { saleId } = useParams()
  const { currentUser, selectedBranch } = useAuth()
  const navigate = useNavigate()
  const [loaded, setLoaded] = useState<LoadedEdit | null>(null)
  const [inventory, setInventory] = useState(new Map<string, BranchInventoryResponse>())
  const [loading, setLoading] = useState(true)
  const [refreshingStock, setRefreshingStock] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const load = useCallback(async () => {
    if (!saleId || !currentUser || !selectedBranch) return
    setLoading(true); setError(null)
    try {
      const [sale, customers, products, stockRows] = await Promise.all([
        salesApi.getSale(saleId), salesApi.listCustomers(currentUser.organizationId),
        salesApi.listProducts(currentUser.organizationId), salesApi.getInventory(selectedBranch.id)
      ])
      if (sale.branchId !== selectedBranch.id) { navigate('/app/sales', { replace: true }); return }
      setInventory(new Map(stockRows.map(row => [row.productId, row])))
      setLoaded({ sale, customers, products, values: {
        customerId: sale.customerId, saleNumber: sale.saleNumber, saleDate: sale.saleDate,
        notes: sale.notes ?? '', items: sale.items.map(item => ({ key: item.id, productId: item.productId,
          quantity: String(item.quantity), unit: item.unit, unitPrice: String(item.unitPrice), notes: item.notes ?? '' }))
        ,selectedManualCommercialRuleIds:sale.selectedManualCommercialRules.map(rule=>rule.id)
      } })
    } catch (caught) { setError(loadError(caught)) }
    finally { setLoading(false) }
  }, [saleId, currentUser, selectedBranch, navigate])

  const refreshInventory = useCallback(async () => {
    if (!selectedBranch) return
    setRefreshingStock(true)
    try {
      const rows = await salesApi.getInventory(selectedBranch.id)
      setInventory(new Map(rows.map(row => [row.productId, row])))
    } catch (caught) { setError(loadError(caught)) }
    finally { setRefreshingStock(false) }
  }, [selectedBranch])

  useEffect(() => { void load() }, [load])
  if (!saleId) return <Navigate to="/app/sales" replace />
  if (!selectedBranch) return <Navigate to="/app/sales" replace />
  if (loading && !loaded) return <div className="loading-state page-loading">Satış taslağı yükleniyor…</div>
  if (error && !loaded) return <State title="Satış taslağı yüklenemedi" message={error} saleId={saleId} onReload={() => void load()} />
  if (!loaded) return <State title="Satış bulunamadı" message="Satış kaydı yüklenemedi." saleId={saleId} onReload={() => void load()} />
  if (loaded.sale.status !== 'DRAFT') return <State title="Bu satış düzenlenemez"
    message={`Yalnızca Taslak satışlar düzenlenebilir. Bu kaydın durumu: ${loaded.sale.status === 'COMPLETED' ? 'Tamamlandı' : 'İptal'}.`}
    saleId={saleId} onReload={() => void load()} />

  return <SaleForm key={`${loaded.sale.id}:${loaded.sale.updatedAt}`} mode="edit"
    branchLabel={`${selectedBranch.code} · ${selectedBranch.name}`} organizationId={currentUser!.organizationId} initialValues={loaded.values} persistedManualRules={loaded.sale.selectedManualCommercialRules}
    customers={loaded.customers} products={loaded.products} inventory={inventory} loadingLookups={loading}
    refreshingStock={refreshingStock} onRefreshStock={() => void refreshInventory()}
    onSubmit={payload => salesApi.updateSale(saleId, payload)}
    onSaved={saved => navigate(`/app/sales/${saved.id}`)} onReload={() => void load()} />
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
