// Builds app/src/main/assets/texts.sqlite from OpenITI texts (CC BY-NC-SA 4.0, https://openiti.org):
//   Sirat Ibn Hisham (0213IbnHisham.SiraNabawiyya.Shamela0023833-ara1.completed),
//   Ibn Kathir, al-Fusul fi Sirat ar-Rasul (0774IbnKathir.FusulMinSira.Shamela0009241-ara1),
//   Ibn Kathir, Qisas al-Anbiya' (0774IbnKathir.QisasAnbiya.Shamela0000932-ara1).
// The authors' text is kept word for word. Removed: OpenITI markup (page/milestone markers), and in
// Qisas al-Anbiya' the modern editor's introduction and footnotes (not Ibn Kathir's text).
// Files go in data-tools/.cache/texts/{hisham,fusul,qisas}.txt. Run: node data-tools/texts.js
const fs = require('fs'), path = require('path');
const { DatabaseSync } = require('node:sqlite');
const cache = path.join(__dirname, '.cache', 'texts');
const out = path.join(__dirname, '..', 'app', 'src', 'main', 'assets', 'texts.sqlite');

const books = [
  { key: 'fusul', file: 'fusul.txt', ar: 'الفصول في سيرة الرسول ﷺ', fr: 'La Sira (abrégé) · Ibn Kathir', en: 'The Sira (short) · Ibn Kathir', author: 'ابن كثير (ت 774هـ)', editorial: false },
  { key: 'hisham', file: 'hisham.txt', ar: 'السيرة النبوية لابن هشام', fr: 'La Sira d’Ibn Hisham (complète)', en: 'Ibn Hisham’s Sira (complete)', author: 'ابن هشام (ت 213هـ)', editorial: false },
  { key: 'qisas', file: 'qisas.txt', ar: 'قصص الأنبياء', fr: 'Histoires des prophètes · Ibn Kathir', en: 'Stories of the Prophets · Ibn Kathir', author: 'ابن كثير (ت 774هـ)', editorial: true },
];

function parse(raw, editorial) {
  const body = raw.split('#META#Header#End#')[1];
  const chapters = [];
  let cur = null, para = null, started = !editorial;
  const flush = () => { if (para !== null && cur) { const t = clean(para); if (t && !(editorial && /^\(\d+\)/.test(t))) cur.paras.push(t); } para = null; };
  for (let line of body.split(/\r?\n/)) {
    line = line.replace(/PageV\d+P\d+/g, '').replace(/\bms\d+\b/g, '');
    const h = line.match(/^### (\|+)\s*(.*)$/);
    if (h) {
      flush();
      const title = clean(h[2]);
      if (!started && title && !/^\d+\s*-/.test(title)) started = true;   // editor's numbered intro ends
      if (!started) { cur = null; continue; }
      cur = { level: h[1].length, title: title || '…', paras: [] };
      chapters.push(cur);
    } else if (line.startsWith('# ')) { flush(); para = line.slice(2); }
    else if (line.startsWith('~~')) { para = (para ?? '') + ' ' + line.slice(2); }
  }
  flush();
  // A paragraph wrongly tagged as heading in the source: keep it as text, shorten the title.
  chapters.forEach(c => { if (c.title.length > 90) { c.paras.unshift(c.title); c.title = c.title.slice(0, 70).trim() + '…'; } });
  return chapters.filter(c => c.title !== '…' || c.paras.length);
}
function clean(s) {
  return s.replace(/#/g, '').replace(/\s+/g, ' ').trim();
}

fs.rmSync(out, { force: true });
const db = new DatabaseSync(out);
db.exec(`CREATE TABLE book(id INTEGER PRIMARY KEY, key TEXT, ar TEXT, fr TEXT, en TEXT, author TEXT, source TEXT);
         CREATE TABLE chapter(book INTEGER, id INTEGER, title TEXT, level INTEGER, body TEXT, PRIMARY KEY(book, id));`);
const addBook = db.prepare('INSERT INTO book VALUES (?,?,?,?,?,?,?)');
const addChapter = db.prepare('INSERT INTO chapter VALUES (?,?,?,?,?)');
db.exec('BEGIN');
books.forEach((b, i) => {
  let chapters = parse(fs.readFileSync(path.join(cache, b.file), 'utf8'), b.editorial);
  if (b.editorial) chapters.forEach(c => { c.paras = c.paras.map(p => p.replace(/\s*\(\d+\)/g, '')); c.title = c.title.replace(/\s*\(\d+\)/g, ''); });
  addBook.run(i + 1, b.key, b.ar, b.fr, b.en, b.author, 'OpenITI · CC BY-NC-SA 4.0 · openiti.org');
  chapters.forEach((c, j) => addChapter.run(i + 1, j + 1, c.title, c.level, c.paras.join('\n')));
  const words = chapters.reduce((n, c) => n + c.paras.join(' ').split(' ').length, 0);
  console.log(b.key, chapters.length, 'chapters,', words, 'words');
});
db.exec('COMMIT'); db.exec('VACUUM'); db.close();
console.log((fs.statSync(out).size / 1048576).toFixed(1) + ' MB');
