from pathlib import Path
from playwright.sync_api import sync_playwright
import shutil
with sync_playwright() as pw:
    browser = pw.chromium.launch(executable_path=shutil.which("google-chrome"), args=["--no-sandbox"])
    for width in (320,384,720):
        for names in (("index","europa","nachrichten","wetter"),("en","europe","news","weather")):
            reference=None
            for index,name in enumerate(names):
                page=browser.new_page(viewport={"width":width,"height":840})
                page.route("http**",lambda route:route.abort())
                page.goto((Path("assets")/(name+".html")).resolve().as_uri(),wait_until="domcontentloaded")
                buttons=page.locator("#ttn-sections button")
                boxes=buttons.evaluate_all("(bs)=>bs.map(b=>{const r=b.getBoundingClientRect();return [r.x,r.y,r.width,r.height].map(Math.round)})")
                assert len(boxes)==4 and buttons.nth(index).get_attribute("aria-current")=="page"
                if reference is None:reference=boxes
                assert boxes==reference,(name,width,boxes,reference)
                page.close()
    browser.close()
