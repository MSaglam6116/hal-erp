export interface DashboardResponse {
  branch: { id: string; code: string; name: string }
  operations: { draftGoodsReceiptCount: number | null; draftSaleCount: number | null }
  inventory: { rowCount: number; positiveRowCount: number; zeroRowCount: number } | null
  financials: {
    customerPositiveBalanceTotal: number | null
    customerPositiveBalanceCount: number | null
    producerPositiveBalanceTotal: number | null
    producerPositiveBalanceCount: number | null
  } | null
}
