// Discord Rich Presence: „Gra w JustMinecraft” – instancja, wersja, świat / serwer, czas gry.
// Gdzie jest gracz, wiemy z JustHUD (most launchera, dokładnie) albo z logu gry (gdy JustHUD nie działa).
const discord = require('./discord');

// Aplikacja „JustMinecraft” w Discord Developer Portal (nazwa aplikacji = „Gra w …” na Discordzie)
const DEFAULT_APP_ID = '1573326537111904288'; // to samo co we wtyczce Discord w JustMusic
const LOGO = 'https://raw.githubusercontent.com/kusiakbartek771/JustMinecraft/main/assets/icon.png';
const SITE = 'https://github.com/kusiakbartek771/JustMinecraft/releases/latest';

let cfg = { enabled: true, appId: '', showWorld: true, showServer: true, showInstance: true, showSkin: true, button: true, inLauncher: false };
let lang = 'pl';
let account = null; // { name, uuid }
let version = '';
const games = new Map(); // instanceId -> { inst, startedAt, phase, server, world, dim, players, hudAt }
let timer = null;
let lastSent = '';
let lastSentAt = 0;

const T = (pl, en) => (lang === 'pl' ? pl : en);
const LOADERS = { fabric: 'Fabric', quilt: 'Quilt', forge: 'Forge', neoforge: 'NeoForge', vanilla: 'Vanilla' };

function appId() { return String(cfg.appId || DEFAULT_APP_ID || '').trim(); }
function active() { return !!(cfg.enabled && appId()); }

function configure(c, o = {}) {
  cfg = { ...cfg, ...(c || {}) };
  if (o.lang) lang = o.lang;
  if (o.version) version = o.version;
  if (active()) {
    discord.connect(appId()).catch(() => {});
    schedule(true);
  } else {
    discord.disconnect(true);
  }
}

function setAccount(a) { account = a ? { name: a.name || a.username || '', uuid: a.uuid || a.id || '' } : null; schedule(); }

function current() {
  let best = null;
  for (const g of games.values()) if (!best || g.startedAt > best.startedAt) best = g;
  return best;
}

function gameStarted(inst) {
  games.set(inst.id, { inst, startedAt: Date.now(), phase: 'starting', server: '', world: '', dim: '', players: 0, hudAt: 0 });
  schedule(true);
}

function gameStopped(id) {
  games.delete(id);
  schedule(true);
}

// Fallback, gdy w instancji nie ma JustHUD (np. vanilla w starszej wersji): typowe wpisy logu Minecrafta
function gameLog(id, line) {
  const g = games.get(id);
  if (!g || Date.now() - g.hudAt < 5000) return;
  let m;
  if ((m = /Connecting to ([^,\s]+), ?(\d+)/.exec(line))) {
    set(g, { phase: 'mp', server: m[2] && m[2] !== '25565' ? `${m[1]}:${m[2]}` : m[1], world: '', dim: '' });
  } else if (/Starting integrated minecraft server/.test(line)) {
    set(g, { phase: 'sp', server: '', world: '' });
  } else if ((m = /Saving chunks for level 'ServerLevel\[(.+?)\]'/.exec(line)) && g.phase === 'sp' && !g.world) {
    set(g, { world: m[1] });
  } else if (/Started serving on \d+/.test(line)) {
    set(g, { phase: 'lan' });
  } else if (/\bStopping server\b/.test(line) && (g.phase === 'sp' || g.phase === 'lan')) {
    set(g, { phase: 'menu', world: '', dim: '' });
  } else if (g.phase === 'starting' && /Sound engine started|OpenAL initialized|Created: \d+x\d+x\d+ minecraft:textures\/atlas\/blocks/.test(line)) {
    set(g, { phase: 'menu' });
  }
}

// Stan z JustHUD (zapytanie modu do mostu, co ~0,5 s). Dotyczy ostatnio uruchomionej gry.
function hud(raw) {
  const g = current();
  if (!g || !raw) return;
  let p;
  try { p = JSON.parse(raw); } catch { return; }
  if (!p || typeof p.w !== 'string') return;
  g.hudAt = Date.now();
  const s = (v) => (typeof v === 'string' ? v.slice(0, 100) : '');
  set(g, {
    phase: ['menu', 'sp', 'lan', 'mp'].includes(p.w) ? p.w : g.phase,
    server: p.w === 'mp' ? s(p.s) : '',
    world: p.w === 'sp' || p.w === 'lan' ? s(p.n) : '',
    dim: s(p.d),
    players: Number(p.pl) || 0,
  });
}

function set(g, patch) {
  let changed = false;
  for (const [k, v] of Object.entries(patch)) if (g[k] !== v) { g[k] = v; changed = true; }
  if (changed) schedule();
}

function dimName(d) {
  if (!d) return '';
  if (d === 'minecraft:overworld') return T('Świat zwykły', 'Overworld');
  if (d === 'minecraft:the_nether') return 'Nether';
  if (d === 'minecraft:the_end') return 'End';
  const id = d.split(':').pop().replace(/_/g, ' ');
  return id.charAt(0).toUpperCase() + id.slice(1);
}

const clip = (s, n = 128) => {
  s = String(s || '');
  if (s.length < 2) s = s.padEnd(2, ' ');
  return s.length > n ? s.slice(0, n - 1) + '…' : s;
};

function build() {
  const g = current();
  if (!g) {
    if (!cfg.inLauncher) return null;
    return {
      type: 0, details: T('W launcherze', 'In the launcher'),
      assets: { large_image: LOGO, large_text: clip(`JustMinecraft ${version}`) },
      ...(cfg.button ? { buttons: [{ label: T('Pobierz JustMinecraft', 'Get JustMinecraft'), url: SITE }] } : {}),
    };
  }
  const i = g.inst;
  let details;
  switch (g.phase) {
    case 'starting': details = T('Uruchamia grę…', 'Starting the game…'); break;
    case 'menu': details = T('W menu głównym', 'In the main menu'); break;
    case 'sp': details = cfg.showWorld && g.world ? T(`Świat: ${g.world}`, `World: ${g.world}`) : T('Gra jednoosobowa', 'Singleplayer'); break;
    case 'lan': details = cfg.showWorld && g.world ? T(`Świat w LAN: ${g.world}`, `LAN world: ${g.world}`) : T('Świat otwarty w sieci LAN', 'LAN world'); break;
    case 'mp': details = cfg.showServer && g.server ? T(`Na serwerze ${g.server}`, `On ${g.server}`) : T('Gra wieloosobowa', 'Multiplayer'); break;
    default: details = T('W grze', 'In game');
  }
  const ver = [i.mc ? `Minecraft ${i.mc}` : 'Minecraft', i.loader && i.loader !== 'vanilla' ? LOADERS[i.loader] || i.loader : null].filter(Boolean).join(' · ');
  const extra = [];
  if (g.phase !== 'menu' && g.phase !== 'starting' && g.dim) extra.push(dimName(g.dim));
  if (g.phase === 'mp' && g.players > 1) extra.push(T(`${g.players} graczy`, `${g.players} players`));
  const a = {
    type: 0,
    details: clip(details),
    state: clip(extra.length ? `${extra.join(' · ')} · ${ver}` : ver),
    timestamps: { start: g.startedAt },
    assets: { large_image: LOGO, large_text: clip(cfg.showInstance ? `${i.name} · JustMinecraft` : 'JustMinecraft') },
  };
  if (cfg.showSkin && account?.uuid) {
    a.assets.small_image = `https://mc-heads.net/avatar/${account.uuid.replace(/-/g, '')}/64`;
    a.assets.small_text = clip(account.name || 'Minecraft');
  }
  if (cfg.button) a.buttons = [{ label: T('Pobierz JustMinecraft', 'Get JustMinecraft'), url: SITE }];
  return a;
}

// Discord przyjmuje najwyżej 5 zmian na 20 s – zbieramy zmiany i wysyłamy co najmniej co 4 s
function schedule(soon = false) {
  if (!active()) return;
  clearTimeout(timer);
  const wait = Math.max(soon ? 300 : 1500, 4000 - (Date.now() - lastSentAt));
  timer = setTimeout(push, wait);
}

function push() {
  if (!active()) return;
  const a = build();
  const key = JSON.stringify(a);
  if (key === lastSent && discord.status().connected) return;
  lastSent = key;
  lastSentAt = Date.now();
  discord.setActivity(a).catch(() => { lastSent = ''; });
}

function status() {
  return { ...discord.status(), enabled: !!cfg.enabled, hasAppId: !!appId(), defaultAppId: !!DEFAULT_APP_ID };
}

function shutdown() {
  if (discord.status().connected) discord.setActivity(null).catch(() => {});
  setTimeout(() => discord.disconnect(true), 200);
}

// po ponownym połączeniu z Discordem wysyłamy aktualny stan od nowa
discord.setEmitter((evt, s) => { if (evt === 'status' && s.connected) { lastSent = ''; schedule(true); } });

module.exports = { configure, setAccount, gameStarted, gameStopped, gameLog, hud, status, shutdown };
