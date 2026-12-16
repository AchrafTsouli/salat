"""Exécuter avec uv run --with fonttools python data-tools/hafs.py."""
from pathlib import Path
import hashlib, urllib.request, zipfile
from fontTools.ttLib import TTFont

root=Path(__file__).resolve().parent.parent
archive=root/'.cache/hafs.zip'
archive.parent.mkdir(exist_ok=True)
if not archive.exists():
    urllib.request.urlretrieve("https://qurancomplex.gov.sa/files/fonts/hafs-3.0.zip",archive)
# Empreinte publiée sur https://qurancomplex.gov.sa/fonts/hafs
if hashlib.sha256(archive.read_bytes()).hexdigest().upper()!='DB6329E457B912E012160EC1EAA5CF15BD2116F47EA0F466A6C8951EA5F95C29':
    raise ValueError("Empreinte Hafs différente")
dest=root/'app/src/main/res/font/hafs.ttf'
dest.write_bytes(zipfile.ZipFile(archive).read("hafs-3.0/KFGQPC Hafs V30.ttf"))
license=TTFont(dest)['name'].getDebugName(13)
out=root/'app/src/main/assets/licenses'
out.mkdir(exist_ok=True,parents=True)
(out/'hafs.txt').write_text(license,encoding='utf8')
for filename in ('manrope.txt','noto-sans-arabic.txt'):
    (out/filename).write_bytes((root/'design/assets'/filename).read_bytes())
