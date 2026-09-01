import { Navigate } from 'react-router-dom'
import { ApiClientError } from '../../api/client'
import { useAuth } from '../../auth/AuthContext'
import type { TreasuryAccount, TreasuryAccountType } from './types'

export const treasuryTypeLabels: Record<TreasuryAccountType,string> = { CASH:'Kasa', BANK:'Banka', POS:'POS', OTHER:'Diğer' }
export function TreasuryAccess({ children }: { children: React.ReactNode }): React.JSX.Element {
  const allowed=useAuth().currentUser?.roles.some(role=>['ORG_ADMIN','MANAGER','CASHIER'].includes(role))??false
  return allowed?<>{children}</>:<Navigate to="/app" replace/>
}
export function canAdminTreasury(roles: string[]): boolean { return roles.includes('ORG_ADMIN')||roles.includes('MANAGER') }
export function scopeLabel(account:TreasuryAccount):string{return account.branchId?`${account.branchCode} · ${account.branchName}`:'Tüm Organizasyon'}
export function treasuryError(error:unknown,fallback:string):string { if(error instanceof ApiClientError){if(error.details.status===403)return 'Bu kasa veya hesaba erişim yetkiniz bulunmuyor.';if(error.details.status===404)return 'Kasa / hesap bulunamadı.';return error.details.message==='İşlem tamamlanamadı.'?fallback:error.details.message}return fallback }
export function localToday():string{const now=new Date(),offset=now.getTimezoneOffset()*60_000;return new Date(now.getTime()-offset).toISOString().slice(0,10)}
