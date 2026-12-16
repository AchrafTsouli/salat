from pathlib import Path
import json,re
root=Path(__file__).resolve().parents[1]
data=json.loads((root/'.cache/hisn/parsed.json').read_text(encoding='utf8'))
# The wording and hadith notes come from the author's site. Never extrapolate a count to a compound prayer.
repeats={1111:10,1116:3,1120:4,1122:3,1123:7,1126:3,1127:3,1131:100,1132:10,1133:100,1134:3,1136:100,1137:3,1138:10,1139:3}
valid=[]
for d in data:
    if re.search(r'[\ue000-\uf8ff\ufffd]|Continue reading',d['text']):continue
    if re.search(r'۝|\[[^\]]*?:\s*[0-9]',d['text']):continue
    d['repeats']=repeats.get(d['id'],1)
    valid.append(d)
assert len({d['id'] for d in valid})==len(valid)
assert all(d['text'] and d['refs'] for d in valid)
assert all(any(d['category']==n for d in valid) for n in [1,25,27,28])
labels=next(d['text'] for d in valid if d['id']==1108).split('، ')
# Exact substrings of entry 1108, without connecting conjunctions or its count.
sequence=[labels[0],labels[1][1:],labels[2][1:].split(' ثلاث')[0]]
for label in sequence:
    assert label in next(d['text'] for d in valid if d['id']==1108)
for key,obj in [('hisn',valid),('sequence',sequence)]:
    (root/f'app/src/main/assets/{key}.json').write_text(json.dumps(obj,ensure_ascii=False),encoding='utf8')
print(len(valid),'entries',len(set(d['category'] for d in valid)),'categories')
