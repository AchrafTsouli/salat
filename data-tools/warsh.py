"""Build official KFGQPC Warsh 3.0 font, Warsh 604-page SQLite DB, and Hafs 604-page line DB.

Sources (SHA-256 verified against https://qurancomplex.gov.sa/fonts/warsh & /fonts/hafs):
- warsh-3.0.zip: E5D46D18336B16EB8D8E3A2585ED5CB7FE9C91B9149A43D7B319069C43FB0777
- hafs-3.0.zip:  DB6329E457B912E012160EC1EAA5CF15BD2116F47EA0F466A6C8951EA5F95C29
"""
import bisect, hashlib, io, re, sqlite3, struct, sys, unittest, urllib.request, zipfile
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CACHE = ROOT / ".cache"
ASSETS = ROOT / "app/src/main/assets"
FONTS = ROOT / "app/src/main/res/font"

WARSH_URL = "https://qurancomplex.gov.sa/files/fonts/warsh-3.0.zip"
WARSH_SHA = "E5D46D18336B16EB8D8E3A2585ED5CB7FE9C91B9149A43D7B319069C43FB0777"
HAFS_SHA = "DB6329E457B912E012160EC1EAA5CF15BD2116F47EA0F466A6C8951EA5F95C29"

W = "{http://schemas.openxmlformats.org/wordprocessingml/2006/main}"
AR_DIGITS = str.maketrans("٠١٢٣٤٥٦٧٨٩", "0123456789")


def read_ttf_name(data: bytes, name_id: int = 13) -> str:
    num_tables = struct.unpack(">H", data[4:6])[0]
    for i in range(num_tables):
        off = 12 + i * 16
        if data[off : off + 4] == b"name":
            t_off = struct.unpack(">I", data[off + 8 : off + 12])[0]
            count, str_off = struct.unpack(">HH", data[t_off + 2 : t_off + 6])
            for j in range(count):
                r_off = t_off + 6 + j * 12
                pid, eid, lid, nid, length, offset = struct.unpack(">HHHHHH", data[r_off : r_off + 12])
                if nid == name_id:
                    raw = data[t_off + str_off + offset : t_off + str_off + offset + length]
                    return raw.decode("utf-16-be" if pid in (0, 3) else "latin1", "ignore")
    return ""


def normalize_arabic(text: str) -> str:
    # Map KFGQPC Warsh alif-wasl carriers (U+0870..U+0879) to standard alef, and Farsi yeh (ے) to ي
    out = []
    for ch in text:
        o = ord(ch)
        if 0x0870 <= o <= 0x0879:
            out.append("ا")
        elif ch in "ٱإأآ":
            out.append("ا")
        elif ch in "ىے":
            out.append("ي")
        elif (
            0x064B <= o <= 0x065F
            or 0x06D6 <= o <= 0x06ED
            or 0x0880 <= o <= 0x08FF
            or o in (0x0670, 0x0640)
        ):
            continue
        else:
            out.append(ch)
    return "".join(out).strip()


def extract_docx_pages(docx_bytes: bytes):
    with zipfile.ZipFile(io.BytesIO(docx_bytes)) as dz:
        root = ET.fromstring(dz.read("word/document.xml"))
    pages = [[]]
    cur = 0
    for p in root.findall(f".//{W}p"):
        buf = []
        for el in p.iter():
            if el.tag == f"{W}br":
                if el.get(f"{W}type") == "page":
                    s = "".join(buf)
                    if s.strip():
                        pages[cur].append(s)
                    buf = []
                    pages.append([])
                    cur += 1
                else:
                    buf.append("\n")
            elif el.tag == f"{W}t" and el.text:
                buf.append(el.text)
        s = "".join(buf)
        if s.strip():
            pages[cur].append(s)
    assert len(pages) == 604, f"Expected 604 pages, got {len(pages)}"
    return pages


def parse_mushaf(pages, expected_ayahs: int):
    surah_num = 0
    surah_titles = {}
    surah_first_page = {}
    surah_counts = {}
    ayah_buf = []
    ayah_start_page = 1
    ayahs = []
    page_lines = []  # (page, line_no, kind, surah, first_verse_id, text)

    next_ayah_id = 1
    for pno, blocks in enumerate(pages, 1):
        line_no = 0
        for blk in blocks:
            st = blk.strip()
            if st.startswith("سُورَةُ "):
                surah_num += 1
                surah_titles[surah_num] = st
                surah_first_page[surah_num] = pno
                surah_counts[surah_num] = 0
                ayah_buf = []
                line_no += 1
                page_lines.append((pno, line_no, "header", surah_num, next_ayah_id, st))
                continue
            if st.startswith("بِسْمِ ") and "\u06dd" not in st:
                line_no += 1
                page_lines.append((pno, line_no, "basmala", surah_num, next_ayah_id, st))
                continue

            # Split block into exact visual Mushaf lines while tracking verses verbatim
            for raw_line in blk.split("\n"):
                line_txt = raw_line.strip()
                if not line_txt:
                    continue
                line_no += 1
                line_first_vid = next_ayah_id
                parts = re.split(r"(\u06dd[٠-٩]+)", raw_line)
                for part in parts:
                    if not part:
                        continue
                    if re.fullmatch(r"\u06dd[٠-٩]+", part):
                        num = int(part[1:].translate(AR_DIGITS))
                        full_text = " ".join("".join(ayah_buf).split())
                        assert full_text, f"Empty ayah at {surah_num}:{num} p.{pno}"
                        surah_counts[surah_num] += 1
                        assert num == surah_counts[surah_num], f"Mismatch s={surah_num} got={num} exp={surah_counts[surah_num]}"
                        ayahs.append((next_ayah_id, surah_num, num, ayah_start_page, "\u06e9" in full_text, full_text))
                        next_ayah_id += 1
                        ayah_buf = []
                    else:
                        if not ayah_buf and part.strip():
                            ayah_start_page = pno
                        ayah_buf.append(part)
                page_lines.append((pno, line_no, "line", surah_num, min(line_first_vid, expected_ayahs), line_txt))

    assert surah_num == 114, f"Expected 114 surahs, got {surah_num}"
    assert len(ayahs) == expected_ayahs, f"Expected {expected_ayahs} ayahs, got {len(ayahs)}"
    return surah_titles, surah_first_page, surah_counts, ayahs, page_lines


def build():
    CACHE.mkdir(exist_ok=True)
    warsh_zip = CACHE / "warsh-3.0.zip"
    if not warsh_zip.exists():
        req = urllib.request.Request(WARSH_URL, headers={"User-Agent": "SalatDataTool/1.0"})
        warsh_zip.write_bytes(urllib.request.urlopen(req, timeout=60).read())
    assert hashlib.sha256(warsh_zip.read_bytes()).hexdigest().upper() == WARSH_SHA, "Warsh SHA-256 mismatch"

    hafs_zip = CACHE / "hafs.zip"
    assert hafs_zip.exists(), "hafs.zip missing in .cache"
    assert hashlib.sha256(hafs_zip.read_bytes()).hexdigest().upper() == HAFS_SHA, "Hafs SHA-256 mismatch"

    # Extract official KFGQPC Warsh V30 TTF & license
    with zipfile.ZipFile(warsh_zip) as z:
        warsh_ttf = z.read("warsh-3.0/KFGQPC Warsh V30.ttf")
        warsh_docx = z.read("warsh-3.0/KFGQPC Warsh V30.docx")

    FONTS.mkdir(parents=True, exist_ok=True)
    (FONTS / "warsh.ttf").write_bytes(warsh_ttf)
    lic = read_ttf_name(warsh_ttf, 13)
    assert "King Fahd" in lic
    (ASSETS / "licenses/warsh.txt").write_text(lic, encoding="utf8")

    # Read Tanzil surah metadata (latin names, Meccan/Medinan, juz/quarter boundaries by page/surah)
    meta = ET.fromstring((CACHE / "meta.xml").read_text(encoding="utf-8-sig"))
    tanzil_surahs = {int(s.get("index")): s.attrib for s in meta.findall(".//sura")}
    # Standard Madinah 604-page Juz/Hizb boundaries (Juz 1..30 -> page start, Hizb 1..60 -> page start)
    tanzil_juz = [(int(i.get("sura")), int(i.get("aya"))) for i in meta.findall(".//juz")]
    tanzil_quarters = [(int(i.get("sura")), int(i.get("aya"))) for i in meta.findall(".//quarter")]

    # Build warsh.sqlite
    w_pages = extract_docx_pages(warsh_docx)
    w_titles, w_first_page, w_counts, w_ayahs, w_lines = parse_mushaf(w_pages, 6214)

    warsh_db = ASSETS / "warsh.sqlite"
    tmp = warsh_db.with_suffix(".tmp")
    tmp.unlink(missing_ok=True)
    db = sqlite3.connect(tmp)
    db.executescript("""
    CREATE TABLE meta(k TEXT PRIMARY KEY, v TEXT NOT NULL);
    CREATE TABLE surah(id INTEGER PRIMARY KEY, name TEXT NOT NULL, latin TEXT NOT NULL, size INTEGER NOT NULL, meccan INTEGER NOT NULL, firstId INTEGER NOT NULL, firstPage INTEGER NOT NULL);
    CREATE TABLE ayah(id INTEGER PRIMARY KEY, s INTEGER NOT NULL, n INTEGER NOT NULL, page INTEGER NOT NULL, juz INTEGER NOT NULL, hizb INTEGER NOT NULL, quarter INTEGER NOT NULL, sajda INTEGER NOT NULL, text TEXT NOT NULL, UNIQUE(s, n));
    CREATE TABLE page_line(page INTEGER NOT NULL, lineNo INTEGER NOT NULL, kind TEXT NOT NULL, surah INTEGER NOT NULL, firstVerseId INTEGER NOT NULL, text TEXT NOT NULL, PRIMARY KEY(page, lineNo));
    CREATE VIRTUAL TABLE ayah_fts USING fts4(words, tokenize=simple);
    """)
    db.execute("INSERT INTO meta VALUES ('source', 'King Fahd Glorious Quran Printing Complex — KFGQPC Warsh V30 (qurancomplex.gov.sa/fonts/warsh)')")
    db.execute("INSERT INTO meta VALUES ('sha256', ?)", (WARSH_SHA,))

    first_id_by_surah = {}
    for vid, s, n, pg, sajda, txt in w_ayahs:
        if s not in first_id_by_surah:
            first_id_by_surah[s] = vid
    for s in range(1, 115):
        m = tanzil_surahs[s]
        db.execute(
            "INSERT INTO surah VALUES (?,?,?,?,?,?,?)",
            (s, m["name"], m["tname"], w_counts[s], 1 if m["type"] == "Meccan" else 0, first_id_by_surah[s], w_first_page[s]),
        )
    for vid, s, n, pg, sajda, txt in w_ayahs:
        k = (s, n)
        q = max(1, bisect.bisect(tanzil_quarters, k))
        j = max(1, min(30, bisect.bisect(tanzil_juz, k)))
        h = max(1, min(60, (q + 3) // 4))
        db.execute("INSERT INTO ayah VALUES (?,?,?,?,?,?,?,?,?)", (vid, s, n, pg, j, h, q, 1 if sajda else 0, txt))
        db.execute("INSERT INTO ayah_fts(docid, words) VALUES (?,?)", (vid, normalize_arabic(txt)))
    db.executemany("INSERT INTO page_line VALUES (?,?,?,?,?,?)", w_lines)
    db.commit()
    db.execute("VACUUM")
    db.close()
    verify_warsh(tmp)
    tmp.replace(warsh_db)
    print(f"Built {warsh_db} ({warsh_db.stat().st_size / 1048576:.2f} MB) with {len(w_ayahs)} ayahs and {len(w_lines)} Mushaf lines")

    # Build hafs_pages.sqlite (exact 604-page 15-line layout from official KFGQPC Hafs V30)
    with zipfile.ZipFile(hafs_zip) as z:
        hafs_docx = z.read("hafs-3.0/KFGQPC Hafs V30.docx")
    h_pages = extract_docx_pages(hafs_docx)
    _, _, _, h_ayahs, h_lines = parse_mushaf(h_pages, 6236)
    hafs_pages_db = ASSETS / "hafs_pages.sqlite"
    htmp = hafs_pages_db.with_suffix(".tmp")
    htmp.unlink(missing_ok=True)
    hdb = sqlite3.connect(htmp)
    hdb.executescript("""
    CREATE TABLE page_line(page INTEGER NOT NULL, lineNo INTEGER NOT NULL, kind TEXT NOT NULL, surah INTEGER NOT NULL, firstVerseId INTEGER NOT NULL, text TEXT NOT NULL, PRIMARY KEY(page, lineNo));
    """)
    hdb.executemany("INSERT INTO page_line VALUES (?,?,?,?,?,?)", h_lines)
    hdb.commit()
    hdb.execute("VACUUM")
    hdb.close()
    verify_hafs_pages(htmp)
    htmp.replace(hafs_pages_db)
    print(f"Built {hafs_pages_db} ({hafs_pages_db.stat().st_size / 1048576:.2f} MB) with {len(h_lines)} Mushaf lines")


def verify_warsh(path: Path):
    db = sqlite3.connect(path.as_uri() + "?mode=ro", uri=True)
    try:
        assert db.execute("PRAGMA integrity_check").fetchone() == ("ok",)
        assert db.execute("SELECT count(*) FROM surah").fetchone() == (114,)
        assert db.execute("SELECT count(DISTINCT s), count(*) FROM ayah").fetchone() == (114, 6214)
        assert db.execute("SELECT count(DISTINCT page) FROM page_line").fetchone() == (604,)
        assert db.execute("SELECT count(*) FROM page_line WHERE kind='header'").fetchone() == (114,)
        assert db.execute("SELECT count(*) FROM page_line WHERE kind='basmala'").fetchone() == (113,)
        assert db.execute("SELECT count(*) FROM ayah_fts").fetchone() == (6214,)
    finally:
        db.close()


def verify_hafs_pages(path: Path):
    db = sqlite3.connect(path.as_uri() + "?mode=ro", uri=True)
    try:
        assert db.execute("PRAGMA integrity_check").fetchone() == ("ok",)
        assert db.execute("SELECT count(DISTINCT page) FROM page_line").fetchone() == (604,)
        assert db.execute("SELECT count(*) FROM page_line WHERE kind='header'").fetchone() == (114,)
    finally:
        db.close()


class Integrity(unittest.TestCase):
    def test_warsh_and_hafs_pages(self):
        verify_warsh(ASSETS / "warsh.sqlite")
        verify_hafs_pages(ASSETS / "hafs_pages.sqlite")
        assert (FONTS / "warsh.ttf").exists()
        assert (ASSETS / "licenses/warsh.txt").exists()


if __name__ == "__main__":
    if "--build" in sys.argv:
        build()
    unittest.main(argv=sys.argv[:1])
