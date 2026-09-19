import { useCreateSubmission } from '../../shared/useCreateSubmission'
import { useCallback, useEffect, useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { useNotify } from '../../shared/notifications'
import { salesApi } from './api'
import { emptySaleItem } from './components/SaleItemsEditor'
import { SaleForm } from './components/SaleForm'
import type { BranchInventoryResponse, SaleFormValues } from './types'

export function NewSalePage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const notify = useNotify()
  const navigate = useNavigate()
  const submission = useCreateSubmission()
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
    void salesApi.getInventory(selectedBranch.id)
      .then(stockRows => {
        if (!active) return
        setInventory(new Map(stockRows.map(row => [row.productId, row])))
      }).catch(caught => { if (active) setPageError(errorMessage(caught, 'Satış formu verileri yüklenemedi.')) })
      .finally(() => { if (active) setLoading(false) })
    return () => { active = false }
  }, [currentUser, selectedBranch])

  if (!selectedBranch || !currentUser) return <div className="feature-page"><div className="empty-state table-card"><strong>Satış için erişilebilir şube bulunmuyor.</strong></div></div>
  return <><SaleForm mode="create" branchId={selectedBranch.id} branchLabel={`${selectedBranch.code} · ${selectedBranch.name}`}
    organizationId={currentUser.organizationId} initialValues={initialValues} persistedManualRules={[]} inventory={inventory}
    loadingLookups={loading} refreshingStock={refreshingStock} onRefreshStock={() => void loadInventory()}
    onSubmit={payload => submission.execute({branchId: selectedBranch.id, payload}, key => salesApi.createSale(selectedBranch.id, payload, key))}
    onSaved={created => { notify.success('Satış taslağı kaydedildi.'); navigate(`/app/sales/${created.id}`) }} />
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
