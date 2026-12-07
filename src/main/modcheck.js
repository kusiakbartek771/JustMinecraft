// Sprawdzanie modów przed startem gry: brakujące zależności, mody na inny loader albo inną wersję gry,
// duplikaty i znane niezgodne pary. Wynik to lista problemów z propozycją naprawy.
const fsp = require('fs/promises');
const path = require('path');
const zip = require('./core/zip');
const modrinth = require('./modrinth');
const content = require('./content');
const net = require('./core/net');

// id, które zapewnia sam loader / gra
const BUILTIN = new Set(['minecraft', 'java', 'fabricloader', 'fabric-loader', 'quilt_loader', 'quilt_base', 'forge', 'neoforge', 'javafml', 'lowcodefml', 'mixinextras', 'fml']);

// znane pary, które się wykluczają: [a, b, opis] – a zostaje, b wyłączamy
const INCOMPATIBLE = [
  ['sodium', 'embeddium', 'Sodium i Embeddium robią to samo – zostaw jeden.'],
  ['sodium', 'rubidium', 'Sodium i Rubidium robią to samo – zostaw jeden.'],
  ['embeddium', 'rubidium', 'Embeddium i Rubidium robią to samo – zostaw jeden.'],
  ['iris', 'oculus', 'Iris i Oculus robią to samo – zostaw jeden.'],
  ['sodium', 'optifine', 'OptiFine nie działa z Sodium – zostaw Sodium (z Iris do shaderów).'],
  ['iris', 'optifine', 'OptiFine nie działa z Iris – zostaw Iris.'],
  ['embeddium', 'optifine', 'OptiFine nie działa z Embeddium.'],
  ['modernfix', 'smoothboot', 'ModernFix zawiera już przyspieszenie startu ze Smooth Boot.'],
  ['lithium', 'canary', 'Lithium i Canary robią to samo – zostaw jeden.'],
  ['starlight', 'phosphor', 'Starlight i Phosphor robią to samo – zostaw jeden.'],
];

// ---------- wersje ----------
const parts = (v) => String(v).replace(/[-+].*$/, '').split('.').map((x) => parseInt(x, 10) || 0);
function cmp(a, b) {
  const A = parts(a), B = parts(b);
  for (let i = 0; i < Math.max(A.length, B.length, 3); i++) { const d = (A[i] || 0) - (B[i] || 0); if (d) return d; }
  return 0;
}

/** Zakres w stylu Fabric (">=1.20 <1.21", "~1.20.1", "1.20.x", "*", tablica = LUB). null = nie umiem ocenić. */
function fabricMatches(range, v) {
  if (range == null) return null;
  if (Array.isArray(range)) { const r = range.map((x) => fabricMatches(x, v)); return r.includes(true) ? true : r.includes(null) ? null : false; }
  range = String(range).trim();
  if (!range || range === '*') return true;
  if (range.includes('||')) return fabricMatches(range.split('||'), v);
  let ok = true;
  for (const tok of range.split(/\s+/)) {
    const m = tok.match(/^(>=|<=|>|<|=|~|\^)?\s*([0-9][0-9a-zA-Z.\-+]*?)(?:\.x|\.\*)?$/);
    if (!m) return null;
    const op = m[1] || (/\.(x|\*)$/.test(tok) ? 'x' : '='), ver = m[2];
    if (/[a-zA-Z]/.test(ver.replace(/[-+].*$/, ''))) return null; // snapshoty itp.
    const c = cmp(v, ver);
    if (op === '>=') ok = ok && c >= 0;
    else if (op === '<=') ok = ok && c <= 0;
    else if (op === '>') ok = ok && c > 0;
    else if (op === '<') ok = ok && c < 0;
    else if (op === '~' || op === 'x') { const p = parts(ver); const n = op === 'x' ? p.length : Math.max(2, p.length - 1); ok = ok && c >= 0 && parts(v).slice(0, n).join('.') === p.slice(0, n).join('.'); }
    else if (op === '^') ok = ok && c >= 0 && parts(v)[0] === parts(ver)[0];
    else ok = ok && c === 0;
  }
  return ok;
}

/** Zakres Mavena (Forge): "[1.20,1.21)", "[1.20.1]", "1.20.1". */
function mavenMatches(range, v) {
  if (!range) return null;
  range = String(range).trim();
  if (range === '*' || range === '') return true;
  return range.split(/(?<=[\])]),/).some((r) => {
    r = r.trim();
    const m = r.match(/^([[(])\s*([^,\])]*)\s*(?:,\s*([^\])]*))?\s*([\])])$/);
    if (!m) return cmp(v, r) >= 0;
    const [, lo, a, b, hi] = m;
    if (b === undefined) return cmp(v, a) === 0;
    if (a && (lo === '[' ? cmp(v, a) < 0 : cmp(v, a) <= 0)) return false;
    if (b && (hi === ']' ? cmp(v, b) > 0 : cmp(v, b) >= 0)) return false;
    return true;
  });
}

/** Czy zakres Mavena obejmuje jakąkolwiek wersję z tej samej linii co v (1.21.1 → 1.21, 1.21.0…1.21.30)? */
function sameLine(range, v) {
  const exact = mavenMatches(range, v);
  if (exact !== false) return exact;
  const [a, b] = parts(v);
  const line = `${a}.${b}`;
  for (const c of [line, ...Array.from({ length: 31 }, (_, i) => `${line}.${i}`)]) if (mavenMatches(range, c)) return true;
  return false;
}

// ---------- metadane ----------
// wartość klucza w bloku TOML (bez komentarza na końcu linii, z cudzysłowami albo bez)
function tomlVal(block, k) {
  const m = block.match(new RegExp(`^\\s*${k}\\s*=\\s*(?:"([^"]*)"|'([^']*)'|([^#\\n]*))`, 'm'));
  if (!m) return undefined;
  return (m[1] ?? m[2] ?? m[3] ?? '').trim();
}

// bloki [[nazwa]] (także z komentarzem po nawiasie: „[[mods]] #mandatory”)
function tomlBlocks(toml, header) {
  const re = new RegExp(`^\\s*\\[\\[\\s*${header.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}\\s*\\]\\]\\s*(?:#.*)?$`, 'gm');
  const starts = [];
  let m;
  while ((m = re.exec(toml))) starts.push(m.index + m[0].length);
  return starts.map((st) => {
    const rest = toml.slice(st);
    const next = rest.search(/^\s*\[/m);
    return next < 0 ? rest : rest.slice(0, next);
  });
}

function tomlMods(toml) {
  return tomlBlocks(toml, 'mods').map((b) => tomlVal(b, 'modId')).filter(Boolean);
}

function tomlDeps(toml, modId) {
  const out = [];
  for (const b of tomlBlocks(toml, `dependencies.${modId}`)) {
    const id = tomlVal(b, 'modId');
    if (!id) continue;
    const type = (tomlVal(b, 'type') || '').toLowerCase();
    const mandatory = type ? type === 'required' : tomlVal(b, 'mandatory') === 'true';
    const side = (tomlVal(b, 'side') || 'BOTH').toUpperCase();
    out.push({ id, range: tomlVal(b, 'versionRange'), required: mandatory && side !== 'SERVER' });
  }
  return out;
}

const parseJson = (buf) => JSON.parse(buf.toString('utf8').replace(/^﻿/, '').replace(/[\u0000-\u001f]+/g, ' '));

// Pliki opisu, które czyta dany loader. Mody „na wszystko” (Fabric + Forge + NeoForge w jednym jarze) mają
// kilka opisów – liczy się tylko ten, który wczyta loader instancji (inaczej np. NeoForge „wymaga Fabric API”).
const META_FILES = {
  fabric: ['fabric.mod.json'],
  quilt: ['quilt.mod.json', 'fabric.mod.json'],
  forge: ['META-INF/mods.toml'],
  neoforge: ['META-INF/neoforge.mods.toml', 'META-INF/mods.toml'],
};
const ALL_META = ['fabric.mod.json', 'quilt.mod.json', 'META-INF/mods.toml', 'META-INF/neoforge.mods.toml'];

function readFabric(meta, buf) {
  const j = parseJson(buf);
  meta.id = j.id; meta.version = j.version; meta.ids.add(j.id);
  for (const p of j.provides || []) meta.ids.add(typeof p === 'string' ? p : p.id);
  for (const [id, r] of Object.entries(j.depends || {})) {
    if (id === 'minecraft') { meta.mc = r; meta.mcKind = 'fabric'; continue; }
    meta.deps.push({ id, range: r, required: true });
  }
  for (const [id, r] of Object.entries(j.breaks || {})) meta.breaks.push({ id, range: r });
}

function readQuilt(meta, buf) {
  const q = parseJson(buf).quilt_loader || {};
  meta.id = q.id; meta.version = q.version; meta.ids.add(q.id);
  for (const p of q.provides || []) meta.ids.add(typeof p === 'string' ? p : p.id);
  for (const d of q.depends || []) {
    const id = typeof d === 'string' ? d : d.id;
    if (id === 'minecraft') { meta.mc = typeof d === 'string' ? '*' : d.versions; meta.mcKind = 'fabric'; continue; }
    if (!(typeof d === 'object' && d.optional)) meta.deps.push({ id, range: d.versions, required: true });
  }
}

function readToml(meta, text) {
  for (const id of tomlMods(text)) {
    meta.id = meta.id || id; meta.ids.add(id);
    for (const d of tomlDeps(text, id)) {
      if (d.id === 'minecraft') { if (!meta.mc) { meta.mc = d.range; meta.mcKind = 'maven'; } continue; }
      meta.deps.push(d);
    }
  }
}

const LOADER_OF = { 'fabric.mod.json': 'fabric', 'quilt.mod.json': 'quilt', 'META-INF/mods.toml': 'forge', 'META-INF/neoforge.mods.toml': 'neoforge' };

/** Opis moda z punktu widzenia loadera `loader` (connector = mody Fabric na NeoForge/Forge przez Sinytra Connector). */
async function readMeta(file, loader = null, connector = false) {
  let m;
  try { m = await zip.read(file, (n) => ALL_META.includes(n) || /^META-INF\/jars(in-?jar)?\/.+\.jar$/i.test(n) || /^META-INF\/jarjar\/.+\.jar$/i.test(n)); } catch { return null; }
  const meta = { ids: new Set(), deps: [], breaks: [], loaders: new Set(), mc: null, mcKind: null, id: null, version: null };
  for (const n of ALL_META) if (m.has(n)) meta.loaders.add(LOADER_OF[n]);
  // który opis czyta loader instancji
  let use = (META_FILES[loader] || ALL_META).find((n) => m.has(n));
  if (!use && connector && (loader === 'neoforge' || loader === 'forge')) use = ['fabric.mod.json'].find((n) => m.has(n));
  if (!use && !loader) use = ALL_META.find((n) => m.has(n));
  try {
    if (use === 'fabric.mod.json') readFabric(meta, m.get(use));
    else if (use === 'quilt.mod.json') readQuilt(meta, m.get(use));
    else if (use) readToml(meta, m.get(use).toString('utf8'));
  } catch {}
  // id z pozostałych opisów też się liczą jako „dostarczane” (np. ten sam mod w wersji na inny loader)
  for (const n of ALL_META) {
    if (n === use || !m.has(n)) continue;
    try {
      if (n === 'fabric.mod.json') meta.ids.add(parseJson(m.get(n)).id);
      else if (n === 'quilt.mod.json') meta.ids.add(parseJson(m.get(n)).quilt_loader?.id);
      else for (const id of tomlMods(m.get(n).toString('utf8'))) meta.ids.add(id);
    } catch {}
  }
  // zagnieżdżone jary (biblioteki dołączone do moda) też dostarczają id
  for (const [name, buf] of m) {
    if (!name.endsWith('.jar')) continue;
    try {
      const inner = await zip.read(buf, ALL_META);
      const f = inner.get('fabric.mod.json');
      if (f) { const j = parseJson(f); meta.ids.add(j.id); for (const p of j.provides || []) meta.ids.add(typeof p === 'string' ? p : p.id); }
      const q = inner.get('quilt.mod.json');
      if (q) meta.ids.add(parseJson(q).quilt_loader?.id);
      for (const tn of ['META-INF/mods.toml', 'META-INF/neoforge.mods.toml']) {
        const tt = inner.get(tn)?.toString('utf8');
        if (tt) for (const id of tomlMods(tt)) meta.ids.add(id);
      }
    } catch {}
    meta.ids.add(path.basename(name).replace(/-\d.*$/, '').toLowerCase());
  }
  meta.ids.delete(undefined);
  meta.ids.delete(null);
  return meta;
}

function loaderOk(meta, loader, mc, connector = false) {
  if (!meta.loaders.size) return true;
  if (connector && (loader === 'neoforge' || loader === 'forge') && meta.loaders.has('fabric')) return true;
  if (loader === 'fabric') return meta.loaders.has('fabric');
  if (loader === 'quilt') return meta.loaders.has('fabric') || meta.loaders.has('quilt');
  if (loader === 'forge') return meta.loaders.has('forge');
  if (loader === 'neoforge') return meta.loaders.has('neoforge') || (meta.loaders.has('forge') && cmp(mc, '1.20.2') < 0);
  return true;
}

const LOADER_NAME = { fabric: 'Fabric', quilt: 'Quilt', forge: 'Forge', neoforge: 'NeoForge' };

/** Klucz ostrzeżenia – zmienia się razem z plikiem (aktualizacja moda = sprawdzamy od nowa). */
const problemKey = (p) => `${p.kind}|${p.file || ''}|${p.dep || ''}`;

/** Sprawdza mody instancji. Zwraca { problems: [{ kind, text, file?, fix? }] }. */
async function check(inst) {
  const problems = [];
  if (!inst.loader || inst.loader === 'vanilla') return { problems };
  const dir = path.join(inst.dir, 'mods');
  let files = [];
  try { files = (await fsp.readdir(dir)).filter((f) => f.toLowerCase().endsWith('.jar')); } catch { return { problems }; }
  const mods = [];
  for (const f of files) {
    const full = path.join(dir, f);
    const meta = await readMeta(full, inst.loader);
    if (!meta) { problems.push({ kind: 'broken', file: f, text: `${f} jest uszkodzony (to nie jest poprawny plik .jar).`, fix: { action: 'disable', file: f } }); continue; }
    const st = await fsp.stat(full).catch(() => ({ mtimeMs: 0 }));
    mods.push({ file: f, meta, mtime: st.mtimeMs });
  }
  // Sinytra Connector: mody Fabric działają też na NeoForge/Forge – czytamy wtedy ich opis Fabric
  const connector = (inst.loader === 'neoforge' || inst.loader === 'forge') && mods.some((m) => m.meta.ids.has('connector'));
  if (connector) {
    for (const m of mods) if (!m.meta.id && m.meta.loaders.has('fabric')) m.meta = (await readMeta(path.join(dir, m.file), inst.loader, true)) || m.meta;
  }
  // id porównujemy bez różnicy między „-” a „_” (Fabric: fabric-api, NeoForge/Forgified: fabric_api)
  const norm = (id) => String(id || '').toLowerCase().replace(/-/g, '_');
  const provided = new Set([...BUILTIN].map(norm));
  for (const m of mods) for (const id of m.meta.ids) provided.add(norm(id));
  if (connector) for (const id of ['fabricloader', 'fabric_loader', 'connector']) provided.add(id);
  const has = (id) => provided.has(norm(id));
  const hasFabricApi = has('fabric-api') || has('fabric');
  const byId = new Map();
  for (const m of mods) if (m.meta.id) byId.set(m.meta.id, [...(byId.get(m.meta.id) || []), m]);

  // duplikaty
  for (const [id, list] of byId) {
    if (list.length < 2) continue;
    const keep = list.slice().sort((a, b) => b.mtime - a.mtime)[0];
    for (const m of list) if (m !== keep) problems.push({ kind: 'duplicate', file: m.file, text: `Mod „${id}” jest zainstalowany dwa razy (${list.map((x) => x.file).join(', ')}).`, fix: { action: 'disable', file: m.file } });
  }
  for (const m of mods) {
    const name = m.meta.id || m.file;
    // loader
    if (!loaderOk(m.meta, inst.loader, inst.mc, connector)) {
      problems.push({ kind: 'loader', file: m.file, text: `${name} jest dla ${[...m.meta.loaders].map((l) => LOADER_NAME[l] || l).join('/')}, a ta instancja używa ${LOADER_NAME[inst.loader]}.`, fix: { action: 'disable', file: m.file } });
      continue;
    }
    // wersja gry
    // Forge/NeoForge w praktyce wczytują mody z tej samej linii wersji (np. Iris „[1.21,1.21.1)” działa na 1.21.1),
    // więc zgłaszamy tylko mody dla zupełnie innej wersji (np. 1.20 na 1.21.1). Fabric sprawdza dokładnie.
    const okMc = m.meta.mcKind === 'fabric' ? fabricMatches(m.meta.mc, inst.mc) : m.meta.mcKind === 'maven' ? sameLine(m.meta.mc, inst.mc) : null;
    if (okMc === false) problems.push({ kind: 'version', file: m.file, text: `${name} jest dla Minecrafta ${String(m.meta.mc)}, a instancja ma ${inst.mc}.`, fix: { action: 'update', file: m.file, id: m.meta.id } });
    // zależności
    for (const d of m.meta.deps) {
      if (!d.required || has(d.id)) continue;
      if (hasFabricApi && /^fabric([-_]|$)/.test(d.id)) continue;
      if (/^fabric([-_]|$)/.test(d.id) && !hasFabricApi) { problems.push({ kind: 'missing', file: m.file, dep: 'fabric-api', text: `${name} wymaga Fabric API.`, fix: { action: 'install', id: 'fabric-api' } }); continue; }
      problems.push({ kind: 'missing', file: m.file, dep: d.id, text: `${name} wymaga moda „${d.id}”, którego brakuje.`, fix: { action: 'install', id: d.id } });
    }
    for (const b of m.meta.breaks) {
      const other = byId.get(b.id)?.[0];
      if (!other) continue;
      // „breaks” zwykle dotyczy tylko starych wersji – sprawdzamy zakres
      if (fabricMatches(b.range, other.meta.version || '0') !== true) continue;
      problems.push({ kind: 'conflict', file: other.file, text: `${name} nie działa z tą wersją „${b.id}” (${other.meta.version}) – zaktualizuj ją albo wyłącz.`, fix: { action: 'update', file: other.file, id: b.id } });
    }
  }
  // znane niezgodne pary
  for (const [a, b, why] of INCOMPATIBLE) {
    if (byId.has(a) && byId.has(b)) problems.push({ kind: 'conflict', file: byId.get(b)[0].file, text: why, fix: { action: 'disable', file: byId.get(b)[0].file } });
  }
  // jedna propozycja instalacji na zależność
  const seen = new Set();
  // ostrzeżenia, przy których gra i tak działała („Graj mimo to” bez awarii) – nie pokazujemy ich ponownie
  const ok = new Set(inst.modcheckOk || []);
  return {
    problems: problems.filter((p) => {
      p.key = problemKey(p);
      if (ok.has(p.key)) return false;
      const k = p.fix?.action === 'install' ? `install:${p.fix.id}` : `${p.kind}:${p.file}:${p.text}`;
      if (seen.has(k)) return false;
      seen.add(k);
      return true;
    }),
  };
}

/** Naprawia, co się da: wyłącza złe pliki, doinstalowuje brakujące zależności z Modrinth, aktualizuje mody do wersji gry. */
async function fix(inst, problems, ctx = {}) {
  const done = [], failed = [];
  const dir = path.join(inst.dir, 'mods');
  for (const p of problems) {
    const f = p.fix;
    if (!f) continue;
    try {
      if (f.action === 'disable') {
        await fsp.rename(path.join(dir, f.file), path.join(dir, `${f.file}.disabled`));
        done.push(`Wyłączono ${f.file}`);
      } else if (f.action === 'install') {
        ctx.onStatus?.(`Instalacja zależności: ${f.id}`);
        await modrinth.install({ inst, projectId: f.id, type: 'mod', deps: true, signal: ctx.signal });
        done.push(`Zainstalowano ${f.id}`);
      } else if (f.action === 'update') {
        // wersja z Modrinth dla tej wersji gry: projekt z indeksu, rozpoznany po SHA1 albo po id moda
        const idx = await content.loadIndex(inst).catch(() => ({ files: {} }));
        let pid = idx.files[`mods/${f.file}`]?.projectId;
        if (!pid) {
          try {
            const sha1 = await net.sha1File(path.join(dir, f.file));
            pid = (await net.json(`https://api.modrinth.com/v2/version_file/${sha1}?algorithm=sha1`))?.project_id;
          } catch {}
        }
        const ids = [pid, f.id].filter(Boolean);
        let ok = false;
        for (const id of ids) {
          try {
            await modrinth.install({ inst, projectId: id, type: 'mod', deps: true, signal: ctx.signal });
            await fsp.rename(path.join(dir, f.file), path.join(dir, `${f.file}.disabled`)).catch(() => {});
            ok = true; break;
          } catch {}
        }
        if (!ok) { await fsp.rename(path.join(dir, f.file), path.join(dir, `${f.file}.disabled`)); done.push(`Wyłączono ${f.file} (brak wersji dla ${inst.mc})`); }
        else done.push(`Zaktualizowano ${f.id}`);
      }
    } catch (e) { failed.push(`${f.id || f.file}: ${e.message}`); }
  }
  return { done, failed };
}

module.exports = { check, fix, readMeta, fabricMatches, mavenMatches };
