// Bezpieczny zapis JSON-a: najpierw .tmp, potem podmiana. Na Windowsie antywirus (Defender) potrafi na chwilę
// zablokować świeżo zapisany plik i wtedy rename rzuca EPERM/EBUSY/EACCES – próbujemy kilka razy, a w ostateczności
// zapisujemy plik bezpośrednio, zamiast wywalać cały proces.
const fs = require('fs');
const path = require('path');

const RETRY = new Set(['EPERM', 'EBUSY', 'EACCES']);

function sleep(ms) {
  try { Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0, ms); } catch {}
}

function writeFileAtomic(file, text) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  const tmp = `${file}.tmp`;
  fs.writeFileSync(tmp, text);
  for (let i = 0; ; i++) {
    try { fs.renameSync(tmp, file); return; } catch (e) {
      if (!RETRY.has(e.code)) throw e;
      if (i >= 5) break;
      sleep(40 * (i + 1));
    }
  }
  fs.writeFileSync(file, text);
  try { fs.rmSync(tmp, { force: true }); } catch {}
}

module.exports = { writeFileAtomic };
