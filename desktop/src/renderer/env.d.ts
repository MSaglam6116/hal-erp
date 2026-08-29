/// <reference types="vite/client" />

interface Window {
  desktop: Readonly<{
    platform: NodeJS.Platform
    version: () => Promise<string>
    setUnsavedChanges: (dirty: boolean) => void
  }>
}
