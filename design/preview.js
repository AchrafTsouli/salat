// Coordonnées de démonstration de Casablanca
const rad=Math.PI/180, lat=33.5731*rad,kaaba=21.4225*rad,delta=(39.8262+7.5898)*rad
const bearing=Math.atan2(Math.sin(delta),Math.cos(lat)*Math.tan(kaaba)-Math.sin(lat)*Math.cos(delta))/rad
const distance=6371*Math.acos(Math.sin(lat)*Math.sin(kaaba)+Math.cos(lat)*Math.cos(kaaba)*Math.cos(delta))
function unit(value,fr,arabic){
 const n=value.toLocaleString(ar?'ar-MA-u-nu-latn':'fr-FR',{maximumFractionDigits:1})
 return '<bdi dir="ltr">'+n+' '+t(fr,arabic)+'</bdi>'
}
const angleLabel=()=>unit(bearing,'°','°')
const morning=time=>time>=times[0]&&time<times[3]
function duration(name,v,min,max){
 return flex(tr(name),unit(v,'min','دقيقة'))+'<input type="range" style="width:100%;accent-color:var(--a)" aria-label="'+tr(name)+'" min="'+min+'" max="'+max+'" value="'+v+'" oninput="this.previousElementSibling.lastElementChild.outerHTML=unit(+this.value,\'min\',\'دقيقة\')">'
}
function alertIcon(i){
 const name=pr()[i]+' · '+tr(['Adhan|أذان','','Adhan|أذان','Notification|إشعار','Adhan|أذان','Muet|صامت'][i])
 return '<button style="border:0;padding:6px" aria-label="'+name+'" data-prayer="'+i+'">'+I(['volume-2','','volume-2','bell','volume-2','volume-x'][i],18)+'</button>'
}
document.querySelector('#sky').onchange=()=>render()
document.addEventListener('click',e=>{
 const target=e.target.closest('[data-prayer]')
 if(target){
  let i=+target.dataset.prayer
  let dialog=document.createElement('dialog')
  dialog.style='padding:0;border:none;border-radius:25px;--scale:.8'
  document.body.append(dialog)
  dialog.innerHTML=draw('2.3',0).replaceAll(pr()[3],pr()[i]).replace('17:10',times[i]).replace(tabs('Adhan/Notification/Muet|أذان/إشعار/صامت'),tabs('Adhan/Notification/Muet|أذان/إشعار/صامت',i==5?2:i==3?1:0))
  dialog.onclick=()=>dialog.close()
  dialog.onclose=()=>dialog.remove()
  dialog.showModal()
 }
})
