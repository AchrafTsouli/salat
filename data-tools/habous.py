import json, urllib.request
from pathlib import Path
root=Path(__file__).resolve().parent.parent
dest=root/"prayer-engine/src/test/resources/habous.csv"
dest.parent.mkdir(parents=True,exist_ok=True)
codes=[1,58,81,104,14,117,31]
with dest.open("w",encoding="utf8") as out:
    for m in (10,11,12):
        p=root/f'.cache/{m}.js'
        p.parent.mkdir(exist_ok=True)
        if not p.exists():
            urllib.request.urlretrieve(f'https://www.habous.gov.ma/data/horaires-2026-{m}.js',p)
        d=json.JSONDecoder().raw_decode(p.read_text(encoding="utf8").split('.push(')[1])[0]
        assert (d['annee'],d['mois'],d['fuseau'])==(2026,m,'GMT')
        for code in codes:
            city=next(x for x in d['villes'] if x['c']==code)
            for day,hours in enumerate(city['h'],1):
                assert len(hours)==6
                print(f'2026-{m}-{day:02}',code,*hours,sep=',',file=out)
