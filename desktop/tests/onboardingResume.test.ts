import assert from 'node:assert/strict'
import fs from 'node:fs'
import test from 'node:test'
import { canResumeImport, isClosedImport } from '../src/renderer/features/onboarding/importResume.ts'

test('failed and interrupted batches remain resumable while completed batches are closed', () => {
  assert.equal(canResumeImport('FAILED'), true)
  assert.equal(canResumeImport('IMPORTING'), true)
  assert.equal(canResumeImport('READY'), true)
  assert.equal(canResumeImport('COMPLETED'), false)
  assert.equal(isClosedImport('FAILED'), false)
  assert.equal(isClosedImport('COMPLETED'), true)
  assert.equal(isClosedImport('CANCELLED'), true)
})

test('history reopens and confirms the existing batch UUID instead of uploading a replacement', () => {
  const page = fs.readFileSync(new URL(
    '../src/renderer/features/onboarding/OnboardingPage.tsx', import.meta.url), 'utf8')
  const api = fs.readFileSync(new URL(
    '../src/renderer/features/onboarding/api.ts', import.meta.url), 'utf8')

  assert.ok(page.includes('onboardingApi.list()'))
  assert.ok(page.includes('onboardingApi.batch(id)'))
  assert.ok(page.includes('onboardingApi.confirm(batch.id)'))
  assert.ok(page.includes('Aç ve devam et'))
  assert.ok(api.includes('/api/admin/imports?page=${page}&size=20'))
  assert.ok(api.includes('/api/admin/imports/${id}/confirm'))
})
