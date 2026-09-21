export type TreasuryAccountType = 'CASH' | 'BANK' | 'POS' | 'OTHER'
export interface TreasuryAccount {
  id: string; branchId: string | null; branchCode: string | null; branchName: string | null
  code: string; name: string; accountType: TreasuryAccountType; active: boolean
  currentBalance: string | number; openingBalanceAllowed: boolean; createdAt: string; updatedAt: string
}
export interface CreateTreasuryAccountRequest { code?: string; name: string; accountType: TreasuryAccountType; branchId: string | null }
export interface OpeningBalanceRequest { amount: string; date: string; reason: string }
export interface TreasuryFilters { branchId: string; accountType: TreasuryAccountType | ''; active: '' | 'true' | 'false' }
export type TreasuryMovementType='OPENING_BALANCE'|'CUSTOMER_COLLECTION'|'CUSTOMER_COLLECTION_REVERSAL'|'PRODUCER_PAYMENT'|'PRODUCER_PAYMENT_REVERSAL'|'TREASURY_TRANSFER_OUT'|'TREASURY_TRANSFER_IN'|'TREASURY_TRANSFER_OUT_REVERSAL'|'TREASURY_TRANSFER_IN_REVERSAL'
export interface TreasuryMovement{id:string;movementDate:string;movementType:TreasuryMovementType;amount:string|number;referenceType:string;referenceId:string;businessReference:string|null;description:string|null;createdAt:string}
export interface Page<T>{content:T[];number:number;size:number;totalElements:number;totalPages:number;first:boolean;last:boolean}
export interface TreasuryStatement{account:TreasuryAccount;from:string|null;to:string|null;movementType:TreasuryMovementType|null;openingBalance:string|number;periodNetMovement:string|number;closingBalance:string|number;movements:Page<TreasuryMovement>}
export type TreasuryTransferStatus='COMPLETED'|'REVERSED'
export interface TreasuryTransfer{id:string;referenceNumber:string;sourceAccountId:string;sourceAccountCode:string;sourceAccountName:string;destinationAccountId:string;destinationAccountCode:string;destinationAccountName:string;amount:string|number;transferDate:string;notes:string|null;status:TreasuryTransferStatus;createdAt:string;updatedAt:string}
