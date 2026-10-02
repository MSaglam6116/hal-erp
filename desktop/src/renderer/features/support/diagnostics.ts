import { ApiClientError, apiRequest, apiTarget } from '../../api/client'

export interface BackendDiagnostics {
  reachable: boolean | null
  backendVersion: string | null
  organizationId: string | null
  branch: string | null
  databaseStatus: string | null
  schemaVersion: string | null
  environment: string | null
  serverTime: string | null
  javaVersion: string | null
}

export interface SupportDiagnostics extends Record<string, unknown> {
  desktopVersion: string | null
  backendTarget: string | null
  backendHost: string | null
  authenticated: boolean
  platform: string
  backend: BackendDiagnostics
}

export interface DiagnosticsSnapshot {
  diagnostics: SupportDiagnostics
  connection: 'connected' | 'unavailable' | 'failed'
}

const emptyBackend = (): BackendDiagnostics => ({
  reachable: null, backendVersion: null, organizationId: null, branch: null,
  databaseStatus: null, schemaVersion: null, environment: null, serverTime: null, javaVersion: null
})

function text(value: unknown): string | null {
  return typeof value === 'string' && value.length <= 200 && !/[\u0000-\u001f\u007f]/.test(value)
    ? value : null
}

/** Never retain an unrestricted response, error body, runtime config or environment in support state. */
export function safeBackendDiagnostics(input: unknown): BackendDiagnostics {
  if (!input || typeof input !== 'object' || Array.isArray(input)) throw new Error('Invalid diagnostics')
  const value = input as Record<string, unknown>
  if (typeof value.reachable !== 'boolean' || !text(value.backendVersion)
      || !text(value.databaseStatus) || !text(value.schemaVersion)) throw new Error('Invalid diagnostics')
  return {
    reachable: value.reachable,
    backendVersion: text(value.backendVersion),
    organizationId: text(value.organizationId),
    branch: text(value.branch),
    databaseStatus: text(value.databaseStatus),
    schemaVersion: text(value.schemaVersion),
    environment: text(value.environment),
    serverTime: text(value.serverTime),
    javaVersion: text(value.javaVersion)
  }
}

function safeTarget(): { backendTarget: string | null; backendHost: string | null } {
  try {
    const url = new URL(apiTarget())
    const loopback = ['localhost', '127.0.0.1', '[::1]'].includes(url.hostname)
    if ((url.protocol !== 'https:' && !(url.protocol === 'http:' && loopback))
        || url.username || url.password || url.search || url.hash) throw new Error('Unsafe target')
    return { backendTarget: url.toString().replace(/\/$/, ''), backendHost: url.host }
  } catch { return { backendTarget: null, backendHost: null } }
}

export async function loadSupportDiagnostics(branchId: string | null,
  desktop: Pick<Window['desktop'], 'version' | 'platform'>): Promise<DiagnosticsSnapshot> {
  const [version, response] = await Promise.allSettled([
    Promise.resolve().then(() => desktop.version()),
    apiRequest<unknown>(`/api/diagnostics${branchId ? `?branchId=${encodeURIComponent(branchId)}` : ''}`)
      .then(safeBackendDiagnostics)
  ])
  const backend = response.status === 'fulfilled' ? response.value : emptyBackend()
  const unavailable = response.status === 'rejected' && response.reason instanceof ApiClientError
    && response.reason.details.status === 0
  if (unavailable) backend.reachable = false
  return {
    connection: response.status === 'fulfilled' ? 'connected' : unavailable ? 'unavailable' : 'failed',
    diagnostics: {
      desktopVersion: version.status === 'fulfilled' ? text(version.value) : null,
      ...safeTarget(), authenticated: true, platform: desktop.platform, backend
    }
  }
}

export async function exportSupportDiagnostics(diagnostics: SupportDiagnostics,
  bridge: Pick<Window['desktop'], 'exportSupportInfo'>): Promise<'saved' | 'cancelled' | 'failed'> {
  try { return await bridge.exportSupportInfo(diagnostics) ? 'saved' : 'cancelled' }
  catch { return 'failed' }
}
