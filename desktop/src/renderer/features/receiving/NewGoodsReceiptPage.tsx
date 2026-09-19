import { useCreateSubmission } from '../../shared/useCreateSubmission'
import { useMemo } from 'react'
import { Navigate, useNavigate } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { useNotify } from '../../shared/notifications'
import { receivingApi } from './api'
import { GoodsReceiptForm } from './components/GoodsReceiptForm'
import { emptyReceiptItem } from './components/ReceiptItemsEditor'
import type { GoodsReceiptFormValues } from './types'

export function NewGoodsReceiptPage(): React.JSX.Element {
  const { currentUser, selectedBranch } = useAuth()
  const navigate = useNavigate()
  const notify = useNotify()
  const submission = useCreateSubmission()
  const initialValues = useMemo<GoodsReceiptFormValues>(() => ({ producerId: '', receiptNumber: '',
    receiptDate: todayLocal(), notes: '', items: [emptyReceiptItem()],selectedManualCommercialRuleIds:[] }), [])

  if (!selectedBranch) return <Navigate to="/app/receiving" replace />
  return <><GoodsReceiptForm mode="create" branchLabel={`${selectedBranch.code} · ${selectedBranch.name}`}
    organizationId={currentUser!.organizationId} initialValues={initialValues} persistedManualRules={[]} loadingLookups={false}
    onSubmit={payload => submission.execute({branchId: selectedBranch.id, payload}, key => receivingApi.createReceipt(selectedBranch.id, payload, key))}
    onSaved={receipt => { notify.success('Mal kabul taslağı kaydedildi.'); navigate(`/app/receiving/${receipt.id}`, { replace: true }) }} /></>
}

function todayLocal(): string {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`
}
