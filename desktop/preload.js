const { contextBridge, ipcRenderer } = require("electron");
contextBridge.exposeInMainWorld("jarvisDesktop", {
  askAI: (payload) => ipcRenderer.invoke("jarvis:ai", payload),
  getSystemInfo: () => ipcRenderer.invoke("jarvis:system"),
  launchApp: (appId) => ipcRenderer.invoke("jarvis:launch-app", appId),
  openExternal: (url) => ipcRenderer.invoke("jarvis:open-external", url),
  notify: (payload) => ipcRenderer.invoke("jarvis:notify", payload)
});