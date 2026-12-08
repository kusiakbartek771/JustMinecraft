// Eksport instancji (.mrpack dla Modrinth / każdego launchera, .zip z całą instancją) i kody udostępniania.
const fs = require('fs');
const fsp = require('fs/promises');
const path = require('path');
const crypto = require('crypto');
const zlib = require('zlib');
const net = require('./core/net');
const zip = require('./core/zip');
const { ZipWriter } = require('./core/zipwrite');
const content = require('./content');
const modrinth = require('./modrinth');
const curseforge = require('./curseforge');
const os = require('os');

const isBuiltin = (f) => /^justhud-/i.test(path.basename(f));
const MANIFEST = 'justminecraft-instance.json';

/** Dokładna wersja loadera instancji (z ustawień albo z zainstalowanej wersji gry). */
function loaderVersion(inst) {
  let v = inst.loaderVersion || '';
  const id = inst.versionId || '';
  if (!v) {
    const m = inst.loader === 'fabric' ? id.match(/fabric-loader-([^-]+)-/) : inst.loader === 'quilt' ? id.match(/quilt-loader-([^-]+)-/)
      : inst.loader === 'forge' ? id.match(/forge-([\d.]+)/) : inst.loader === 'neoforge' ? id.match(/neoforge-([\w.-]+)/) : null;
    v = m ? m[1] : '';
  }
  if (inst.loader === 'forge' && v.startsWith(`${inst.mc}-`)) v = v.slice(inst.mc.length + 1);
  return v || null;
}

async function hashFile(file) {
  const b = await fsp.readFile(file);
  return { sha1: crypto.createHash('sha1').update(b).digest('hex'), sha512: crypto.createHash('sha512').update(b).digest('hex'), size: b.length };
}

/** Pliki zawartości (mody, resource packi, shadery) z rozpoznaniem na Modrinth po SHA1. */
async function contentFiles(inst) {
  const out = [];
  for (const [type, dir] of [['mod', 'mods'], ['resourcepack', 'resourcepacks'], ['shader', 'shaderpacks']]) {
    let names = [];
    try { names = await fsp.readdir(path.join(inst.dir, dir)); } catch {}
    for (const n of names) {
      if (n.endsWith('.disabled') || isBuiltin(n)) continue;
      const full = path.join(inst.dir, dir, n);
      const st = await fsp.stat(full).catch(() => null);
      if (!st?.isFile() || !/\.(jar|zip)$/i.test(n)) continue;
      out.push({ type, rel: `${dir}/${n}`, full, ...(await hashFile(full)) });
    }
  }
  if (out.length) {
    try {
      const r = await net.json('https://api.modrinth.com/v2/version_files', {
        method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ hashes: out.map((f) => f.sha1), algorithm: 'sha1' }),
      });
      for (const f of out) {
        const v = r[f.sha1];
        const file = v?.files?.find((x) => x.hashes.sha1 === f.sha1);
        if (v && file) Object.assign(f, { versionId: v.id, projectId: v.project_id, url: file.url });
      }
    } catch { /* bez internetu – wszystko trafi do overrides */ }
  }
  return out;
}

const DEP_KEY = { fabric: 'fabric-loader', quilt: 'quilt-loader', forge: 'forge', neoforge: 'neoforge' };

/** .mrpack: mody z Modrinth jako linki, reszta (i konfiguracja) w overrides/. */
async function exportMrpack(inst, file, o = {}, ctx = {}) {
  ctx.onStatus?.('Rozpoznawanie modów na Modrinth…');
  const files = await contentFiles(inst);
  const deps = { minecraft: inst.mc };
  if (DEP_KEY[inst.loader]) {
    const lv = loaderVersion(inst);
    if (!lv) throw new Error('Nie znam wersji loadera – uruchom instancję raz, zanim ją wyeksportujesz.');
    deps[DEP_KEY[inst.loader]] = lv;
  }
  const index = {
    formatVersion: 1, game: 'minecraft', versionId: o.version || '1.0.0', name: o.name || inst.name,
    summary: o.summary || `Wyeksportowano z JustMinecraft`,
    files: files.filter((f) => f.url).map((f) => ({ path: f.rel, hashes: { sha1: f.sha1, sha512: f.sha512 }, env: { client: 'required', server: f.type === 'mod' ? 'optional' : 'unsupported' }, downloads: [f.url], fileSize: f.size })),
    dependencies: deps,
  };
  const z = await new ZipWriter(file).open();
  try {
    await z.add('modrinth.index.json', Buffer.from(JSON.stringify(index, null, 2)));
    for (const f of files.filter((x) => !x.url)) await z.addFile(`overrides/${f.rel}`, f.full);
    for (const d of ['config', 'defaultconfigs', 'kubejs', 'scripts', ...(o.saves ? ['saves'] : [])]) {
      const p = path.join(inst.dir, d);
      if (fs.existsSync(p)) await z.addDir(`overrides/${d}`, p, (rel) => !/session\.lock$/.test(rel));
    }
    if (o.options !== false && fs.existsSync(path.join(inst.dir, 'options.txt'))) await z.addFile('overrides/options.txt', path.join(inst.dir, 'options.txt'));
    await z.close();
  } catch (e) { await z.abort(); throw e; }
  return { linked: index.files.length, included: files.filter((f) => !f.url).length };
}

/** .zip z całą instancją (do kopii albo przeniesienia na inny komputer z JustMinecraft). */
async function exportZip(inst, file, parts = {}, ctx = {}) {
  const want = { mods: true, config: true, resourcepacks: true, shaderpacks: true, saves: false, options: true, ...parts };
  const z = await new ZipWriter(file).open();
  try {
    await z.add(MANIFEST, Buffer.from(JSON.stringify({ format: 1, name: inst.name, mc: inst.mc, loader: inst.loader, loaderVersion: loaderVersion(inst), icon: inst.icon || null, color: inst.color || null }, null, 2)));
    const dirs = [['mods', 'mods'], ['config', 'config'], ['config', 'defaultconfigs'], ['config', 'kubejs'], ['resourcepacks', 'resourcepacks'], ['shaderpacks', 'shaderpacks'], ['saves', 'saves']];
    for (const [k, d] of dirs) {
      if (!want[k]) continue;
      const p = path.join(inst.dir, d);
      if (fs.existsSync(p)) { ctx.onStatus?.(`Pakowanie: ${d}`); await z.addDir(d, p, (rel) => !/session\.lock$/.test(rel) && !isBuiltin(rel)); }
    }
    if (want.options) for (const f of ['options.txt', 'servers.dat']) if (fs.existsSync(path.join(inst.dir, f))) await z.addFile(f, path.join(inst.dir, f));
    await z.close();
  } catch (e) { await z.abort(); throw e; }
}

async function readZipManifest(file) {
  const t = await zip.readText(file, MANIFEST).catch(() => null);
  return t ? JSON.parse(t) : null;
}

async function applyZip(inst, file) {
  await zip.extract(file, inst.dir, (n) => (n === MANIFEST ? false : n));
}

// ---------------- kody udostępniania ----------------
// JUST1-<base64url(deflate(JSON))> – wersje z Modrinth + wersja gry i loadera.
// JUST2- – to samo plus pliki z CurseForge (id pliku, pobierane z publicznego CDN – znajomy nie potrzebuje klucza)
//          i opcjonalnie paczka plików lokalnych wysłana na tmpfiles.org (link ważny 60 min).
// Kod nie wymaga własnego serwera.
const PREFIX = 'JUST1-';
const PREFIX2 = 'JUST2-';
const TYPE_CH = { mod: 'm', resourcepack: 'r', shader: 's' };
const CH_TYPE = { m: 'mod', r: 'resourcepack', s: 'shader' };
const LOCAL_HOST = 'tmpfiles.org';
const LOCAL_TTL_MIN = 60;          // tmpfiles.org usuwa pliki po 60 minutach
const LOCAL_MAX = 100 * 1048576;   // i przyjmuje najwyżej 100 MB

/** Wysyła plik na tmpfiles.org (anonimowo, usuwany po 60 min). Zwraca bezpośredni adres do pobrania. */
async function uploadTemp(file, signal) {
  const buf = await fsp.readFile(file);
  if (buf.length > LOCAL_MAX) throw new Error(`Pliki lokalne mają ${(buf.length / 1048576).toFixed(0)} MB – ${LOCAL_HOST} przyjmuje najwyżej 100 MB. Użyj eksportu .mrpack.`);
  const form = new FormData();
  form.append('file', new Blob([buf], { type: 'application/zip' }), 'justminecraft-pliki.zip');
  const res = await fetch('https://tmpfiles.org/api/v1/upload', { method: 'POST', body: form, signal });
  let j = null;
  try { j = await res.json(); } catch {}
  const url = j?.data?.url;
  if (!res.ok || j?.status !== 'success' || !/^https?:\/\/tmpfiles\.org\/\S+/.test(url || '')) throw new Error(`Nie udało się wysłać plików lokalnych na ${LOCAL_HOST} (HTTP ${res.status}).`);
  // adres strony pliku – właściwy link (z tokenem) bierzemy z niej dopiero przy pobieraniu
  return url.replace(/^http:/, 'https:');
}

/** Bezpośredni adres pliku: strona tmpfiles.org zawiera link /dl/<token>/… ważny krótko, więc pobieramy go na bieżąco. */
async function directUrl(url) {
  if (!/^https:\/\/tmpfiles\.org\//.test(url)) return url;
  const res = await fetch(url, { redirect: 'follow' });
  if (res.status === 404) throw new Error('link do plików lokalnych wygasł – poproś znajomego o nowy kod');
  const html = await res.text();
  const m = html.match(/https:\/\/tmpfiles\.org\/dl\/[^"'<>\s]+/);
  if (!m) throw new Error('link do plików lokalnych wygasł albo jest niedostępny – poproś znajomego o nowy kod');
  return m[0];
}

/**
 * Tworzy kod. o.includeLocal – wyślij pliki spoza Modrinth i CurseForge (paczka .zip na 60 min).
 * Zwraca też listę plików lokalnych, żeby okno mogło zapytać o ich wysłanie.
 */
async function makeCode(inst, o = {}, ctx = {}) {
  ctx.onStatus?.('Rozpoznawanie modów na Modrinth…');
  const files = await contentFiles(inst);
  const pick = (type) => files.filter((f) => f.type === type && f.versionId).map((f) => f.versionId);
  const data = { n: inst.name, m: inst.mc, l: inst.loader, v: loaderVersion(inst), p: pick('mod'), r: pick('resourcepack'), s: pick('shader') };

  // pozostałe: najpierw CurseForge (po odcisku pliku), reszta to pliki lokalne
  let rest = files.filter((f) => !f.versionId);
  const cfList = [];
  let cfError = null;
  if (rest.length && curseforge.hasKey()) {
    ctx.onStatus?.('Rozpoznawanie modów na CurseForge…');
    try {
      for (const f of rest) f.fp = curseforge.fingerprint(await fsp.readFile(f.full));
      const found = await curseforge.matchFiles(rest.map((f) => f.fp));
      for (const f of rest) {
        const m = found.get(f.fp);
        // pliki, których autor nie pozwala pobierać poza stroną CurseForge, traktujemy jak lokalne
        if (m && m.downloadable) { cfList.push([TYPE_CH[f.type], m.fileId, m.fileName, m.modId]); f.cf = true; }
      }
      rest = rest.filter((f) => !f.cf);
    } catch (e) { cfError = e.message; }
  }
  if (cfList.length) data.c = cfList;

  const local = rest.map((f) => ({ rel: f.rel, name: path.basename(f.rel), size: f.size }));
  let uploaded = false;
  if (o.includeLocal && rest.length) {
    ctx.onStatus?.(`Pakowanie plików lokalnych (${rest.length})…`);
    const tmp = path.join(os.tmpdir(), `justminecraft-share-${crypto.randomBytes(6).toString('hex')}.zip`);
    try {
      const z = await new ZipWriter(tmp).open();
      try { for (const f of rest) await z.addFile(f.rel, f.full); await z.close(); } catch (e) { await z.abort(); throw e; }
      const h = await hashFile(tmp);
      ctx.onStatus?.(`Wysyłanie plików lokalnych (${(h.size / 1048576).toFixed(1)} MB)…`);
      const url = await uploadTemp(tmp, ctx.signal);
      data.x = { u: url, h: h.sha1, z: h.size, k: rest.length, e: Date.now() + LOCAL_TTL_MIN * 60e3 };
      uploaded = true;
    } finally { await fsp.rm(tmp, { force: true }).catch(() => {}); }
  }

  const prefix = data.c || data.x ? PREFIX2 : PREFIX;
  const code = prefix + zlib.deflateRawSync(Buffer.from(JSON.stringify(data)), { level: 9 }).toString('base64url');
  return {
    code, mods: data.p.length, resourcepacks: data.r.length, shaders: data.s.length, curseforge: cfList.length,
    local, localIncluded: uploaded, localExpires: data.x?.e || null, localHost: LOCAL_HOST, localTtlMin: LOCAL_TTL_MIN, localMax: LOCAL_MAX, cfKey: curseforge.hasKey(), cfError,
    skipped: uploaded ? [] : local.map((f) => f.name),
  };
}

function readCode(code) {
  code = String(code || '').trim().replace(/\s+/g, '');
  const prefix = [PREFIX, PREFIX2].find((p) => code.startsWith(p));
  if (!prefix) {
    if (/^JUST\d+-/.test(code)) throw new Error('Ten kod jest z nowszej wersji JustMinecraft – zaktualizuj launcher.');
    throw new Error('To nie jest kod JustMinecraft (powinien zaczynać się od „JUST1-” albo „JUST2-”).');
  }
  let d;
  try { d = JSON.parse(zlib.inflateRawSync(Buffer.from(code.slice(prefix.length), 'base64url')).toString('utf8')); } catch { throw new Error('Kod jest uszkodzony albo niepełny – skopiuj go jeszcze raz w całości.'); }
  if (!d.m || !d.l) throw new Error('Kod nie zawiera wersji gry.');
  const cfFiles = (d.c || []).map(([t, fileId, fileName, modId]) => ({ type: CH_TYPE[t] || 'mod', fileId: String(fileId), fileName: String(fileName), modId: modId ? String(modId) : null }))
    .filter((f) => /^\d+$/.test(f.fileId) && f.fileName && !/[\\/]/.test(f.fileName));
  const local = d.x && /^https:\/\//.test(d.x.u) ? { url: d.x.u, sha1: d.x.h, size: d.x.z || 0, count: d.x.k || 0, expires: d.x.e || null } : null;
  return {
    name: d.n || 'Paczka znajomego', mc: d.m, loader: d.l, loaderVersion: d.v || null,
    mods: d.p || [], resourcepacks: d.r || [], shaders: d.s || [], curseforge: cfFiles, local,
    localExpired: !!(local?.expires && local.expires < Date.now()),
  };
}

/** Instaluje zawartość z kodu do (nowej) instancji – dokładnie te wersje, bez dobierania zależności. */
async function applyCode(inst, data, ctx = {}) {
  const all = [...data.mods.map((v) => ['mod', v]), ...data.resourcepacks.map((v) => ['resourcepack', v]), ...data.shaders.map((v) => ['shader', v])];
  const cfFiles = data.curseforge || [];
  const total = all.length + cfFiles.length + (data.local ? 1 : 0);
  const failed = [];
  let i = 0;
  for (const [type, versionId] of all) {
    ctx.onProgress?.({ done: i++, total });
    try {
      const v = await net.json(`https://api.modrinth.com/v2/version/${versionId}`);
      await modrinth.install({ inst, projectId: v.project_id, versionId, type, deps: false, onStatus: ctx.onStatus, signal: ctx.signal });
    } catch (e) { failed.push(`${versionId}: ${e.message}`); }
  }
  // CurseForge – publiczny CDN, bez klucza API
  for (const f of cfFiles) {
    ctx.onProgress?.({ done: i++, total });
    try {
      ctx.onStatus?.(`Pobieranie: ${f.fileName}`);
      const dir = content.dirFor(inst, f.type);
      await fsp.mkdir(dir, { recursive: true });
      const target = path.join(dir, f.fileName);
      await net.download({ url: curseforge.cdnUrl(f.fileId, f.fileName), file: target, signal: ctx.signal });
      await content.remember(inst, path.relative(inst.dir, target), { source: 'curseforge', projectId: f.modId, versionId: f.fileId, title: f.fileName.replace(/\.(jar|zip)$/i, ''), type: f.type });
    } catch (e) { failed.push(`${f.fileName}: ${e.message}`); }
  }
  // pliki lokalne (paczka .zip z linku, sprawdzana sumą SHA1)
  if (data.local) {
    ctx.onProgress?.({ done: i++, total });
    const tmp = path.join(os.tmpdir(), `justminecraft-local-${crypto.randomBytes(6).toString('hex')}.zip`);
    try {
      if (data.localExpired) throw new Error('link do plików lokalnych wygasł – poproś znajomego o nowy kod');
      ctx.onStatus?.(`Pobieranie plików lokalnych (${data.local.count})`);
      await net.download({ url: await directUrl(data.local.url), file: tmp, sha1: data.local.sha1, size: data.local.size || undefined, signal: ctx.signal });
      // tylko mody, resource packi i shadery – nic poza tymi folderami
      await zip.extract(tmp, inst.dir, (n) => (/^(mods|resourcepacks|shaderpacks)\/[^/]+\.(jar|zip)$/i.test(n) ? n : false));
    } catch (e) {
      failed.push(`Pliki lokalne (${data.local.count}): ${e.message}`);
    } finally { await fsp.rm(tmp, { force: true }).catch(() => {}); }
  }
  return { installed: total - failed.length, failed };
}

module.exports = { exportMrpack, exportZip, readZipManifest, applyZip, makeCode, readCode, applyCode, loaderVersion, MANIFEST };
