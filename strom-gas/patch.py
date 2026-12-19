from pathlib import Path
for name in ('index','en'):
 p=Path('assets')/(name+'.html')
 s=p.read_text()
 def change(old,new):
  global s
  assert s.count(old)==1,old
  s=s.replace(old,new)
 change('trade:600,extra:900','trade:600,extra:900,gasStorage:10800')
 change(" if(k==='extra'){",""" if(k==='gasStorage'){
  const days=(a.gasDE?.v||[]).filter(r=>Array.isArray(r)&&/^\\d{4}-\\d{2}-\\d{2}$/.test(r[0])&&Number.isFinite(r[1])&&r[1]>=0&&r[1]<=100).sort((a,b)=>a[0].localeCompare(b[0]))
  const sites=(a.sites?.v?.reservoirs||[]).filter(r=>Array.isArray(r)&&typeof r[0]==='string'&&Number.isFinite(r[3])&&r[3]>=0&&r[3]<=100)
  if(!days.length&&!sites.length)throw Error()
  return {day:days.at(-1),sites}
 }
 if(k==='extra'){""")
 change(' return h+(gas?section(',''' const snapshot=D.gasStorage?.v,day=snapshot?.day
 const english=document.documentElement.lang.startsWith('en')
 let report=day?section(head(english?'Gas storage · Germany':'Gasspeicher · Deutschland',esc(day[0]))+big(fmt(day[1],2),'%','mint')+note('Bundesnetzagentur / AGSI+')):''
 if(snapshot?.sites?.length)report+=section(head(english?'Storage sites':'Speicherstandorte',english?'Gas day':'Gastag')+snapshot.sites.map(r=>row(esc(r[0])+(r[6]?' · '+esc(String(r[6])):''),fmt(r[3],1)+' %')).join(''))
 return h+report+(gas?section(''')
 change('+gasRows():missing())',"+(snapshot?.sites?.length?'':gasRows()):(report?'':missing()))")
 s=s.replace('errors.length===7','errors.length===Object.keys(intervals).length')
 p.write_text(s)
