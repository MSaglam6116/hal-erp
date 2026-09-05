import type { AccessibleBranch, TenantUserRole } from '../../auth/types'

export interface UserResponse {
  id: string
  organizationId: string
  username: string
  email: string | null
  firstName: string
  lastName: string
  active: boolean
  roles: TenantUserRole[]
  assignedBranches: AccessibleBranch[]
  accessibleBranches: AccessibleBranch[]
  createdAt: string
  updatedAt: string
}

export interface UpdateUserAccessRequest { roles: TenantUserRole[]; branchIds: string[] }
export interface UpdateUserProfileRequest { email: string | null; firstName: string; lastName: string }

export interface CreateUserRequest {
  username: string
  email: string | null
  password: string
  firstName: string
  lastName: string
  roles: TenantUserRole[]
  branchIds: string[]
}
