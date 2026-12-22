// Konto Just w JustMinecraft: logowanie tym samym kontem co JustMusic/JustTalk i status dla znajomych
// w JustTalk („Gra w Minecraft 1.21.4 · nazwa instancji”). Token zaszyfrowany przez system (safeStorage).
const { app, net, safeStorage } = require('electron');
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');
const PKG = require('../../package.json');

const SERVER = process.env.JL_JUST_SERVER || PKG.justminecraft?.justServer || 'https://justmusic-sync.justmusic-sync.workers.dev';
const file = () => path.join(app.getPath('userData'), 'just-account.json');
const LOADERS = { fabric: 'Fabric', quilt: 'Quilt', forge: 'Forge', neoforge: 'NeoForge' };

let acct = null; // { name, token, share }
const games = new Map(); // id -> inst
let timer = null;

function load() {
  try {
    const a = JSON.parse(fs.readFileSync(file(), 'utf8'));
    if (a.enc && safeStorage.isEncryptionAvailable()) a.token = safeStorage.decryptString(Buffer.from(a.token, 'base64'));
    acct = { share: true, ...a, enc: undefined };
  } catch { acct = null; }
}
function save() {
  if (!acct) { try { fs.unlinkSync(file()); } catch {} return; }
  const enc = safeStorage.isEncryptionAvailable();
  fs.writeFileSync(file(), JSON.stringify({ ...acct, token: enc ? safeStorage.encryptString(acct.token).toString('base64') : acct.token, enc }));
}

async function api(method, p, body, token = acct?.token) {
  const res = await net.fetch(SERVER + p, { method, headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: 'Bearer ' + token } : {}) }, body: body ? JSON.stringify(body) : undefined });
  let data = null;
  try { data = await res.json(); } catch {}
  if (res.status === 401 && token) { acct = null; save(); }
  if (!res.ok) throw new Error(data?.error || `Serwer: HTTP ${res.status}`);
  return data;
}

// to samo PBKDF2 co w JustMusic/JustTalk – jedno konto
const passKey = (name, password) => crypto.pbkdf2Sync(password, 'justmusic:' + name.trim().toLowerCase(), 200_000, 32, 'sha256').toString('hex');

async function signIn(mode, name, password) {
  if (String(password).length < 8) throw new Error('Hasło musi mieć co najmniej 8 znaków');
  const r = await api('POST', mode === 'register' ? '/v1/register' : '/v1/login', { name: name.trim(), key: passKey(name, password), device: `JustMinecraft · ${process.platform === 'win32' ? 'Windows' : 'Linux'}` }, null);
  acct = { name: r.name, token: r.token, share: true };
  save();
  if (games.size) push();
  return info();
}

async function signOut() {
  if (acct) await api('POST', '/v1/logout').catch(() => {});
  acct = null;
  save();
}

const info = () => (acct ? { name: acct.name, share: acct.share !== false } : null);
function setShare(v) { if (!acct) return; acct.share = !!v; save(); push(); }

async function push() {
  if (!acct) return;
  const last = [...games.values()].pop();
  const activity = acct.share !== false && last
    ? { type: 'game', game: 'Minecraft', version: [last.mc, LOADERS[last.loader]].filter(Boolean).join(' · '), detail: last.name || '' }
    : null;
  try { await api('PUT', '/v1/presence', { app: 'JustMinecraft', activity }); } catch {}
}

function gameStarted(inst) {
  games.set(inst.id, inst);
  push();
  clearInterval(timer);
  timer = setInterval(push, 60_000); // odświeżanie – serwer zapomina aktywność po 2,5 min ciszy
}
function gameStopped(id) {
  games.delete(id);
  if (!games.size) clearInterval(timer);
  push();
}

module.exports = { load, info, signIn, signOut, setShare, gameStarted, gameStopped };
