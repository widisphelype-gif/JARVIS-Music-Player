const { app, BrowserWindow, ipcMain, shell, Notification } = require("electron");
const path = require("node:path");
const { spawn } = require("node:child_process");
const si = require("systeminformation");

function createWindow() {
  const win = new BrowserWindow({
    width: 1480, height: 960, minWidth: 1020, minHeight: 700,
    backgroundColor: "#090812", title: "JARVIS Music Player",
    webPreferences: { preload: path.join(__dirname, "preload.js"), contextIsolation: true, nodeIntegration: false, sandbox: true }
  });
  win.loadFile("index.html");
}
app.whenReady().then(() => {
  createWindow();
  app.on("activate", () => { if (BrowserWindow.getAllWindows().length === 0) createWindow(); });
});
app.on("window-all-closed", () => { if (process.platform !== "darwin") app.quit(); });

ipcMain.handle("jarvis:ai", async (_event, payload) => {
  const { provider, apiKey, model, prompt, history = [], personality = "direto e prestativo" } = payload || {};
  const systemPrompt = "Você é JARVIS, um assistente de desktop. Responda em português brasileiro, de forma clara e direta. Personalidade: " + personality + ". Ajude com música, organização e uso do computador. Nunca diga que executou ações que não foram realmente executadas.";
  if (!apiKey || !prompt) throw new Error("Configure a chave da IA e escreva uma mensagem.");
  let url, headers = { "Content-Type": "application/json" }, body;
  if (provider === "gemini") {
    url = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model || "gemini-2.5-flash")}:generateContent?key=${encodeURIComponent(apiKey)}`;
    body = { systemInstruction: { parts: [{ text: systemPrompt }] }, contents: [...history.map(m => ({ role: m.role === "assistant" ? "model" : "user", parts: [{ text: m.content }] })), { role: "user", parts: [{ text: prompt }] }] };
  } else if (provider === "claude") {
    url = "https://api.anthropic.com/v1/messages";
    headers = { ...headers, "x-api-key": apiKey, "anthropic-version": "2023-06-01", "anthropic-dangerous-direct-browser-access": "true" };
    body = { model: model || "claude-sonnet-4-5", max_tokens: 1000, system: systemPrompt, messages: [...history.map(m => ({ role: m.role, content: m.content })), { role: "user", content: prompt }] };
  } else {
    url = "https://api.openai.com/v1/responses";
    headers.Authorization = `Bearer ${apiKey}`;
    body = { model: model || "gpt-4.1-mini", instructions: systemPrompt, input: [...history.map(m => ({ role: m.role, content: [{ type: "input_text", text: m.content }] })), { role: "user", content: [{ type: "input_text", text: prompt }] }] };
  }
  const response = await fetch(url, { method: "POST", headers, body: JSON.stringify(body) });
  const data = await response.json();
  if (!response.ok) throw new Error(data.error?.message || data.message || `Erro da IA: ${response.status}`);
  if (provider === "gemini") return data.candidates?.[0]?.content?.parts?.map(p => p.text || "").join("") || "A IA não retornou texto.";
  if (provider === "claude") return data.content?.map(p => p.text || "").join("") || "A IA não retornou texto.";
  return data.output?.flatMap(item => item.content || []).map(part => part.text || "").join("") || "A IA não retornou texto.";
});

ipcMain.handle("jarvis:system", async () => {
  const [load, mem, temp, graphics, osInfo] = await Promise.all([
    si.currentLoad(), si.mem(), si.cpuTemperature(), si.graphics(), si.osInfo()
  ]);
  return {
    cpu: Math.round(load.currentLoad || 0),
    ram: Math.round((mem.active / mem.total) * 100) || 0,
    ramUsed: Math.round(mem.active / 1024 / 1024 / 1024 * 10) / 10,
    ramTotal: Math.round(mem.total / 1024 / 1024 / 1024 * 10) / 10,
    temperature: Number.isFinite(temp.main) && temp.main > 0 ? Math.round(temp.main) : null,
    gpu: graphics.controllers?.slice(0, 2).map(g => ({ model: g.model, usage: Number.isFinite(g.utilizationGpu) ? Math.round(g.utilizationGpu) : null, temperature: Number.isFinite(g.temperatureGpu) ? Math.round(g.temperatureGpu) : null })) || [],
    platform: osInfo.distro || osInfo.platform
  };
});

ipcMain.handle("jarvis:launch-app", async (_event, appId) => {
  const apps = {
    notepad: { win: "notepad.exe", mac: "TextEdit", linux: "gedit" },
    calculator: { win: "calc.exe", mac: "Calculator", linux: "gnome-calculator" },
    explorer: { win: "explorer.exe", mac: "Finder", linux: "nautilus" },
    paint: { win: "mspaint.exe", mac: "Preview", linux: "pinta" },
    taskmanager: { win: "taskmgr.exe", mac: "Activity Monitor", linux: "gnome-system-monitor" }
  };
  const target = apps[appId]?.[process.platform === "win32" ? "win" : process.platform === "darwin" ? "mac" : "linux"];
  if (!target) throw new Error("Aplicativo não permitido.");
  if (process.platform === "darwin") return shell.openExternal("file:///System/Applications/" + encodeURIComponent(target) + ".app");
  const child = spawn(target, [], { detached: true, stdio: "ignore", shell: false });
  child.unref();
  return true;
});

ipcMain.handle("jarvis:open-external", async (_event, url) => {
  if (typeof url !== "string") return false;
  let parsed;
  try { parsed = new URL(url); } catch { throw new Error("Endereço inválido."); }
  if (!["https:", "http:"].includes(parsed.protocol)) throw new Error("Só é permitido abrir sites HTTP ou HTTPS.");
  return shell.openExternal(parsed.toString());
});
ipcMain.handle("jarvis:notify", (_event, { title, body }) => {
  if (!Notification.isSupported()) return false;
  new Notification({ title: String(title || "JARVIS").slice(0, 80), body: String(body || "").slice(0, 240) }).show();
  return true;
});