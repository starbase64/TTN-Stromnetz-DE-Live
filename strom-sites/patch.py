from pathlib import Path
import json,re
sites=json.loads(Path('strom-sites/sites.json').read_text())
assert len(sites)==21
for name in ['index','en']:
 p=Path('assets')/(name+'.html')
 s=p.read_text()
 outline=re.search(r'<g fill="#20394d"[^>]+><path data-code="BW".*?</g>',s)[0]
 assert outline.count('data-code=')==16
 html=s.index('function storage(){')
 helper="""const pumpSites=SITES;
function pumpMap(){
 const de=document.documentElement.lang.startsWith('de');
 const points=pumpSites.map(([name,lat,lon,mw])=>({name,mw,x:112+(lon-5.866)*32.8,y:77+(55.05-lat)*55}));
 const labelPoints=points.slice(0,8).sort((a,b)=>a.x-b.x);
 let lines='',labels='';
 for(let side=0;side<2;side++){
  labelPoints.slice(side*4,side*4+4).sort((a,b)=>a.y-b.y).forEach((p,i)=>{
   const x=side?451:69,y=89+i*136;
   lines+='<path d="M'+p.x+' '+p.y+' L'+x+' '+y+'" stroke="#65caff" opacity=".65"/>';
   const short=p.name.replace(' (Hornbergstufe)','').replace('Waldeck I und II','Waldeck');
   labels+=tag(x,y,esc(short),fmt(p.mw,0)+' MW',130);
  });
 }
 const dots=points.map(p=>'<circle cx="'+p.x+'" cy="'+p.y+'" r="4.3" fill="#65caff" stroke="#132331"/>').join('');
 const svg='<svg style="width:100%;height:auto" role="img" aria-label="'+(de?'Pumpspeicher in Deutschland':'Pumped storage sites in Germany')+'" viewBox="0 0 520 588">OUTLINE'+lines+dots+labels+'</svg>';
 return section(head(de?'Pumpspeicherstandorte':'Pumped storage sites',de?'Nennleistung · Auswahl':'Rated power · selection')+svg+'<button class="pill full" type="button" onclick="showPumpSites()">'+points.length+(de?' Standorte anzeigen':' sites')+' ›</button>');
}
function showPumpSites(){
 let dialog=document.getElementById('pumpSiteDialog');
 if(!dialog){
  const de=document.documentElement.lang.startsWith('de');
  dialog=document.createElement('dialog');dialog.id='pumpSiteDialog';
  dialog.innerHTML=head(de?'Pumpspeicherstandorte':'Pumped storage sites','MW')+pumpSites.map(p=>row(esc(p[0]),fmt(p[3],1)+' MW')).join('')+note(de?'Nennleistung laut Bundesnetzagentur (MaStR und Kraftwerksliste), via StromLive DE · dl-de/by-2-0 · Stand 13.12.2026.':'Rated capacity: Bundesnetzagentur (MaStR and power plant list), via StromLive DE · dl-de/by-2-0 · 13 Dec 2026.')+'<form method="dialog"><button class="pill full">'+(de?'Schließen':'Close')+'</button></form>';
  document.body.appendChild(dialog);
 }
 dialog.showModal();
}
""".replace('SITES',json.dumps(sites)).replace('OUTLINE',outline)
 s=s[:html]+helper+s[html:]
 assert s.count(' if(!store){')==1
 s=s.replace(' if(!store){',' if(!store){\n  h+=pumpMap();')
 assert '.getUTCFullYear()' in s
 s=s.replace('String(new Date(installed[0]*1000).getUTCFullYear())','new Date(installed[0]*1000).toLocaleDateString(de?"de-DE":"en-GB",{year:"numeric",timeZone:"Europe/Berlin"})')
 p.write_text(s)
