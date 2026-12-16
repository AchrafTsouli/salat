// Builds app/src/main/assets/hadith.sqlite from the hadith-api Arabic editions (Unlicense,
// https://github.com/fawazahmed0/hadith-api). Texts are copied as they are; only a search
// column without diacritics is added. Run: node data-tools/hadith.js  (Node 22+, node:sqlite)
const fs = require('fs'), path = require('path');
const { DatabaseSync } = require('node:sqlite');

const cache = path.join(__dirname, '.cache', 'hadith');
const out = path.join(__dirname, '..', 'app', 'src', 'main', 'assets', 'hadith.sqlite');
const books = [
  ['nawawi', 'الأربعون النووية', 'Les 40 hadiths d’an-Nawawi', 'An-Nawawi’s Forty'],
  ['qudsi', 'الأحاديث القدسية الأربعون', '40 hadiths qudsi', 'Forty Hadith Qudsi'],
  ['bukhari', 'صحيح البخاري', 'Sahih al-Bukhari', 'Sahih al-Bukhari'],
  ['muslim', 'صحيح مسلم', 'Sahih Muslim', 'Sahih Muslim'],
  ['malik', 'موطأ مالك', 'Al-Muwatta’ de Malik', 'Muwatta Malik'],
  ['abudawud', 'سنن أبي داود', 'Sunan Abi Dawud', 'Sunan Abi Dawud'],
  ['tirmidhi', 'جامع الترمذي', 'Jamiʿ at-Tirmidhi', 'Jami at-Tirmidhi'],
  ['nasai', 'سنن النسائي', 'Sunan an-Nasa’i', 'Sunan an-Nasa’i'],
  ['ibnmajah', 'سنن ابن ماجه', 'Sunan Ibn Majah', 'Sunan Ibn Majah'],
];

// Same normalization as Book.plain() in the app, so search terms match.
function plain(t) {
  let s = '';
  for (const ch of t) {
    const o = ch.codePointAt(0);
    if (o >= 0x0870 && o <= 0x0879) s += 'ا';
    else if ('ٱإأآ'.includes(ch)) s += 'ا';
    else if (ch === 'ى' || ch === 'ے') s += 'ي';
    else if ((o >= 0x064b && o <= 0x065f) || (o >= 0x06d6 && o <= 0x06ed) || (o >= 0x0880 && o <= 0x08ff) || o === 0x0670 || o === 0x0640) continue;
    else s += ch;
  }
  return s.replace(/[^ء-ي\s]/g, ' ').replace(/\s+/g, ' ').trim();
}

fs.rmSync(out, { force: true });
const db = new DatabaseSync(out);
db.exec(`
  CREATE TABLE book(id INTEGER PRIMARY KEY, key TEXT, ar TEXT, fr TEXT, en TEXT, count INTEGER);
  CREATE TABLE section(book INTEGER, id INTEGER, title TEXT, first INTEGER, last INTEGER, PRIMARY KEY(book, id));
  CREATE TABLE hadith(id INTEGER PRIMARY KEY, book INTEGER, num TEXT, ref TEXT, section INTEGER, text TEXT, grade TEXT);
  CREATE INDEX hadith_book_ref ON hadith(book, ref);
  CREATE VIRTUAL TABLE hadith_fts USING fts4(content="", words);
  CREATE TABLE source(name TEXT, url TEXT, license TEXT);
`);
const addBook = db.prepare('INSERT INTO book VALUES (?,?,?,?,?,?)');
const addSection = db.prepare('INSERT INTO section VALUES (?,?,?,?,?)');
const addHadith = db.prepare('INSERT INTO hadith VALUES (?,?,?,?,?,?,?)');
const addFts = db.prepare('INSERT INTO hadith_fts(docid, words) VALUES (?,?)');
let id = 0;
db.exec('BEGIN');
books.forEach(([key, ar, fr, en], bi) => {
  const j = JSON.parse(fs.readFileSync(path.join(cache, `ara-${key}.json`), 'utf8'));
  const list = j.hadiths.filter(h => h.text && h.text.trim());
  addBook.run(bi + 1, key, ar, fr, en, list.length);
  const details = j.metadata.section_details || {};
  for (const [sid, title] of Object.entries(j.metadata.sections || {})) {
    if (!title) continue;
    const d = details[sid] || {};
    addSection.run(bi + 1, Number(sid), title, d.hadithnumber_first ?? 0, d.hadithnumber_last ?? 0);
  }
  for (const h of list) {
    id++;
    const grade = (h.grades || []).map(g => `${g.name}: ${g.grade}`).join(' · ');
    // ref = the usual citation number (for Muslim: Fuad Abd al-Baqi numbering, the arabicnumber).
    addHadith.run(id, bi + 1, String(h.hadithnumber), String(Math.floor(Number(h.arabicnumber ?? h.hadithnumber))), h.reference?.book ?? 0, h.text.trim(), grade);
    addFts.run(BigInt(id), plain(h.text));
  }
  console.log(key, list.length);
});
db.prepare('INSERT INTO source VALUES (?,?,?)').run('hadith-api (fawazahmed0)', 'https://github.com/fawazahmed0/hadith-api', 'Unlicense');
db.exec('COMMIT');
db.exec("INSERT INTO hadith_fts(hadith_fts) VALUES('optimize')");
db.exec('VACUUM');
db.close();
console.log('total', id, (fs.statSync(out).size / 1048576).toFixed(1) + ' MB');
