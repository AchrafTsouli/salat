"""Download Al-Tafsir al-Muyassar (King Fahd Complex via QuranEnc) and build compact SQLite asset."""
import json, sqlite3, time, urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CACHE_DIR = ROOT / ".cache" / "muyassar"
DB_OUT = ROOT / "app" / "src" / "main" / "assets" / "tafsir_muyassar.sqlite"
QURAN_DB = ROOT / "app" / "src" / "main" / "assets" / "quran.sqlite"

def fetch_surah(s: int):
    f = CACHE_DIR / f"{s:03d}.json"
    if not f.exists():
        url = f"https://quranenc.com/api/v1/translation/sura/arabic_moyassar/{s}"
        req = urllib.request.Request(url, headers={"User-Agent": "SalatDataTool/1.0"})
        for attempt in range(3):
            try:
                data = urllib.request.urlopen(req, timeout=25).read()
                parsed = json.loads(data.decode("utf8"))
                assert "result" in parsed and len(parsed["result"]) > 0
                f.write_bytes(data)
                break
            except Exception as e:
                if attempt == 2:
                    raise
                time.sleep(1.5 * (attempt + 1))
    return s, json.loads(f.read_text(encoding="utf8"))["result"]

def build():
    CACHE_DIR.mkdir(parents=True, exist_ok=True)
    with ThreadPoolExecutor(6) as ex:
        results = list(ex.map(fetch_surah, range(1, 115)))
    results.sort(key=lambda x: x[0])

    # Verify exact alignment with our verified Tanzil quran.sqlite (114 surahs, 6236 ayahs)
    qconn = sqlite3.connect(str(QURAN_DB))
    expected = {(r[0], r[1]): r[2] for r in qconn.execute("SELECT s, n, id FROM ayah")}
    qconn.close()
    assert len(expected) == 6236

    if DB_OUT.exists():
        DB_OUT.unlink()
    conn = sqlite3.connect(str(DB_OUT))
    conn.execute("CREATE TABLE meta(k TEXT PRIMARY KEY, v TEXT NOT NULL)")
    conn.execute("CREATE TABLE tafsir(id INTEGER PRIMARY KEY, text TEXT NOT NULL)")
    conn.execute("INSERT INTO meta VALUES ('title', 'التفسير الميسر — مجمع الملك فهد لطباعة المصحف الشريف')")
    conn.execute("INSERT INTO meta VALUES ('source', 'https://quranenc.com/en/browse/arabic_moyassar')")

    rows = []
    for s, items in results:
        for item in items:
            sura = int(item["sura"])
            aya = int(item["aya"])
            txt = (item.get("translation") or "").strip()
            assert sura == s, f"Surah mismatch {sura} != {s}"
            assert txt, f"Empty tafsir at {sura}:{aya}"
            vid = expected[(sura, aya)]
            rows.append((vid, txt))

    assert len(rows) == 6236, f"Expected 6236 tafsir rows, got {len(rows)}"
    conn.executemany("INSERT INTO tafsir(id, text) VALUES (?, ?)", rows)
    conn.commit()
    conn.execute("VACUUM")
    conn.close()
    print(f"Built {DB_OUT} with {len(rows)} rows ({DB_OUT.stat().st_size / 1048576:.2f} MB)")

if __name__ == "__main__":
    build()
