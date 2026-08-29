import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { MemoryRouter } from 'react-router-dom'
import App from './App'
import { AuthProvider } from './auth/AuthContext'
import { UnsavedChangesProvider } from './shared/UnsavedChangesContext'
import { KeyboardShortcutsProvider } from './shortcuts/KeyboardShortcutsContext'
import './styles/app.css'

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <MemoryRouter>
      <AuthProvider>
        <UnsavedChangesProvider><KeyboardShortcutsProvider><App /></KeyboardShortcutsProvider></UnsavedChangesProvider>
      </AuthProvider>
    </MemoryRouter>
  </StrictMode>
)
