const { contextBridge, ipcRenderer } = require("electron");
contextBridge.exposeInMainWorld("jarvisDesktop", {
  askAI: (payload) => ipcRenderer.invoke("jarvis:ai", payload),
  openExternal: (url) => ipcRenderer.invoke("jarvis:open-external", url)
});