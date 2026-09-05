import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import type { PropsWithChildren } from 'react'
import { authApi, setAccessToken, setForbiddenHandler, setUnauthorizedHandler } from '../api/client'
import { subscriptionApi } from '../features/subscription/api'
import type { SubscriptionResponse } from '../features/subscription/types'
import type { AccessibleBranch, CurrentUser, LoginRequest, PlatformCurrentUser, PlatformLoginRequest, SessionUser } from './types'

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
  platformLogin: (request: PlatformLoginRequest) => Promise<void>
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

  const logout = useCallback(() => {
    setAccessToken(null)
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

  const establishSession = useCallback(async (accessToken: string) => {
    setAccessToken(accessToken)
    const user = await authApi.me()
    if (user.accountType === 'PLATFORM') {
      setPlatformUser(user)
      setCurrentUser(null)
      setSubscription(null)
      setSelectedBranch(null)
    } else {
      const status = await subscriptionApi.status()
      setCurrentUser(user)
      setPlatformUser(null)
      setSubscription(status)
      setSelectedBranch(user.accessibleBranches[0] ?? null)
    }
    setToken(accessToken)
  }, [])

  const authenticate = useCallback(async (request: LoginRequest | PlatformLoginRequest, platform: boolean) => {
    setLoading(true)
    try {
      const response = platform
        ? await authApi.platformLogin(request as PlatformLoginRequest)
        : await authApi.login(request as LoginRequest)
      await establishSession(response.accessToken)
    } catch (error) {
      setAccessToken(null)
      setToken(null)
      setCurrentUser(null)
      setPlatformUser(null)
      setSubscription(null)
      setSelectedBranch(null)
      throw error
    } finally {
      setLoading(false)
    }
  }, [establishSession])

  const login = useCallback((request: LoginRequest) => authenticate(request, false), [authenticate])
  const platformLogin = useCallback((request: PlatformLoginRequest) => authenticate(request, true), [authenticate])

  const selectBranch = useCallback((branchId: string) => {
    setSelectedBranch(currentUser?.accessibleBranches.find(branch => branch.id === branchId) ?? null)
  }, [currentUser])

  const refreshSubscription = useCallback(async () => {
    if (!currentUser) return
    setSubscription(await subscriptionApi.status())
  }, [currentUser])

  useEffect(() => {
    if (!currentUser) { setForbiddenHandler(null); return }
    setForbiddenHandler(() => { void refreshSubscription().catch(() => undefined) })
    return () => setForbiddenHandler(null)
  }, [currentUser, refreshSubscription])

  useEffect(() => {
    if (!currentUser || !subscription?.usable || !subscription.endsAt) return
    const untilExpiration = Date.parse(subscription.endsAt) - Date.now() + 100
    const delay = Math.min(Math.max(untilExpiration, 0), 2_147_000_000)
    const timer = window.setTimeout(() => { void refreshSubscription().catch(() => undefined) }, delay)
    return () => window.clearTimeout(timer)
  }, [currentUser, subscription, refreshSubscription])

  const refreshCurrentUser = useCallback(async () => {
    const user = await authApi.me()
    if (user.accountType === 'PLATFORM') {
      setPlatformUser(user)
      return
    }
    setCurrentUser(user)
    setSelectedBranch(previous => user.accessibleBranches.find(branch => branch.id === previous?.id)
      ?? user.accessibleBranches[0] ?? null)
    setSubscription(await subscriptionApi.status())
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
    platformLogin,
    logout,
    selectBranch,
    refreshCurrentUser,
    refreshSubscription
  }), [token, currentUser, platformUser, sessionUser, subscription, selectedBranch, loading, login,
    platformLogin, logout, selectBranch, refreshCurrentUser, refreshSubscription])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth(): AuthState {
  const context = useContext(AuthContext)
  if (!context) throw new Error('useAuth must be used within AuthProvider')
  return context
}
