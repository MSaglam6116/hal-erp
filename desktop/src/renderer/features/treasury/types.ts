export type TreasuryAccountType = 'CASH' | 'BANK' | 'POS' | 'OTHER'
export interface TreasuryAccount {
  id: string; branchId: string | null; branchCode: string | null; branchName: string | null
  code: string; name: string; accountType: TreasuryAccountType; active: boolean
  currentBalance: string | number; openingBalanceAllowed: boolean; createdAt: string; updatedAt: string
}
export interface CreateTreasuryAccountRequest { code: string; name: string; accountType: TreasuryAccountType; branchId: string | null }
export interface OpeningBalanceRequest { amount: string; date: string; reason: string }
export interface TreasuryFilters { branchId: string; accountType: TreasuryAccountType | ''; active: '' | 'true' | 'false' }
