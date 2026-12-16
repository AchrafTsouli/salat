"""Vérifie les couples texte/fond communs aux maquettes et à Compose."""
import re
from pathlib import Path

def luminance(code):
    if len(code)==3: code="".join(c*2 for c in code)
    def linear(n):
        x = int(n, 16) / 255
        return x / 12.92 if x <= .04045 else ((x + .055)/1.055)**2.4
    return sum(w * linear(code[i:i+2]) for i, w in zip((0,2,4), (.2126,.7152,.0722)))

def contrast(fg,bg):
    low,high=sorted(map(luminance,[fg,bg]))
    return (high+.05)/(low+.05)

root=Path(__file__).resolve().parent.parent
css=(root/'design/style.css').read_text(encoding='utf8')
kt=(root/'app/src/main/java/com/tsouli/salat/core/designsystem/Theme.kt').read_text(encoding='utf8')
for mode,selector in [('Day','.phone{--bg'),('Night','.dark{--bg')]:
    theme=kt.split('val '+mode+'=')[1].split(')\n\n')[0].split('val Night')[0]
    tokens=dict(re.findall(r'(\w+)=Color\(0xff([0-9a-f]{6})\)',theme))
    tokens.update(dict((name,'ffffff') for name in re.findall(r'(\w+)=Color.White',theme)))
    web=dict(re.findall(r'--(\w+):#(\w+)',css[css.index(selector):].split('}')[0]))
    pairs=[(web[a],web[b]) for a,b in [('sub','bg'),('sub','paper'),('gold','sand'),('a','t'),('ink','bg')]]
    pairs+=[(tokens[a],tokens[b]) for a,b in [('onSurfaceVariant','background'),('onSurfaceVariant','surface'),('onSecondaryContainer','secondaryContainer'),('onPrimaryContainer','primaryContainer'),('onPrimary','primary')]]
    for a,b in pairs:
        assert contrast(a,b)>=4.5,(mode,a,b,contrast(a,b))
    print(mode,len(pairs),'paires, minimum',round(min(contrast(a,b) for a,b in pairs),2))

