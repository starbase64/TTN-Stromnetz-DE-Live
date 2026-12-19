from pathlib import Path
for name in ('index','en'):
 p=Path('assets')/(name+'.html')
 s=p.read_text()
 def change(old,new):
  global s
  assert s.count(old)==1,old
  s=s.replace(old,new)
 change('gasStorage:10800','gasStorage:900')
 change("  if(!days.length&&!sites.length)throw Error()\n  return {day:days.at(-1),sites}", """  const value=a.sites?.v?.psw
  const psw=Array.isArray(value)&&value.length===6&&value.every(Number.isFinite)&&value[0]>0&&value[0]<=Date.now()/1000+300&&value[1]>=0&&value[1]<=100&&value[2]>0&&value.slice(3).every(n=>n>=0)?value:null
  const fleet=a.fleet?.v
  const installed=Array.isArray(fleet)&&Number.isFinite(fleet[3])&&fleet[3]>0&&Number.isFinite(fleet[0])&&fleet[0]>0?[fleet[0],fleet[3]]:null
  if(!days.length&&!sites.length&&!psw&&!installed)throw Error()
  return {day:days.at(-1),sites,psw,installed}""")
 old=next(l for l in s.splitlines() if l.startswith(' if(!store)return h+(pump?'))
 change(old,''' if(!store){
  const web=D.gasStorage?.v?.psw
  const history=pump?.[0]||[], last=history.at(-1)?.[0]||0
  const useWeb=web&&web[0]>=last
  if(!useWeb&&!last){
   const installed=D.gasStorage?.v?.installed,de=document.documentElement.lang.startsWith('de')
   if(!installed)return h+missing()
   return h+section(head(de?'Installierte Pumpspeicherleistung':'Installed pumped storage power',String(new Date(installed[0]*1000).getUTCFullYear()))+big(fmt(installed[1],2),'GW','mint')+note(de?'Quelle: Energy-Charts. Für den Füllstand liegt kein Modellwert vor.':'Source: Energy-Charts. No fill estimate available.'))
  }
  const t=useWeb?web[0]:last, fill=useWeb?web[1]:pump[3]
  const de=document.documentElement.lang.startsWith('de'), stale=now()-t>=10800
  const stamp=new Date(t*1000).toLocaleString(de?'de-DE':'en-GB',{timeZone:'Europe/Berlin',dateStyle:'short',timeStyle:'short'})
  const values=row(de?'Pumpleistung':'Pumping power',fmt(useWeb?web[4]:pump[1],2)+' GW')+row(de?'Turbinenleistung':'Turbine power',fmt(useWeb?web[5]:pump[2],2)+' GW')
  const energy=useWeb?row(de?'Gespeicherte Energie (Modell)':'Stored energy (model)',fmt(web[3],2)+' GWh')+row(de?'Modellkapazität':'Model capacity',fmt(web[2],1)+' GWh'):''
  const chart=history.length>1&&t-last<10800?graph(history,['#64caff'],[de?'Füllstand':'Fill level'],'%','pump'):''
  return h+section(head(de?'Geschätzter Füllstand':'Estimated fill level',stamp)+big(fmt(fill),'%','mint')+energy+values+chart)+
    (stale?note(de?'Letzter verfügbarer Modellstand · älter als drei Stunden.':'Last available estimate · over three hours old.'):'')+
    note(de?'Deutschland · Modell aus Pump- und Turbinenleistung. Die tatsächlichen Pegel können abweichen.':'Germany · Model based on pumping and turbine power. Actual reservoir levels may differ.')
 }''')
 p.write_text(s)
