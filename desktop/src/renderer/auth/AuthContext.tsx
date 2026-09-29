import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react'
import type { PropsWithChildren } from 'react'
import { ApiClientError, authApi, setAccessToken, setForbiddenHandler, setUnauthorizedHandler } from '../api/client'
import { subscriptionApi } from '../features/subscription/api'
import type { SubscriptionResponse } from '../features/subscription/types'
import type { AccessibleBranch, CurrentUser, LoginRequest, PlatformCurrentUser, SessionUser } from './types'
import { clearRememberedState } from '../shared/rememberedState'
import { SessionGeneration } from './sessionGeneration'

interface AuthState {
  accessToken: string | null
  currentUser: CurrentUser | null
  platformUser: PlatformCurrentUser | null
  sessionUser: SessionUser | null
  subscription: SubscriptionResponse | null
  selectedBranch: AccessibleBranch | null
  loading: boolean
  authenticated: boolean
  login: (request: LoginRequest) => Promise<void>
  logout: () => void
  selectBranch: (branchId: string) => void
  refreshCurrentUser: () => Promise<void>
  refreshSubscription: () => Promise<void>
}

const AuthContext = createContext<AuthState | null>(null)

export function AuthProvider({ children }: PropsWithChildren): React.JSX.Element {
  const [token, setToken] = useState<string | null>(null)
  const [currentUser, setCurrentUser] = useState<CurrentUser | null>(null)
  const [platformUser, setPlatformUser] = useState<PlatformCurrentUser | null>(null)
  const [subscription, setSubscription] = useState<SubscriptionResponse | null>(null)
  const [selectedBranch, setSelectedBranch] = useState<AccessibleBranch | null>(null)
  const [loading, setLoading] = useState(false)
  const sessionGeneration = useRef(new SessionGeneration())

  const logout = useCallback(() => {
    sessionGeneration.current.advance()
    setAccessToken(null)
    clearRememberedState()
    setToken(null)
    setCurrentUser(null)
    setPlatformUser(null)
    setSubscription(null)
    setSelectedBranch(null)
    setLoading(false)
  }, [])

  useEffect(() => {
    setUnauthorizedHandler(() => { sessionStorage.setItem('hal-erp-session-expired', '1'); logout() })
    return () => setUnauthorizedHandler(null)
  }, [logout])

  const establishSession = useCallback(async (accessToken: string, accountType: SessionUser['accountType'], generation: number) => {
    if (!sessionGeneration.current.isCurrent(generation)) return
    setAccessToken(accessToken)
    const user = await authApi.me()
    if (!sessionGeneration.current.isCurrent(generation)) return
    if (user.accountType !== accountType) throw new Error('Oturum türü doğrulanamadı.')
    if (user.accountType === 'PLATFORM') {
      setPlatformUser(user)
      setCurrentUser(null)
      setSubscription(null)
      setSelectedBranch(null)
    } else {
      const status = await subscriptionStatusOrNull()
      if (!sessionGeneration.current.isCurrent(generation)) return
      setCurrentUser(user)
      setPlatformUser(null)
      setSubscription(status)
      setSelectedBranch(user.accessibleBranches[0] ?? null)
    }
    setToken(accessToken)
  }, [])

  const login = useCallback(async (request: LoginRequest) => {
    const generation = sessionGeneration.current.advance()
    setLoading(true)
    try {
      const response = await authApi.login(request)
      if (!sessionGeneration.current.isCurrent(generation)) return
      await establishSession(response.accessToken, response.accountType, generation)
    } catch (error) {
      if (!sessionGeneration.current.isCurrent(generation)) throw error
      setAccessToken(null)
      setToken(null)
      setCurrentUser(null)
      setPlatformUser(null)
      setSubscription(null)
      setSelectedBranch(null)
      throw error
    } finally {
      if (sessionGeneration.current.isCurrent(generation)) setLoading(false)
    }
  }, [establishSession])

  const selectBranch = useCallback((branchId: string) => {
    setSelectedBranch(currentUser?.accessibleBranches.find(branch => branch.id === branchId) ?? null)
  }, [currentUser])

  const refreshSubscription = useCallback(async () => {
    if (!currentUser) return
    const generation = sessionGeneration.current.capture()
    const status = await subscriptionStatusOrNull()
    if (sessionGeneration.current.isCurrent(generation)) setSubscription(status)
  }, [currentUser])

  useEffect(() => {
    if (!currentUser) { setForbiddenHandler(null); return }
    setForbiddenHandler(() => { void refreshSubscription().catch(() => undefined) })
    return () => setForbiddenHandler(null)
  }, [currentUser, refreshSubscription])

  useEffect(() => {
    if (!currentUser || !subscription?.usable || !subscription.endsAt) return
    const untilExpiration = Date.parse(subscription.endsAt) - Date.now() + 100
    const delay = Math.min(Math.max(untilExpiration, 0), 3_600_000)
    const timer = window.setTimeout(() => { void refreshSubscription().catch(() => undefined) }, delay)
    return () => window.clearTimeout(timer)
  }, [currentUser, subscription, refreshSubscription])

  const refreshCurrentUser = useCallback(async () => {
    const generation = sessionGeneration.current.capture()
    const user = await authApi.me()
    if (!sessionGeneration.current.isCurrent(generation)) return
    if (user.accountType === 'PLATFORM') {
      setPlatformUser(user)
      setCurrentUser(null)
      setSubscription(null)
      setSelectedBranch(null)
      return
    }
    setPlatformUser(null)
    setCurrentUser(user)
    setSelectedBranch(previous => user.accessibleBranches.find(branch => branch.id === previous?.id)
      ?? user.accessibleBranches[0] ?? null)
    const status = await subscriptionStatusOrNull()
    if (sessionGeneration.current.isCurrent(generation)) setSubscription(status)
  }, [])

  const sessionUser = currentUser ?? platformUser
  const value = useMemo<AuthState>(() => ({
    accessToken: token,
    currentUser,
    platformUser,
    sessionUser,
    subscription,
    selectedBranch,
    loading,
    authenticated: token !== null && sessionUser !== null,
    login,
    logout,
    selectBranch,
    refreshCurrentUser,
    refreshSubscription
  }), [token, currentUser, platformUser, sessionUser, subscription, selectedBranch, loading, login,
    logout, selectBranch, refreshCurrentUser, refreshSubscription])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth(): AuthState {
  const context = useContext(AuthContext)
  if (!context) throw new Error('useAuth must be used within AuthProvider')
  return context
}

async function subscriptionStatusOrNull(): Promise<SubscriptionResponse | null> {
  try { return await subscriptionApi.status() }
  catch (error) {
    if (error instanceof ApiClientError && error.details.status === 404) return null
    throw error
  }
}
