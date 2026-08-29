import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import type { PropsWithChildren } from 'react'
import { authApi, setAccessToken, setUnauthorizedHandler } from '../api/client'
import type { AccessibleBranch, CurrentUser, LoginRequest } from './types'

interface AuthState {
  accessToken: string | null
  currentUser: CurrentUser | null
  selectedBranch: AccessibleBranch | null
  loading: boolean
  authenticated: boolean
  login: (request: LoginRequest) => Promise<void>
  logout: () => void
  selectBranch: (branchId: string) => void
  refreshCurrentUser: () => Promise<void>
}

const AuthContext = createContext<AuthState | null>(null)

export function AuthProvider({ children }: PropsWithChildren): React.JSX.Element {
  const [token, setToken] = useState<string | null>(null)
  const [currentUser, setCurrentUser] = useState<CurrentUser | null>(null)
  const [selectedBranch, setSelectedBranch] = useState<AccessibleBranch | null>(null)
  const [loading, setLoading] = useState(false)

  const logout = useCallback(() => {
    setAccessToken(null)
    setToken(null)
    setCurrentUser(null)
    setSelectedBranch(null)
    setLoading(false)
  }, [])

  useEffect(() => {
    setUnauthorizedHandler(() => { sessionStorage.setItem('hal-erp-session-expired', '1'); logout() })
    return () => setUnauthorizedHandler(null)
  }, [logout])

  const login = useCallback(async (request: LoginRequest) => {
    setLoading(true)
    try {
      const response = await authApi.login(request)
      setAccessToken(response.accessToken)
      const user = await authApi.me()
      setToken(response.accessToken)
      setCurrentUser(user)
      setSelectedBranch(user.accessibleBranches[0] ?? null)
    } catch (error) {
      setAccessToken(null)
      setToken(null)
      setCurrentUser(null)
      setSelectedBranch(null)
      throw error
    } finally {
      setLoading(false)
    }
  }, [])

  const selectBranch = useCallback((branchId: string) => {
    setSelectedBranch(currentUser?.accessibleBranches.find(branch => branch.id === branchId) ?? null)
  }, [currentUser])

  const refreshCurrentUser = useCallback(async () => {
    const user = await authApi.me()
    setCurrentUser(user)
    setSelectedBranch(previous => user.accessibleBranches.find(branch => branch.id === previous?.id)
      ?? user.accessibleBranches[0] ?? null)
  }, [])

  const value = useMemo<AuthState>(() => ({
    accessToken: token,
    currentUser,
    selectedBranch,
    loading,
    authenticated: token !== null && currentUser !== null,
    login,
    logout,
    selectBranch,
    refreshCurrentUser
  }), [token, currentUser, selectedBranch, loading, login, logout, selectBranch, refreshCurrentUser])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth(): AuthState {
  const context = useContext(AuthContext)
  if (!context) throw new Error('useAuth must be used within AuthProvider')
  return context
}
