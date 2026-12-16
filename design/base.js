let ar=false,dark=false,s=0,id='',mode='',serial=0
const t=(f,a)=>ar?a:f, tr=x=>x?.includes?.('|')?x.split('|')[+ar]:x,
each=(n,fn)=>Array.from({length:n},(_,i)=>fn(i)).join(''),
D=(c,x,css='')=>`<div class="${c}" style="${css}">${x}</div>`,
I=(k,n=21)=>k?`<svg class="${/left|right/.test(k)?'flip':''}" width="${n}" height="${n}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">${icons[k]||missing(k)}</svg>`:'',
flex=(a,b)=>D('flex',(String(a).includes('<')?a:'<span>'+a+'</span>')+(String(b).includes('<')?b:'<span>'+b+'</span>')),mid=(x,css)=>D('mid center',x,css),h=x=>`<h2>${tr(x)}</h2>`,title=x=>`<h1>${tr(x)}</h1>`,sub=x=>D('sub',tr(x)),p=x=>`<p>${tr(x)}</p>`,
card=x=>D('card',x),hero=(x,css)=>D('hero',x+scene(),css),pill=(x,c='active')=>`<span class="pill ${c}">${tr(x)}</span>`,bubble=(k,c='')=>D('bubble '+c,I(k)),btn=(x,k='',c='')=>D('btn '+c,I(k)+tr(x)),tabs=(x,j=0)=>D('tabs',tr(x).split('/').map((v,i)=>D(i==j?'sel':'',v)).join('')),
section=(x,y='')=>D('flex section',`<h3>${tr(x)}</h3>`+D('a',tr(y),'font-size:12px')),
check=b=>`<span class="check ${b?'on':''}">${b?I('check',16):''}</span>`,toggle=b=>D('toggle '+(b?'on':''),''),
row=(k,x,y='',end=I('chevron-right',17),c='')=>D('row '+c,(k?.startsWith('<')?k:k?bubble(k):'')+D('grow',tr(x)+(y?sub(y):''))+D('mini',end)),
list=(...x)=>D('card list',x.join('')),rows=(a)=>list(...a.map(v=>row(...v))),bar=n=>D('bar',D('','','width:'+n+'%')),
q=(x,n=27)=>D('q',x,'font-size:'+n+'px'),ring=(x,n)=>D('ring',mid(x),'--p:'+n+'%'),empty=(k,x,y='',b='')=>mid(D('bubble',I(k,39),'width:88px;height:88px;border-radius:32px')+h(x)+p(y)+(b?btn(b):''),'padding:130px 16px 0'),
actions=(keys)=>D('actions',keys.split(' ').map(k=>k[0]=='*'?D('bubble on',I(k.slice(1),28),'width:60px;height:60px;border-radius:50%'):I(k,23)).join('')),
logo=(n=96)=>`<svg class="logo" width="${n}" height="${n}" viewBox="0 0 100 100" fill="none" stroke="currentColor" stroke-width="3">${each(4,i=>`<rect x="21" y="21" width="58" height="58" rx="13" transform="rotate(${i*22.5} 50 50)"/>`)}<path fill="currentColor" stroke="none" d="M54 28A22 22 0 1 0 72 56A19 19 0 0 1 54 28M62 31q0 10 10 11-10 1-10 11-1-10-10-11 9-1 10-11"/></svg>`,
scene=()=>{let a=++serial,sky=id=='2.4'&&s==2?0:document.querySelector('#sky').selectedIndex
let [left,right,y]=[['#253967','#ed9daf',113],['#10516c','#75cfe5',48],['#064e50','#eeba64',96],['#612f47','#ff8245',119],['#101932','#354575',60]][sky];return `<svg class="scene" viewBox="0 0 360 190"><defs><linearGradient id="g${a}"><stop offset=".44" stop-color="${left}"/><stop offset="1" stop-color="${right}"/></linearGradient><g id="m${a}"><path d="M0 126V52l-3-5h4V35l4-13 4 13v12h4l-3 5v74"/><path fill="#ffc989" d="M4 39h2v7H4zm0 21h2v12H4z"/></g></defs>
<path fill="url(#g${a})" d="M0 0h360v190H0z"/><g fill="#ffe6b2">${each(sky===4?48:sky===0?19:0,i=>`<circle cx="${150+i*37%208}" cy="${12+i*29%83}" r="${i%3*.45+.4}" />`)}<circle cx="275" cy="${y}" r="68" opacity=".08"/><circle cx="275" cy="${y}" r="53" opacity=".14"/><circle cx="275" cy="${y}" r="32" fill="#ffdb9b"/>${sky===4?'<circle cx="285" cy="52" r="29" fill="#303e67"/>':''}</g>
<path fill="#53968a" d="M0 190Q85 170 144 148T247 127L360 79V190"/><path fill="#28796f" d="M0 190Q120 130 220 151T360 125V190"/>
<g fill="#0a514e"><use href="#m${a}" x="322" y="19"/><use href="#m${a}" x="228" y="44"/><path d="M210 170v-23h30v-11h10c-4-22 17-24 25-38 8 14 29 16 25 38h9v10h39v34"/><path stroke="#0a514e" d="M275 104V89"/><path d="M275 84a5 5 0 1 0 6 5 5 5 0 0 1-6-5"/></g>
<g fill="#ffd695">${each(7,i=>`<path d="M${251+i*7.4} 159v-12q2-7 4 0v12"/>`)}</g>
<path fill="#083f40" d="M0 178Q72 182 127 167T254 162Q315 170 360 140V190H0z"/><path fill="none" stroke="#194c49" stroke-width="1.4" d="M196 80q4-1 7 3 1-5 7-6m-26 18q4-1 6 2 2-4 6-4"/></svg>`}
const groups=['Démarrage','Accueil','Prières','Coran','Adhkar et douas','Tasbih','Qibla','Calendrier','Ramadan','Plus','Réglages','Widgets et Android','Système visuel'],
views={},add=(code,name,variants,draw)=>views[code]={name,variants:variants?variants.split(','):[],draw},
navNames='Accueil/Prières/Coran/Adhkar/Plus|الرئيسية/الصلاة/القرآن/الأذكار/المزيد',
nav=j=>`<nav>${tr(navNames).split('/').map((x,i)=>D('tile '+(j==i?'active':''),bubble(['house','sun','book-open','moon-star','layout-grid'][i])+x)).join('')}</nav>`,
screen=(x,y='',j=-1,k='')=>{let full=mode.includes('full')||mode.includes('wall')
return `<div dir="${ar?'rtl':'ltr'}" lang="${ar?'ar':'fr'}" class="phone ${(dark||mode.includes('night'))&&!mode.includes('light')?'dark ':''}${mode}">`+(full?scene():'')+D('status','14:32'+D('',I('signal',16)+I('wifi',16)+I('battery-full',19)))+(x?D('top',(j<0?I('arrow-left'): '')+'<b>'+tr(x)+'</b>'+k):'')+D('content',y)+(j>=0?nav(j):'')+'</div>'},
city='Casablanca|الدار البيضاء',date='Lundi 9 mars 2026|الاثنين 9 مارس 2026',hij='20 Ramadan 1447|20 رمضان 1447',day='Lundi 4 mai 2026|الاثنين 4 مايو 2026',lunar='17 Dhou al-Qiʿda 1447|17 ذو القعدة 1447',
pr=()=>tr('Fajr/Chourouq/Dohr/Asr/Maghrib/Icha|الفجر/الشروق/الظهر/العصر/المغرب/العشاء').split('/'),times=['05:03','06:41','13:29','17:10','20:19','21:45'],sun=['moon-star','sunrise','sun','cloud-sun','sunset','moon'],
week=()=>tr('Lu/Ma/Me/Je/Ve/Sa/Di|ن/ث/ر/خ/ج/س/ح').split('/'),verse='فَإِنَّ مَعَ ٱلْعُسْرِ يُسْرًا',ref='Ach-Charh · 94:5|الشرح · 94:5',
verseCard=()=>card(flex(D('a mini',I('book-open',17)+tr('Verset du jour|آية اليوم')),I('bookmark',18))+q(verse,30)+D('center',sub(ref))),
prList=()=>list(...pr().map((x,i)=>row(sun[i],x,'',`<b style="font-size:18px">${times[i]}</b> &nbsp;`+(i===1?'':alertIcon(i))+(i==1?'<span style="width:24px"></span>':check(i===0)),i==2?'active':''))),
daily=(n=2)=>D('week',each(5,i=>D('tile',check(i<n)+pr()[[0,2,3,4,5][i]]))),
locationLine=()=>D('mini',I('map-pin',18)+tr(city)+I('chevron-down',16)),
counter=(x='Asr|العصر',v='17:10',d='02:38:00')=>hero(D('label',tr(x.startsWith('Iftar')?'Rupture du jeûne|موعد الإفطار':'Prochaine prière|الصلاة القادمة'))+h(x)+D('big',v)+pill(I('timer',16)+d),'min-height:195px'),
tile=(k,x)=>D('tile',bubble(k)+tr(x)),grid=a=>D('grid',a.map(v=>tile(...v)).join('')),
slider=n=>D('flex',I('volume-1')+D('grow',bar(n))+I('volume-2')),
days=()=>D('week',week().map((x,i)=>D('tile '+(i===0?'on':''),x+'<b>'+(4+i)+'</b>','padding:9px 0;border-radius:15px')).join(''))


