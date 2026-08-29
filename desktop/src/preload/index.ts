import { contextBridge, ipcRenderer } from 'electron'

contextBridge.exposeInMainWorld('desktop', Object.freeze({
  platform: process.platform,
  version: (): Promise<string> => ipcRenderer.invoke('app:version'),
  setUnsavedChanges: (dirty: boolean): void => ipcRenderer.send('unsaved-changes:set', dirty)
}))
