// Odrzucenie przez serwer z powodu niezgodnych modów. NeoForge pokazuje wtedy mylące „Incompatible client!
// Please use NeoForge X” (nawet przy tej samej wersji), a prawdziwa przyczyna jest tylko w logu gry:
//   Channel [whitenoise:sync] failed to connect: Channel of mod "WhiteNoise" failed to connect: This channel is
//   missing on the server side, but required on the client!
// Zbieramy takie wpisy i po rozłączeniu mówimy wprost, który mod (i który plik) blokuje wejście.
const path = require('path');
const fsp = require('fs/promises');
const modcheck = require('./modcheck');

const state = new Map(); // instanceId -> { server, channels: [], timer }

function reasonKind(text) {
  if (/missing on the server side/i.test(text)) return 'server-missing'; // mod tylko w grze
  if (/missing on the client side/i.test(text)) return 'client-missing'; // mod tylko na serwerze
  if (/version/i.test(text)) return 'version';
  return 'other';
}

/** Wołane dla każdej linii logu gry. onReport(report) – gdy rozłączenie z powodu modów jest pewne. */
function onLine(inst, line, onReport) {
  let s = state.get(inst.id);
  let m;
  if ((m = /Connecting to ([^,\s]+), ?(\d+)/.exec(line))) {
    state.set(inst.id, { server: m[2] && m[2] !== '25565' ? `${m[1]}:${m[2]}` : m[1], channels: [], timer: null });
    return;
  }
  if (!s) return;
  if ((m = /Channel \[([^\]]+)\] failed to connect:\s*(?:Channel of mod "([^"]+)" failed to connect:\s*)?(.*)$/.exec(line))) {
    const [, channel, modName, text] = m;
    if (!s.channels.some((c) => c.channel === channel)) s.channels.push({ channel, ns: channel.split(':')[0], modName: modName || channel.split(':')[0], text: text.trim(), kind: reasonKind(text) });
    return;
  }
  if (/Client disconnected with reason:.*(Incompatible client|mod|channel|NeoForge|Forge)/i.test(line) || (s.channels.length && /Client disconnected with reason/i.test(line))) {
    const reason = line.replace(/^.*Client disconnected with reason:\s*/, '').trim();
    state.delete(inst.id);
    build(inst, s, reason).then(onReport).catch(() => {});
  }
}

// plik moda w instancji dla danego id (także mody schowane w innym jarze – wtedy podajemy jar „rodzica”)
async function findFiles(inst, ids) {
  const dir = path.join(inst.dir, 'mods');
  const want = new Set(ids.map((x) => x.toLowerCase().replace(/-/g, '_')));
  const out = new Map();
  let files = [];
  try { files = (await fsp.readdir(dir)).filter((f) => f.endsWith('.jar')); } catch { return out; }
  for (const f of files) {
    const meta = await modcheck.readMeta(path.join(dir, f), inst.loader).catch(() => null);
    if (!meta) continue;
    for (const id of meta.ids) {
      const k = String(id).toLowerCase().replace(/-/g, '_');
      if (want.has(k) && (!out.has(k) || meta.id === id)) out.set(k, { file: f, inside: meta.id !== id ? meta.id : null });
    }
  }
  return out;
}

async function build(inst, s, reason) {
  const ids = s.channels.map((c) => c.ns);
  const files = ids.length ? await findFiles(inst, ids) : new Map();
  const items = s.channels.map((c) => {
    const f = files.get(c.ns.toLowerCase().replace(/-/g, '_'));
    return { ...c, file: f?.file || null, path: f?.file ? path.join(inst.dir, 'mods', f.file) : null, inside: f?.inside || null };
  });
  return { instanceId: inst.id, server: s.server, reason, items };
}

module.exports = { onLine };
