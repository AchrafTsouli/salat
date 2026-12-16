// Verifies every hadith reference of assets/guides.json: it exists in hadith.sqlite and contains
// the expected keyword (diacritics ignored). Muslim numbers use the Fuad Abd al-Baqi numbering.
const fs=require('fs'),path=require('path');const {DatabaseSync}=require('node:sqlite');
const root=path.join(__dirname,'..','app','src','main','assets');
const db=new DatabaseSync(path.join(root,'hadith.sqlite'),{readOnly:true});
const strip=s=>s.replace(/[ً-ْٰـ]/g,'').replace(/[أإآٱ]/g,'ا');
const g=JSON.parse(fs.readFileSync(path.join(root,'guides.json'),'utf8'));let bad=0,n=0;
for(const guide of g.guides)for(const st of guide.steps)for(const e of st.ev){if(!e.h)continue;n++;
  const [b,num]=e.h.split(':');
  const row=db.prepare("select h.text from hadith h join book k on k.id=h.book where k.key=? and h.ref=? order by h.id limit 1").get(b,num);
  if(!row){console.log('MISSING',e.h);bad++;continue}
  if(!strip(row.text).includes(strip(e.k))){console.log('KEYWORD',e.h,e.k);bad++}}
console.log(n,'refs,',bad,'problems');process.exit(bad?1:0);
