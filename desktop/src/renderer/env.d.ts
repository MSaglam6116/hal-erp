/// <reference types="vite/client" />

interface Window {
  desktop: Readonly<{
    platform: NodeJS.Platform
    version: () => Promise<string>
    runtimeConfig: () => Promise<RuntimeConfiguration>
    exportSupportInfo: (diagnostics: Record<string, unknown>) => Promise<boolean>
    composeMail: (address: string, subject: string, body: string) => Promise<boolean>
    savePdf: (fileName: string, landscape: boolean) => Promise<'saved' | 'cancelled' | 'failed'>
    saveCsv: (fileName: string, content: string) => Promise<'saved' | 'cancelled' | 'failed'>
    setUnsavedChanges: (dirty: boolean) => void
  }>
}

interface RuntimeConfiguration {
  apiBaseUrl: string | null
  source: 'environment' | 'file' | 'development-default' | 'missing'
  configPath: string
  error: string | null
}
