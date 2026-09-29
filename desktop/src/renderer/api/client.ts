import type { ApiError, LoginRequest, LoginResponse, PlatformLoginRequest, SessionUser } from '../auth/types'

let apiBaseUrl = ''
export function configureApiBaseUrl(value: string): void { apiBaseUrl = value.replace(/\/$/, '') }
export function apiHost(): string { try { return new URL(apiBaseUrl).host } catch { return 'Yapılandırılamadı' } }
export function apiTarget(): string { return apiBaseUrl || 'Yapılandırılmadı' }

let accessToken: string | null = null
let accessTokenGeneration = 0
let unauthorizedHandler: (() => void) | null = null
let forbiddenHandler: (() => void) | null = null

export class ApiClientError extends Error {
  readonly details: ApiError
  constructor(details: ApiError) {
    super(details.message)
    this.details = details
    this.name = 'ApiClientError'
  }
}

export function setAccessToken(token: string | null): void {
  accessToken = token
  accessTokenGeneration += 1
}

export function setUnauthorizedHandler(handler: (() => void) | null): void {
  unauthorizedHandler = handler
}

export function setForbiddenHandler(handler: (() => void) | null): void {
  forbiddenHandler = handler
}

export async function apiRequest<T>(path: string, init: RequestInit = {}): Promise<T> {
  if (!apiBaseUrl) throw new ApiClientError({ status: 0, error: 'Configuration Error', message: 'Backend adresi yapılandırılmamış.' })
  const headers = new Headers(init.headers)
  headers.set('Accept', 'application/json')
  if (init.body && !(init.body instanceof FormData)) headers.set('Content-Type', 'application/json')
  const requestToken = accessToken
  const requestGeneration = accessTokenGeneration
  if (requestToken) headers.set('Authorization', `Bearer ${requestToken}`)

  let response: Response
  try {
    response = await fetch(`${apiBaseUrl}${path}`, { ...init, headers })
  } catch {
    throw new ApiClientError({
      status: 0,
      error: 'Network Error',
      message: 'Sunucuya ulaşılamıyor. Bağlantınızı ve sunucu durumunu kontrol edin.'
    })
  }

  if (!response.ok) {
    const fallback: ApiError = {
      status: response.status,
      error: response.statusText || 'Request Error',
      message: messageForStatus(response.status)
    }
    let details = fallback
    try {
      details = { ...fallback, ...(await response.json() as Partial<ApiError>) }
    } catch {
      // Keep the safe status-based fallback when the response is not JSON.
    }
    const currentSession = requestGeneration === accessTokenGeneration && requestToken === accessToken
    if (response.status === 401 && requestToken && currentSession) unauthorizedHandler?.()
    if (response.status === 403 && requestToken && currentSession && path !== '/api/subscription/status') forbiddenHandler?.()
    throw new ApiClientError(details)
  }

  if (response.status === 204) return undefined as T
  return response.json() as Promise<T>
}

export async function apiBlob(path:string):Promise<Blob>{
  if(!apiBaseUrl)throw new ApiClientError({status:0,error:'Configuration Error',message:'Backend adresi yapılandırılmamış.'})
  const requestToken=accessToken,requestGeneration=accessTokenGeneration;const headers=new Headers();if(requestToken)headers.set('Authorization',`Bearer ${requestToken}`)
  let response:Response;try{response=await fetch(`${apiBaseUrl}${path}`,{headers})}catch{throw new ApiClientError({status:0,error:'Network Error',message:'Sunucuya ulaşılamıyor.'})}
  if(!response.ok){const fallback:ApiError={status:response.status,error:response.statusText,message:messageForStatus(response.status)};let details=fallback;try{details={...fallback,...(await response.json() as Partial<ApiError>)}}catch{/* Keep the status fallback for non-JSON responses. */}const currentSession=requestGeneration===accessTokenGeneration&&requestToken===accessToken;if(response.status===401&&requestToken&&currentSession)unauthorizedHandler?.();if(response.status===403&&requestToken&&currentSession)forbiddenHandler?.();throw new ApiClientError(details)}
  return response.blob()
}

function messageForStatus(status: number): string {
  switch (status) {
    case 400: return 'Gönderilen bilgiler geçersiz.'
    case 401: return 'Oturum doğrulanamadı.'
    case 403: return 'Bu işlem için yetkiniz bulunmuyor.'
    case 404: return 'İstenen kayıt bulunamadı.'
    case 409: return 'İşlem mevcut durumla çakışıyor.'
    default: return 'İşlem tamamlanamadı.'
  }
}

export const authApi = {
  login: (payload: LoginRequest) => apiRequest<LoginResponse>('/api/auth/login', {
    method: 'POST',
    body: JSON.stringify(payload)
  }),
  platformLogin: (payload: PlatformLoginRequest) => apiRequest<LoginResponse>('/api/platform/auth/login', {
    method: 'POST',
    body: JSON.stringify(payload)
  }),
  me: () => apiRequest<SessionUser>('/api/auth/me'),
  changePassword: (currentPassword: string, newPassword: string) => apiRequest<void>('/api/auth/change-password', {
    method: 'POST', body: JSON.stringify({ currentPassword, newPassword })
  })
}
