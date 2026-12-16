"""Extract the 99 Names of Allah verbatim from Jami` at-Tirmidhi 3507 (Sunnah.com / fawazahmed0 hadith-api)."""
import json, urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CACHE = ROOT / ".cache" / "tirmidhi-3507.json"
URL = "https://cdn.jsdelivr.net/gh/fawazahmed0/hadith-api@1/editions/ara-tirmidhi/3507.json"

def build():
    CACHE.parent.mkdir(parents=True, exist_ok=True)
    if not CACHE.exists():
        req = urllib.request.Request(URL, headers={"User-Agent": "SalatDataTool/1.0"})
        CACHE.write_bytes(urllib.request.urlopen(req, timeout=20).read())
    data = json.loads(CACHE.read_text(encoding="utf8"))
    hadith = data["hadiths"][0]["text"]

    # Extract exact segment: #1 is "اللَّهُ" from "هُوَ اللَّهُ الَّذِي لاَ إِلَهَ إِلاَّ هُوَ", followed by the 98 names through الصَّبُورُ
    first_phrase = "هُوَ اللَّهُ الَّذِي لاَ إِلَهَ إِلاَّ هُوَ "
    assert first_phrase in hadith
    first_name = first_phrase.split()[1]  # اللَّهُ verbatim from the hadith
    i = hadith.index(first_phrase) + len(first_phrase)
    j = hadith.index('"', i)
    body = hadith[i:j].replace("\u200f", "").strip()

    # Merge the two multi-word names verbatim before splitting on whitespace
    multi = ["مَالِكُ الْمُلْكِ", "ذُو الْجَلاَلِ وَالإِكْرَامِ"]
    for idx, m in enumerate(multi):
        assert m in body, f"Missing expected phrase {m}"
        body = body.replace(m, f"__MULTI_{idx}__")

    tokens = body.split()
    names = [first_name] + [multi[int(t[8:-2])] if t.startswith("__MULTI_") else t for t in tokens]
    assert len(names) == 99, f"Expected 99 names, got {len(names)}: {names[:5]} ... {names[-5:]}"
    for n in names:
        assert n in hadith, f"Name {n} not verbatim in hadith"

    out = {
        "source": "جامع الترمذي · حديث 3507 (Sunnah.com / fawazahmed0 hadith-api)",
        "url": "https://sunnah.com/tirmidhi:3507",
        "hadith": hadith,
        "names": [{"index": idx + 1, "arabic": n} for idx, n in enumerate(names)]
    }
    dest = ROOT / "app" / "src" / "main" / "assets" / "names99.json"
    dest.write_text(json.dumps(out, ensure_ascii=False, indent=2), encoding="utf8")
    print(f"Wrote {len(names)} verified names to {dest}")

if __name__ == "__main__":
    build()
