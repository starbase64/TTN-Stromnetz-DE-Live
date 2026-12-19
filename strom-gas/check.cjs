const fs=require('fs'), vm=require('vm'), assert=require('node:assert/strict');
const live=JSON.parse(fs.readFileSync('storage-snapshot.json'));
for(const name of ['index','en']){
 const s=fs.readFileSync('assets/'+name+'.html','utf8');
 const parse=s.slice(s.indexOf(" if(k==='gasStorage'){"),s.indexOf(" if(k==='extra'){",s.indexOf(" if(k==='gasStorage'){")));
 const storage=s.slice(s.indexOf('function storage(){'),s.indexOf('function mapScreen()'));
 const ctx={k:'gasStorage',document:{documentElement:{lang:name==='en'?'en':'de'}},extra:()=>({}),store:1,tabs:()=>'',head:(a,b)=>a+b,section:String,big:(n,u)=>n+u,esc:String,note:String,fmt:String,row:(a,b)=>a+b,missing:()=>'MISSING'};
 vm.createContext(ctx);
 vm.runInContext('function decode(a){'+parse+'}\n'+storage,ctx);
 for(const sample of [live,{gasDE:{v:[['2026-01-01',0]]}},{sites:{v:{reservoirs:[['Site',51,9,10,1,0.1,'2026-01-01']]}}}]){
  const decoded=ctx.decode(sample);ctx.D={gasStorage:{v:decoded}};
  const html=ctx.storage();assert(!html.includes('MISSING'));
  if(decoded.day)assert(html.includes(decoded.day[0])&&html.includes(String(decoded.day[1])+'%'));
 }
 console.log(name,'live national gas day',ctx.decode(live).day,'sites',ctx.decode(live).sites.length);
}
