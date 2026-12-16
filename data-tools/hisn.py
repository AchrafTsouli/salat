"""uv run --with beautifulsoup4 python data-tools/hisn.py"""
import re,json,time,urllib.request,sys
from pathlib import Path
from bs4 import BeautifulSoup
from concurrent.futures import ThreadPoolExecutor
root=Path(__file__).resolve().parents[1]
base="https://binwahaf.com/ar/audio-book-lesson/"
folder=root/'.cache/hisn'
folder.mkdir(exist_ok=True,parents=True)
def read(number):
    file=folder/f"{number}.html"
    if not file.exists():
        time.sleep(1.1)
        data=urllib.request.urlopen(base+str(number)+'/',timeout=20).read()
        if b'show-copy' not in data: raise ValueError(number)
        file.write_bytes(data)
    return BeautifulSoup(file.read_text(encoding="utf8"),'html.parser')
toc=read(1054)
entries=[]
for d in toc.select('.index-list details'):
    name=d.summary.get_text(strip=True)
    if not re.match(r'^\d+\s*-',name):continue
    group=int(name.split('-')[0])
    for a in d.select("a"):
        m=re.fullmatch(re.escape(base)+r'(\d+)/',a['href'])
        if m:entries.append((int(m.group(1)),group,name))
def lesson(entry):
    number,group,name=entry
    try:
        page=read(number)
        text=page.select_one('.show-copy')
        refs=[tr.get_text(strip=True) for tr in text.select('table tr')]
        for el in text.select('.speaker-mute,.footnote_referrer'):el.decompose()
        lines=[p.get_text().strip() for p in text.select('p') if p.get_text().strip()]
        if not refs or not lines:return None
        return dict(id=number,category=group,title=name,text="\n".join(lines),refs="\n".join(refs),url=base+str(number)+'/')
    except Exception as e:
        print('Skipped',number,type(e).__name__,flush=True)
        return None
entries.sort(key=lambda e:0 if e[1] in (1,15,25,27,28) else 1)
if '--local' in sys.argv:entries=[e for e in entries if (folder/f"{e[0]}.html").exists()]
print(len(entries),'lessons',flush=True)
with ThreadPoolExecutor(2) as ex:
    rows=[v for v in ex.map(lesson,entries) if v]
(folder/'parsed.json').write_text(json.dumps(rows,ensure_ascii=False),encoding='utf8')
print(len(rows),'with footnotes')


