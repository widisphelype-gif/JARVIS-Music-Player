const { app, BrowserWindow, ipcMain, shell } = require("electron");
const path = require("node:path");

function createWindow() {
  const win = new BrowserWindow({
    width: 1440, height: 920, minWidth: 980, minHeight: 680,
    backgroundColor: "#090812",
    title: "JARVIS Music Player",
    webPreferences: {
      preload: path.join(__dirname, "preload.js"),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true
    }
  });
  win.loadFile("index.html");
}
app.whenReady().then(() => {
  createWindow();
  app.on("activate", () => { if (BrowserWindow.getAllWindows().length === 0) createWindow(); });
});
app.on("window-all-closed", () => { if (process.platform !== "darwin") app.quit(); });

ipcMain.handle("jarvis:ai", async (_event, payload) => {
  const { provider, apiKey, model, prompt, history = [] } = payload || {};
  if (!apiKey || !prompt) throw new Error("Configure a chave da IA e escreva uma mensagem.");
  let url, headers = { "Content-Type": "application/json" }, body;
  if (provider === "gemini") {
    url = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model || "gemini-2.5-flash")}:generateContent?key=${encodeURIComponent(apiKey)}`;
    body = { contents: [...history, { role: "user", parts: [{ text: prompt }] }] };
  } else if (provider === "claude") {
    url = "https://api.anthropic.com/v1/messages";
    headers = { ...headers, "x-api-key": apiKey, "anthropic-version": "2023-06-01", "anthropic-dangerous-direct-browser-access": "true" };
    body = { model: model || "claude-sonnet-4-5", max_tokens: 900, messages: [...history, { role: "user", content: prompt }] };
  } else {
    url = "https://api.openai.com/v1/responses";
    headers.Authorization = `Bearer ${apiKey}`;
    body = { model: model || "gpt-4.1-mini", input: prompt };
  }
  const response = await fetch(url, { method: "POST", headers, body: JSON.stringify(body) });
  const data = await response.json();
  if (!response.ok) throw new Error(data.error?.message || data.message || `Erro da IA: ${response.status}`);
  if (provider === "gemini") return data.candidates?.[0]?.content?.parts?.map(p => p.text || "").join("") || "A IA não retornou texto.";
  if (provider === "claude") return data.content?.map(p => p.text || "").join("") || "A IA não retornou texto.";
  return data.output?.flatMap(item => item.content || []).map(part => part.text || "").join("") || "A IA não retornou texto.";
});
ipcMain.handle("jarvis:open-external", (_event, url) => {
  if (typeof url === "string" && /^https:\/\//i.test(url)) return shell.openExternal(url);
  return false;
});