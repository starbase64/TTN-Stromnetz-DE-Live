const fs=require('fs'),vm=require('vm'),assert=require('node:assert/strict');
const live=JSON.parse(fs.readFileSync('storage-snapshot.json'));
for(const name of ['index','en']){
 const s=fs.readFileSync('assets/'+name+'.html','utf8');
 const parse=s.slice(s.indexOf(" if(k==='gasStorage'){"),s.indexOf(" if(k==='extra'){",s.indexOf(" if(k==='gasStorage'){")));
 const storage=s.slice(s.indexOf('function storage(){'),s.indexOf('function mapScreen()'));
 let direct={};const now=Date.now()/1000;
 const ctx={k:'gasStorage',document:{documentElement:{lang:name==='en'?'en':'de'}},extra:()=>direct,store:0,tabs:()=>'',now:()=>now,head:(a,b)=>a+b,section:String,big:(n,u)=>n+u,esc:String,note:String,fmt:String,graph:()=>'GRAPH',row:(a,b)=>a+b,missing:()=>'MISSING'};
 vm.createContext(ctx);vm.runInContext('function decode(a){'+parse+'}\n'+storage,ctx);
 const sample=v=>ctx.decode({sites:{v:{psw:v}}});
 const web=[now-120,42,40,16.8,0,1.2];
 ctx.D={gasStorage:{v:sample(web)}};
 assert(ctx.storage().includes('16.8 GWh')&&ctx.storage().includes('0 GW'));
 ctx.D.gasStorage.v=sample([now-20000,0,40,0,0,0]);assert(ctx.storage().includes('0%')&&ctx.storage().includes(name==='en'?'three hours':'drei Stunden'));
 direct={pump:[[[now-100,51],[now-60,52]],2,3,52]};assert(ctx.storage().includes('52%')&&ctx.storage().includes('GRAPH'));
 const real=ctx.decode(live);direct={};ctx.D.gasStorage.v=real;console.log(name,'snapshot psw',JSON.stringify(real.psw),'installed',JSON.stringify(real.installed));assert(!ctx.storage().includes('MISSING'));
}
