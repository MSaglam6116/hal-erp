export interface LoginRequest {
  organizationCode: string
  username: string
  password: string
}

export interface PlatformLoginRequest {
  username: string
  password: string
}

export interface LoginResponse {
  accountType: 'PLATFORM' | 'ORGANIZATION'
  accessToken: string
  tokenType: string
  expiresAt: string
}

export interface AccessibleBranch {
  id: string
  code: string
  name: string
}

export type UserRole = 'SUPER_ADMIN' | 'ORG_ADMIN' | 'MANAGER' | 'SALES' | 'RECEIVING' | 'CASHIER'
export type TenantUserRole = Exclude<UserRole, 'SUPER_ADMIN'>

export interface CurrentUser {
  accountType: 'ORGANIZATION'
  id: string
  organizationId: string
  username: string
  email: string | null
  firstName: string
  lastName: string
  active: boolean
  roles: TenantUserRole[]
  accessibleBranches: AccessibleBranch[]
  createdAt: string
  updatedAt: string
  organizationCode?: string | null
  organizationName?: string | null
}

export interface PlatformCurrentUser {
  accountType: 'PLATFORM'
  id: string
  organizationId: null
  username: string
  email: string | null
  firstName: string
  lastName: string
  active: boolean
  roles: ['SUPER_ADMIN']
  accessibleBranches: []
  createdAt: string
  updatedAt: string
}

export type SessionUser = CurrentUser | PlatformCurrentUser

export interface ApiError {
  timestamp?: string
  status: number
  error: string
  message: string
  path?: string
  validationErrors?: Record<string, string>
  fieldErrors?: { code?: string; field: string; message: string }[]
  code?: string
  details?: Record<string, string>
}
