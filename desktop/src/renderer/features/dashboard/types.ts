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
  today: { completedSaleCount:number|null;completedSaleTotal:number|null;completedReceiptCount:number|null;completedReceiptTotal:number|null;customerCollections:number|null;producerPayments:number|null }
}

export interface DashboardTrend {
  from: string; to: string; days: number
  points: { date: string; saleTotal: number | null; receiptTotal: number | null; collections: number | null; payments: number | null }[]
  topProducts: { productId: string; name: string; total: number }[] | null
}
