const {chromium}=require('playwright');
(async()=>{
 const b=await chromium.launch({executablePath:process.env.CHROME,args:['--no-sandbox']});
 try{
 for(const name of ['index','en']){
  const p=await b.newPage({viewport:{width:360,height:720}});
  await p.route('http**',r=>r.abort());
  await p.goto('file://'+process.cwd()+'/ui/'+name+'.html');
  await p.evaluate(()=>{tab=4;store=0;render()});
  const map=p.locator('svg[aria-label*="Pumpspeicher"],svg[aria-label*="Pumped storage"]');
  if(await map.locator('circle').count()!==21 || await map.locator('text').count()!==16)throw Error('map '+name);
  await p.getByRole('button',{name:/21 (Standorte|sites)/}).click();
  const dialog=p.locator('#pumpSiteDialog[open]');
  if(await dialog.locator('.entry').count()!==21||!await dialog.getByText('Rönkhausen',{exact:true}).isVisible())throw Error('list '+name);
  await dialog.getByRole('button').click();if(await dialog.count())throw Error('close');
  await p.close();
 }
 }finally{await b.close()}
})().catch(e=>{console.error(e);process.exit(1)});
