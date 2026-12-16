// Génère une planche autonome utilisable hors connexion.
const fs = require('node:fs')
const read = f => fs.readFileSync(__dirname+'/'+f,'utf8')
let css = read('style.css').replace(/url\((assets\/[^)]+)\)/g,(_,file)=>
  'url(data:font/woff2;base64,'+fs.readFileSync(__dirname+'/'+file).toString('base64')+')')
let result = read('index.html').replace('<link rel="stylesheet" href="style.css">',()=>'<style>'+css+'</style>')
  .replace(/<script src="([^"]+)"><\/script>/g,(_,file)=>'<script>'+read(file)+'</script>')
let credits=['manrope','noto-sans-arabic','lucide'].map(n=>read('assets/'+n+'.txt')).join('\n')
fs.writeFileSync(__dirname+'/Salat.html',result+'\n<!--\n'+credits+'\nKFGQPC Uthmanic Hafs 1 ver. 18 · King Fahd Complex\nhttps://github.com/quran/quran.com-frontend-next/blob/master/public/fonts/quran/hafs/uthmanic_hafs/UthmanicHafs1Ver18.woff2\n-->')
