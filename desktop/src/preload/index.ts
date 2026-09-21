import { contextBridge, ipcRenderer } from 'electron'

contextBridge.exposeInMainWorld('desktop', Object.freeze({
  platform: process.platform,
  version: (): Promise<string> => ipcRenderer.invoke('app:version'),
  runtimeConfig: (): Promise<unknown> => ipcRenderer.invoke('app:runtime-config'),
  exportSupportInfo: (diagnostics: Record<string, unknown>): Promise<boolean> => ipcRenderer.invoke('support:export', diagnostics),
  composeMail: (address: string, subject: string, body: string): Promise<boolean> => ipcRenderer.invoke('support:compose-mail', address, subject, body),
  savePdf: (fileName: string, landscape: boolean): Promise<'saved' | 'cancelled' | 'failed'> => ipcRenderer.invoke('document:save-pdf', fileName, landscape),
  saveCsv: (fileName: string, content: string): Promise<'saved' | 'cancelled' | 'failed'> => ipcRenderer.invoke('document:save-csv', fileName, content),
  setUnsavedChanges: (dirty: boolean): void => ipcRenderer.send('unsaved-changes:set', dirty)
}))
