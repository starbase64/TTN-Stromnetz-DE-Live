const {chromium}=require('playwright');
(async()=>{
 const browser=await chromium.launch({executablePath:process.env.CHROME,args:['--no-sandbox']});
 try{
 for(const name of ['app']){
  for(const file of require('fs').readdirSync('ui')){
   const page=await browser.newPage({viewport:{width:360,height:720}});
   await page.route('http**',r=>r.abort());
   await page.goto('file://'+process.cwd()+'/ui/'+file,{waitUntil:'domcontentloaded'});
   const dock=page.locator('.ttn-bottom-dock'); if(await dock.count()!=1)throw Error(file);
   const bottom=await dock.evaluate(x=>x.getBoundingClientRect().bottom);
   if(Math.abs(bottom-720)>1)throw Error(name+file+' bottom '+bottom);
   await page.evaluate(()=>document.body.style.minHeight='200vh');
   await page.evaluate(()=>scrollTo(0,200));
   await page.waitForFunction(()=>document.querySelector('.ttn-bottom-dock').classList.contains('ttn-hidden'));
   await page.evaluate(()=>scrollTo(0,120));
   await page.waitForFunction(()=>!document.querySelector('.ttn-bottom-dock').classList.contains('ttn-hidden'));
   console.log(name,file,'OK');await page.close();
  }
 }
 }finally{await browser.close()}
})().catch(e=>{console.error(e);process.exit(1)});
