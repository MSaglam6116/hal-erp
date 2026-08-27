export interface LoginRequest {
  organizationCode: string
  username: string
  password: string
}

export interface LoginResponse {
  accessToken: string
  tokenType: string
  expiresAt: string
}

export interface AccessibleBranch {
  id: string
  code: string
  name: string
}

export type UserRole = 'ORG_ADMIN' | 'MANAGER' | 'SALES' | 'RECEIVING' | 'CASHIER'

export interface CurrentUser {
  id: string
  organizationId: string
  username: string
  email: string | null
  firstName: string
  lastName: string
  active: boolean
  roles: UserRole[]
  accessibleBranches: AccessibleBranch[]
  createdAt: string
  updatedAt: string
}

export interface ApiError {
  timestamp?: string
  status: number
  error: string
  message: string
  path?: string
  validationErrors?: Record<string, string>
}
