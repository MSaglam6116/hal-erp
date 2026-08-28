import { useCallback, useEffect, useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { salesApi } from './api'
import { emptySaleItem } from './components/SaleItemsEditor'
import { SaleForm } from './components/SaleForm'
import type { BranchInventoryResponse, CustomerResponse, ProductResponse, SaleFormValues } from './types'

export function NewSalePage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const navigate = useNavigate()
  const [customers, setCustomers] = useState<CustomerResponse[]>([])
  const [products, setProducts] = useState<ProductResponse[]>([])
  const [inventory, setInventory] = useState(new Map<string, BranchInventoryResponse>())
  const [pageError, setPageError] = useState<string | null>(null)
  const [loading, setLoading] = useState(true)
  const [refreshingStock, setRefreshingStock] = useState(false)
  const initialValues = useMemo<SaleFormValues>(() => ({ customerId: '', saleNumber: '', saleDate: localToday(),
    notes: '', items: [emptySaleItem()], selectedManualCommercialRuleIds:[] }), [])

  const loadInventory = useCallback(async () => {
    if (!selectedBranch) return
    setRefreshingStock(true)
    try {
      const rows = await salesApi.getInventory(selectedBranch.id)
      setInventory(new Map(rows.map(row => [row.productId, row])))
    } catch (caught) { setPageError(errorMessage(caught, 'Stok bilgisi yüklenemedi.')) }
    finally { setRefreshingStock(false) }
  }, [selectedBranch])

  useEffect(() => {
    if (!currentUser || !selectedBranch) { setLoading(false); return }
    let active = true
    setLoading(true); setPageError(null)
    void Promise.all([salesApi.listCustomers(currentUser.organizationId),
      salesApi.listProducts(currentUser.organizationId), salesApi.getInventory(selectedBranch.id)])
      .then(([customerRows, productRows, stockRows]) => {
        if (!active) return
        setCustomers(customerRows.filter(row => row.active)); setProducts(productRows.filter(row => row.active))
        setInventory(new Map(stockRows.map(row => [row.productId, row])))
      }).catch(caught => { if (active) setPageError(errorMessage(caught, 'Satış formu verileri yüklenemedi.')) })
      .finally(() => { if (active) setLoading(false) })
    return () => { active = false }
  }, [currentUser, selectedBranch])

  if (!selectedBranch || !currentUser) return <div className="feature-page"><div className="empty-state table-card"><strong>Satış için erişilebilir şube bulunmuyor.</strong></div></div>
  return <><SaleForm mode="create" branchLabel={`${selectedBranch.code} · ${selectedBranch.name}`}
    organizationId={currentUser.organizationId} initialValues={initialValues} persistedManualRules={[]} customers={customers} products={products} inventory={inventory}
    loadingLookups={loading} refreshingStock={refreshingStock} onRefreshStock={() => void loadInventory()}
    onSubmit={payload => salesApi.createSale(selectedBranch.id, payload)}
    onSaved={created => navigate(`/app/sales/${created.id}`)} />
    {pageError && <div className="page-error" role="alert">{pageError}</div>}</>
}

function localToday(): string {
  const now = new Date(); const offset = now.getTimezoneOffset() * 60_000
  return new Date(now.getTime() - offset).toISOString().slice(0, 10)
}
function errorMessage(error: unknown, fallback: string): string {
  if (error instanceof ApiClientError) return error.details.message
  return fallback
}
