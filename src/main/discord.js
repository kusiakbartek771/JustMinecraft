// Minimalny klient Discord RPC (lokalne gniazdo IPC klienta Discord, bez zewnętrznych bibliotek).
// Tylko SET_ACTIVITY: status „Gra w JustMinecraft”. Ponawia połączenie, gdy Discord zostanie włączony później.
const net = require('net');
const path = require('path');
const fs = require('fs');

const OP = { HANDSHAKE: 0, FRAME: 1, CLOSE: 2, PING: 3, PONG: 4 };

let sock = null;
let clientId = null;
let ready = false;
let user = null;
let nonceN = 0;
const pending = new Map();
let reconnectTimer = null;
let lastActivity = null;
let lastError = '';
let connecting = null;
let retryDelay = 5000;
let emit = () => {};

function setEmitter(fn) { emit = fn; }

function candidatePaths() {
  if (process.platform === 'win32') return Array.from({ length: 10 }, (_, i) => `\\\\?\\pipe\\discord-ipc-${i}`);
  const bases = [process.env.XDG_RUNTIME_DIR, process.env.TMPDIR, process.env.TMP, process.env.TEMP, '/tmp'].filter(Boolean);
  const subs = ['', 'app/com.discordapp.Discord', 'app/com.discordapp.DiscordCanary', '.flatpak/dev.vencord.Vesktop/xdg-run', 'app/dev.vencord.Vesktop', 'snap.discord', 'snap.discord-canary'];
  const out = [];
  for (const b of bases) for (const s of subs) for (let i = 0; i < 10; i++) out.push(path.join(b, s, `discord-ipc-${i}`));
  return [...new Set(out)];
}

function encode(op, data) {
  const json = Buffer.from(JSON.stringify(data), 'utf8');
  const head = Buffer.alloc(8);
  head.writeInt32LE(op, 0);
  head.writeInt32LE(json.length, 4);
  return Buffer.concat([head, json]);
}

function tryConnect(p) {
  return new Promise((resolve) => {
    if (process.platform !== 'win32' && !fs.existsSync(p)) return resolve(null);
    const s = net.createConnection(p);
    let done = false;
    const fail = () => { if (done) return; done = true; clearTimeout(timer); s.destroy(); resolve(null); };
    const timer = setTimeout(fail, 1500);
    s.once('connect', () => { if (done) return; done = true; clearTimeout(timer); s.off('error', fail); resolve(s); });
    s.once('error', fail);
  });
}

function connect(id) {
  if (connecting && connecting.id === id) return connecting.promise;
  const promise = doConnect(id).finally(() => { if (connecting?.promise === promise) connecting = null; });
  connecting = { id, promise };
  return promise;
}

async function doConnect(id) {
  if (!id) throw new Error('Brak Application ID');
  if (sock && clientId === id && ready) return status();
  disconnect(false);
  clientId = id;
  lastError = '';
  let found = false;
  for (const p of candidatePaths()) {
    const s = await tryConnect(p);
    if (!s) continue;
    found = true;
    if (await attach(s, id)) break;
  }
  if (!sock || !ready) {
    sock = null;
    if (!found) lastError = 'Nie znaleziono Discorda';
    scheduleReconnect();
    emit('status', status());
    return status();
  }
  retryDelay = 5000;
  if (lastActivity) setActivity(lastActivity).catch(() => {});
  emit('status', status());
  return status();
}

function attach(s, id) {
  return new Promise((resolve) => {
    let settled = false;
    const settle = (ok) => { if (!settled) { settled = true; clearTimeout(timer); resolve(ok); } };
    sock = s;
    let buf = Buffer.alloc(0);
    s.on('data', (d) => {
      buf = Buffer.concat([buf, d]);
      while (buf.length >= 8) {
        const op = buf.readInt32LE(0);
        const len = buf.readInt32LE(4);
        if (buf.length < 8 + len) break;
        const body = buf.slice(8, 8 + len).toString('utf8');
        buf = buf.slice(8 + len);
        let msg = null;
        try { msg = JSON.parse(body); } catch {}
        if (sock === s) onMessage(op, msg);
        if (ready) settle(true);
      }
    });
    s.on('close', () => {
      if (!settled) { if (sock === s) sock = null; return settle(false); }
      if (sock !== s) return;
      ready = false;
      sock = null;
      for (const p of pending.values()) p.reject(new Error('Rozłączono z Discordem'));
      pending.clear();
      emit('status', status());
      scheduleReconnect();
    });
    s.on('error', () => {});
    const timer = setTimeout(() => { if (!settled) { lastError = 'Discord nie odpowiedział na czas'; s.destroy(); settle(false); } }, 20000);
    s.write(encode(OP.HANDSHAKE, { v: 1, client_id: id }));
  });
}

// ponawianie od 5 s coraz rzadziej (do 60 s) – Discord mógł zostać włączony po launcherze
function scheduleReconnect() {
  clearTimeout(reconnectTimer);
  if (!clientId) return;
  const delay = retryDelay;
  retryDelay = Math.min(retryDelay * 2, 60000);
  reconnectTimer = setTimeout(() => { if (!sock && clientId) connect(clientId).catch(() => {}); }, delay);
}

function onMessage(op, msg) {
  if (op === OP.PING) { sock?.write(encode(OP.PONG, msg)); return; }
  if (op === OP.CLOSE) {
    lastError = msg?.message || 'Discord zamknął połączenie';
    if (/client id/i.test(lastError)) lastError = 'Discord odrzucił Application ID';
    sock?.destroy();
    return;
  }
  if (!msg) return;
  if (msg.cmd === 'DISPATCH' && msg.evt === 'READY') { ready = true; user = msg.data?.user || null; return; }
  if (msg.nonce && pending.has(msg.nonce)) {
    const p = pending.get(msg.nonce);
    pending.delete(msg.nonce);
    if (msg.evt === 'ERROR') p.reject(new Error(msg.data?.message || 'Błąd Discorda'));
    else p.resolve(msg.data);
  }
}

function command(cmd, args = {}) {
  if (!sock || !ready) return Promise.reject(new Error('Brak połączenia z Discordem'));
  const nonce = `jmc-${Date.now()}-${++nonceN}`;
  return new Promise((resolve, reject) => {
    pending.set(nonce, { resolve, reject });
    sock.write(encode(OP.FRAME, { cmd, args, nonce }));
    setTimeout(() => { if (pending.has(nonce)) { pending.delete(nonce); reject(new Error('Przekroczono czas: ' + cmd)); } }, 10000);
  });
}

async function setActivity(activity) {
  lastActivity = activity;
  if (!ready) return false;
  await command('SET_ACTIVITY', { pid: process.pid, activity: activity || undefined });
  return true;
}

function disconnect(forget = true) {
  clearTimeout(reconnectTimer);
  if (forget) { clientId = null; lastActivity = null; retryDelay = 5000; }
  if (sock) { try { sock.destroy(); } catch {} }
  sock = null;
  ready = false;
}

function status() {
  return { connected: ready, error: ready ? '' : lastError, user: ready && user ? (user.global_name || user.username) : null };
}

module.exports = { setEmitter, connect, disconnect, setActivity, status };
