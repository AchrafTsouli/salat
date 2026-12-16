"""Build from verified public Tanzil downloads, without changing the displayed verses."""
import sqlite3, hashlib, xml.etree.ElementTree as ET, urllib.request, bisect, unittest, sys
from pathlib import Path
root=Path(__file__).resolve().parents[1]
assets=root/"app/src/main/assets"
target=assets/"quran.sqlite"
sources={
 "uthmani.txt":("https://tanzil.net/pub/download/index.php?marks=true&sajdah=true&alef=true&tatweel=true&quranType=uthmani&outType=txt-2&agree=true","6933E133DD56DB778C801BF738848454E43648105A151E8D84D86A7CAE39EC5F"),
 "meta.xml":("https://tanzil.net/res/text/metadata/quran-data.xml","8867C1D88191472ADEC9DB694B3CD9F135B1A2EF580574D32CF888DCB22C5C7A")
}
def source(name):
    path=root/".cache"/name
    url,digest=sources[name]
    path.parent.mkdir(exist_ok=True)
    if not path.exists(): urllib.request.urlretrieve(url,path)
    if hashlib.sha256(path.read_bytes()).hexdigest().upper()!=digest:
        raise ValueError("Source changed, verify the edition manually")
    return path.read_text(encoding="utf-8-sig")
data=source("uthmani.txt")
notice=data[data.index("#"):]
verses=[(int(s),int(n),v) for line in data.splitlines() if line and line[0].isdigit() for s,n,v in [line.split("|",2)]]
meta=ET.fromstring(source("meta.xml"))
surahs=meta.findall(".//sura")
def parts(tag):
    return [(int(i.get("sura")),int(i.get("aya"))) for i in meta.findall(".//"+tag)]
def plain(s):
    return ''.join(c for c in s if not(0x64b<=ord(c)<=0x65f or 0x6d6<=ord(c)<=0x6ed or ord(c) in (0x670,0x640))).translate(str.maketrans("ٱإأآى","ااااي"))
def build():
    assets.mkdir(parents=True,exist_ok=True)
    pages,juz,quarters,sajda=map(parts,["page","juz","quarter","sajda"])
    tmp=target.with_suffix('.tmp')
    tmp.unlink(missing_ok=True)
    db=sqlite3.connect(tmp)
    db.executescript("""
    CREATE TABLE license(notice TEXT NOT NULL);
    CREATE TABLE surah(id INTEGER PRIMARY KEY, name TEXT, latin TEXT, size INTEGER, meccan INTEGER, firstId INTEGER);
    CREATE TABLE ayah(id INTEGER PRIMARY KEY,s INTEGER,n INTEGER,page INTEGER,juz INTEGER,hizb INTEGER,quarter INTEGER,sajda INTEGER,text TEXT, UNIQUE(s,n));
    CREATE VIRTUAL TABLE ayah_fts USING fts4(words,tokenize=simple);
    """)
    db.execute("INSERT INTO license VALUES(?)",(notice,))
    for item in surahs:
        a=item.attrib
        db.execute("INSERT INTO surah VALUES(?,?,?,?,?,?)",(int(a["index"]),a["name"],a["tname"],int(a["ayas"]),a["type"]=="Meccan",int(a["start"])+1))
    for i,(s,n,v) in enumerate(verses,1):
        k=s,n
        q=bisect.bisect(quarters,k)
        db.execute("INSERT INTO ayah VALUES(?,?,?,?,?,?,?,?,?)",(i,s,n,bisect.bisect(pages,k),bisect.bisect(juz,k),(q+3)//4,q,k in sajda,v))
        db.execute("INSERT INTO ayah_fts(docid,words) VALUES(?,?)",(i,plain(v)))
    db.commit()
    db.close()
    verify(tmp)
    tmp.replace(target)
    (assets/'licenses/tanzil.txt').write_text(notice,encoding='utf8')
def verify(file):
    db=sqlite3.connect(file.as_uri()+"?mode=ro",uri=True)
    test=unittest.TestCase()
    try:
        test.assertEqual(db.execute("pragma integrity_check").fetchone(),("ok",))
        test.assertEqual(db.execute("select count(distinct s),count(*),count(distinct page),count(distinct juz),count(distinct hizb),count(distinct quarter),sum(sajda) from ayah").fetchone(),(114,6236,604,30,60,240,15))
        test.assertEqual(db.execute("select count(*) from surah").fetchone(),(114,))
        test.assertEqual(db.execute("select count(*) from ayah_fts").fetchone(),(6236,))
        test.assertEqual(db.execute("select notice from license").fetchone(),(notice,))
        for a in surahs:
            test.assertEqual(db.execute("select count(*) from ayah where s=?",(int(a.get('index')),)).fetchone()[0],int(a.get('ayas')))
        for row,expected in zip(db.execute("select s,n,text from ayah order by id"),verses,strict=True):
            test.assertEqual(row,expected)
    finally: db.close()
class Integrity(unittest.TestCase):
    def test_every_verse(self):verify(target)
if __name__=="__main__":
    if '--build' in sys.argv:build()
    unittest.main(argv=sys.argv[:1])
