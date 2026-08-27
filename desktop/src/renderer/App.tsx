import { Navigate, Route, Routes } from 'react-router-dom'
import { useAuth } from './auth/AuthContext'
import { AppShell } from './routes/AppShell'
import { LoginPage } from './routes/LoginPage'

export default function App(): React.JSX.Element {
  const { authenticated } = useAuth()

  return (
    <Routes>
      <Route path="/login" element={authenticated ? <Navigate to="/app" replace /> : <LoginPage />} />
      <Route path="/app" element={authenticated ? <AppShell /> : <Navigate to="/login" replace />} />
      <Route path="*" element={<Navigate to={authenticated ? '/app' : '/login'} replace />} />
    </Routes>
  )
}
