import type { CurrentUser } from '../../auth/types'

/** Authorization sets exposed by Auth; labels, ordering and tokens do not identify report scope. */
export function reportPermissionContext(user: Pick<CurrentUser, 'roles' | 'accessibleBranches'> | null): string {
  const roles = [...new Set(user?.roles ?? [])].sort()
  const branchIds = [...new Set(user?.accessibleBranches.map(branch => branch.id) ?? [])].sort()
  return JSON.stringify([roles, branchIds])
}
