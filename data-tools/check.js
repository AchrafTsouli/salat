// node check.js book:num ...  → prints the hadith text (Muslim numbers = Fuad Abd al-Baqi numbering)
const fs=require('fs'),path=require('path');const cache={};
const strip=s=>s.replace(/[ً-ْٰ]/g,'');
for(const ref of process.argv.slice(2)){const [b,n]=ref.split(':');
 cache[b]??=JSON.parse(fs.readFileSync(path.join(__dirname,'.cache','hadith',`ara-${b}.json`),'utf8')).hadiths;
 const hs=cache[b].filter(h=>Math.floor(Number(h.arabicnumber))==Number(n));
 console.log(ref+' → '+(hs.length?strip(hs[0].text).replace(/\s+/g,' ').slice(0,330):'NOT FOUND'));}
