export type DashboardLayout = 'EMPTY' | 'SINGLE_BRANCH' | 'MULTI_BRANCH'

export function dashboardLayout(accessibleActiveBranchCount: number): DashboardLayout {
  if (accessibleActiveBranchCount <= 0) return 'EMPTY'
  return accessibleActiveBranchCount === 1 ? 'SINGLE_BRANCH' : 'MULTI_BRANCH'
}
