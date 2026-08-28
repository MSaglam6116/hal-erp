import { useEffect, useMemo, useState } from 'react'
import { Navigate, useNavigate } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import { receivingApi } from './api'
import { GoodsReceiptForm } from './components/GoodsReceiptForm'
import { emptyReceiptItem } from './components/ReceiptItemsEditor'
import type { GoodsReceiptFormValues, ProducerResponse, ProductResponse } from './types'

export function NewGoodsReceiptPage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const navigate = useNavigate()
  const [producers, setProducers] = useState<ProducerResponse[]>([])
  const [products, setProducts] = useState<ProductResponse[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const initialValues = useMemo<GoodsReceiptFormValues>(() => ({ producerId: '', receiptNumber: '',
    receiptDate: todayLocal(), notes: '', items: [emptyReceiptItem()],selectedManualCommercialRuleIds:[] }), [])

  useEffect(() => {
    if (!currentUser) return
    let active = true; setLoading(true); setError(null)
    void Promise.all([receivingApi.listProducers(currentUser.organizationId),
      receivingApi.listProducts(currentUser.organizationId)]).then(([producerRows, productRows]) => {
      if (!active) return
      setProducers(producerRows.filter(row => row.active)); setProducts(productRows.filter(row => row.active))
    }).catch(caught => { if (active) setError(lookupError(caught)) })
      .finally(() => { if (active) setLoading(false) })
    return () => { active = false }
  }, [currentUser])

  if (!selectedBranch) return <Navigate to="/app/receiving" replace />
  return <><GoodsReceiptForm mode="create" branchLabel={`${selectedBranch.code} · ${selectedBranch.name}`}
    organizationId={currentUser!.organizationId} initialValues={initialValues} persistedManualRules={[]} producers={producers} products={products} loadingLookups={loading}
    onSubmit={payload => receivingApi.createReceipt(selectedBranch.id, payload)}
    onSaved={receipt => navigate(`/app/receiving/${receipt.id}`, { replace: true })} />
    {error && <div className="page-error" role="alert">{error}</div>}</>
}

function todayLocal(): string {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`
}
function lookupError(error: unknown): string {
  return error instanceof ApiClientError ? error.details.message : 'Tanım bilgileri yüklenemedi.'
}
