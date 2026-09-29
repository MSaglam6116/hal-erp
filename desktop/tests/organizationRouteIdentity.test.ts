import assert from 'node:assert/strict'
import fs from 'node:fs'
import test from 'node:test'
import { mutateCurrentRoute, RouteIdentityGuard } from '../src/renderer/features/definitions/routeIdentity.ts'

class Deferred<T> {
  readonly promise: Promise<T>
  private resolvePromise!: (value: T) => void

  constructor() {
    this.promise = new Promise(resolve => { this.resolvePromise = resolve })
  }

  resolve(value: T): void { this.resolvePromise(value) }
}

test('late company A and branch-list responses cannot replace company B or its mutation identity', async () => {
  const identity = new RouteIdentityGuard()
  const companyA = new Deferred<{ id: string; name: string }>()
  const branchesA = new Deferred<string[]>()
  const companyB = new Deferred<{ id: string; name: string }>()
  const branchesB = new Deferred<string[]>()
  let displayed: { companyId: string; name: string; branches: string[] } | null = null

  const load = async (routeId: string, company: Deferred<{ id: string; name: string }>,
    branches: Deferred<string[]>): Promise<void> => {
    const request = identity.request(routeId)
    const [row, rows] = await Promise.all([company.promise, branches.promise])
    if (request.accepts(row.id)) displayed = { companyId: row.id, name: row.name, branches: rows }
  }

  identity.routeTo('company-A')
  const loadA = load('company-A', companyA, branchesA)
  identity.routeTo('company-B')
  const loadB = load('company-B', companyB, branchesB)
  companyB.resolve({ id: 'company-B', name: 'Company B' }); branchesB.resolve(['branch-B'])
  await loadB
  companyA.resolve({ id: 'company-A', name: 'Company A' }); branchesA.resolve(['branch-A'])
  await loadA

  assert.deepEqual(displayed, { companyId: 'company-B', name: 'Company B', branches: ['branch-B'] })
  const mutationTargets: string[] = []
  const saved = await mutateCurrentRoute(identity, 'company-B', 'company-B', async id => {
    mutationTargets.push(id)
    return { id }
  })
  const stale = await mutateCurrentRoute(identity, 'company-B', 'company-A', async id => {
    mutationTargets.push(id)
    return { id }
  })
  assert.equal(saved?.id, 'company-B')
  assert.equal(stale, null)
  assert.deepEqual(mutationTargets, ['company-B'])
})

test('late branch A company response cannot replace branch B dependent state or mutations', async () => {
  const identity = new RouteIdentityGuard()
  const branchA = new Deferred<{ id: string; companyId: string; name: string }>()
  const companyA = new Deferred<{ id: string; name: string }>()
  const branchB = new Deferred<{ id: string; companyId: string; name: string }>()
  const companyB = new Deferred<{ id: string; name: string }>()
  let displayed: { branchId: string; branchName: string; companyName: string } | null = null

  const load = async (routeId: string, branch: Deferred<{ id: string; companyId: string; name: string }>,
    company: Deferred<{ id: string; name: string }>): Promise<void> => {
    const request = identity.request(routeId)
    const branchRow = await branch.promise
    if (!request.accepts(branchRow.id)) return
    const companyRow = await company.promise
    if (request.accepts(branchRow.id) && companyRow.id === branchRow.companyId) {
      displayed = { branchId: branchRow.id, branchName: branchRow.name, companyName: companyRow.name }
    }
  }

  identity.routeTo('branch-A')
  const loadA = load('branch-A', branchA, companyA)
  branchA.resolve({ id: 'branch-A', companyId: 'company-A', name: 'Branch A' })
  await Promise.resolve()
  identity.routeTo('branch-B')
  const loadB = load('branch-B', branchB, companyB)
  branchB.resolve({ id: 'branch-B', companyId: 'company-B', name: 'Branch B' })
  companyB.resolve({ id: 'company-B', name: 'Company B' })
  await loadB
  companyA.resolve({ id: 'company-A', name: 'Company A' })
  await loadA

  assert.deepEqual(displayed,
    { branchId: 'branch-B', branchName: 'Branch B', companyName: 'Company B' })

  const activationTargets: string[] = []
  const modeTargets: string[] = []
  await mutateCurrentRoute(identity, 'branch-B', 'branch-B', async id => {
    activationTargets.push(id); return { id }
  })
  await mutateCurrentRoute(identity, 'branch-B', 'branch-B', async id => {
    modeTargets.push(id); return { id }
  })
  await mutateCurrentRoute(identity, 'branch-B', 'branch-A', async id => {
    activationTargets.push(id); return { id }
  })
  assert.deepEqual(activationTargets, ['branch-B'])
  assert.deepEqual(modeTargets, ['branch-B'])
})

test('mutation response from a previous route is ignored after navigation', async () => {
  const identity = new RouteIdentityGuard()
  const response = new Deferred<{ id: string }>()
  identity.routeTo('branch-A')
  const mutation = mutateCurrentRoute(identity, 'branch-A', 'branch-A', () => response.promise)
  identity.routeTo('branch-B')
  response.resolve({ id: 'branch-A' })
  assert.equal(await mutation, null)
})

test('detail pages clear entity state and key operating-mode state by current branch route', () => {
  const source = fs.readFileSync(new URL(
    '../src/renderer/features/definitions/OrganizationStructurePages.tsx', import.meta.url), 'utf8')

  assert.ok(source.includes('setRow(null);setBranches([]);setError(null);setConfirm(false);setBusy(false)'))
  assert.ok(source.includes('setRow(null);setCompany(null);setError(null);setConfirm(false);setBusy(false)'))
  assert.ok(source.includes('companyId&&row?.id===companyId'))
  assert.ok(source.includes('branchId&&row?.id===branchId'))
  assert.ok(source.includes('company?.id===currentRow.companyId'))
  assert.ok(source.includes('key={branchId} branch={currentRow} routeBranchId={branchId}'))
  assert.ok(source.includes('[branch.id,branch.operatingModePolicy,branch.defaultBusinessMode]'))
})
