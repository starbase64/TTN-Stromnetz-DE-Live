from pathlib import Path
import base64,zipfile,re
def sub(s,old,new):
 assert s.count(old)==1,old
 return s.replace(old,new)
def patch(s,name):
 if name in ('index','en'):handler='()=>wake(true)'
 elif name in ('europa','europe'):
  s=sub(s,'async function refresh(){','async function refresh(force=false){')
  s=sub(s,'if(t-(attempt[id]||0)>1200)','if(force===true||t-(attempt[id]||0)>1200)')
  s=sub(s,'if(t-(attempt.fr||0)>120)','if(force===true||t-(attempt.fr||0)>120)')
  handler='()=>refresh(true)'
 elif name in ('news','nachrichten'):
  s=sub(s,'async function refresh(){','async function refresh(force=false){')
  s=sub(s,'||data&&now-data.at<3600','||force!==true&&data&&now-data.at<3600')
  handler='()=>refresh(true)'
 else:
  s=sub(s,'let due={},reading=false','let retryAfter=0,due={},reading=false')
  s=sub(s,'async function read(){','async function read(force=false){')
  s=sub(s,'if(document.hidden||reading)return','if(document.hidden||reading||Date.now()<retryAfter)return')
  s=sub(s,'if(due[i]>Date.now())continue','if(force!==true&&due[i]>Date.now())continue')
  s=sub(s,'if(res.status===429){','if(res.status===429){retryAfter=Date.now()+Math.max(300,Number(res.headers.get("Retry-After"))||0)*1000;')
  s=sub(s,'renderWeather();read();setInterval','window.ttnReadWeather=()=>read(true);renderWeather();read();setInterval')
  handler='()=>window.ttnReadWeather()'
 end='</body>' if '</body>' in s else '</html>'
 return sub(s,end,'<script>window.ttnPullRefresh='+handler+';\n'+Path('strom-pull/pull.js').read_text()+'</script>'+end)
with zipfile.ZipFile('previous.apk') as src,zipfile.ZipFile('unsigned.apk','w') as dst:
 count=0
 for f in src.infolist():
  if re.match(r'META-INF/(MANIFEST.MF|[^/]+\.(RSA|SF|EC|DSA))$',f.filename,re.I):continue
  data=src.read(f)
  if f.filename=='AndroidManifest.xml':data=base64.b64decode(Path('strom-pull/manifest.b64').read_text())
  if f.filename.startswith('assets/') and f.filename.endswith('.html'):
   data=patch(data.decode(),Path(f.filename).stem).encode();count+=1
   out=Path('ui')/Path(f.filename).name;out.parent.mkdir(exist_ok=True);out.write_bytes(data)
  dst.writestr(f,data)
 assert count==8
