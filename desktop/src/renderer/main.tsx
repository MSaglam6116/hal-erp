import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { MemoryRouter } from 'react-router-dom'
import App from './App'
import { AuthProvider } from './auth/AuthContext'
import { ErrorBoundary } from './shared/ErrorBoundary'
import { NotificationProvider } from './shared/notifications'
import { UnsavedChangesProvider } from './shared/UnsavedChangesContext'
import { KeyboardShortcutsProvider } from './shortcuts/KeyboardShortcutsContext'
import './styles/app.css'
import { configureApiBaseUrl } from './api/client'

async function start(): Promise<void> {
  const configuration = await window.desktop.runtimeConfig()
  const root = createRoot(document.getElementById('root')!)
  if (!configuration.apiBaseUrl || configuration.error) {
    root.render(<main className="startup-error"><h1>HAL ERP başlatılamadı</h1><p>{configuration.error}</p><p>Yapılandırma dosyası: {configuration.configPath}</p></main>)
    return
  }
  configureApiBaseUrl(configuration.apiBaseUrl)
  root.render(
    <StrictMode>
      <ErrorBoundary>
        <NotificationProvider>
          <MemoryRouter>
            <AuthProvider>
              <UnsavedChangesProvider><KeyboardShortcutsProvider><App /></KeyboardShortcutsProvider></UnsavedChangesProvider>
            </AuthProvider>
          </MemoryRouter>
        </NotificationProvider>
      </ErrorBoundary>
    </StrictMode>
  )
}

void start()
