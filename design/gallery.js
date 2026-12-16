const all=Object.keys(views),mvp=all.filter(x=>/^0\.|^1\.|^2\.[1-5]$|^6\.1$|^9\.1$|^10\.[1237]$|^11\.[15]$/.test(x)),featured=['1.1','2.1','3.1','3.2','4.2','6.1','5.1','8.1','9.1'],sets=[featured,mvp,all.slice(0,61),...groups.map((_,i)=>all.filter(x=>x.startsWith(i+'.')))]
const main=document.querySelector('main'),by=x=>document.getElementById(x),g=by('group'),z=by('zoom')
g.innerHTML=['Sélection · 09','MVP · 19','Tous · 61',...groups].map(x=>'<option>'+x+'</option>').join('')
let large=false,states={}
function resize(){let w=innerWidth-32,n=large?1:Math.max(1,Math.floor((w+32)/350)),scale=Math.min(1,(w+32-n*32)/(n*390));document.body.style.setProperty('--scale',scale);document.body.style.setProperty('--w',390*scale+'px')}
function draw(code,state){id=code;s=state;mode=code=='1.1'?'home':['2.1','10.1','12.2'].includes(code)?'compact':'';return views[code].draw()}
function render(){
 main.innerHTML=sets[g.selectedIndex].map(code=>{let v=views[code],j=states[code]||0;return `<article data-code="${code}"><div><b><em>${code}</em>${v.name}</b>${v.variants.length?'<select aria-label="Variante '+code+'">'+['Standard',...v.variants].map((x,i)=>'<option '+(i==j?'selected':'')+'>'+x+'</option>').join('')+'</select>':''}</div>${draw(code,j)}</article>`}).join('')
}
function missing(k){throw Error(k)}
main.onchange=e=>{let a=e.target.closest('article'),code=a.dataset.code;a.lastElementChild.outerHTML=draw(code,states[code]=e.target.selectedIndex)}
g.onchange=()=>{render();scrollTo(0,0)}
by('language').onchange=e=>{ar=!!e.target.selectedIndex;render()}
by('theme').onclick=e=>{dark=!dark;e.target.textContent=dark?'☀  Clair':'☾  Sombre';render()}
z.onclick=()=>{large=!large;z.textContent=large?'Grille':'100 %';resize()}
window.onresize=resize;resize();render()

