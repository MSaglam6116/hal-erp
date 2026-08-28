import type { AccessibleBranch, UserRole } from '../../auth/types'

export interface UserResponse {
  id: string
  organizationId: string
  username: string
  email: string | null
  firstName: string
  lastName: string
  active: boolean
  roles: UserRole[]
  assignedBranches: AccessibleBranch[]
  accessibleBranches: AccessibleBranch[]
  createdAt: string
  updatedAt: string
}

export interface UpdateUserAccessRequest { roles: UserRole[]; branchIds: string[] }

export interface CreateUserRequest {
  username: string
  email: string | null
  password: string
  firstName: string
  lastName: string
  roles: UserRole[]
  branchIds: string[]
}
