import { contextBridge, ipcRenderer } from 'electron'

contextBridge.exposeInMainWorld('desktop', Object.freeze({
  platform: process.platform,
  setUnsavedChanges: (dirty: boolean): void => ipcRenderer.send('unsaved-changes:set', dirty)
}))
