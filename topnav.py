"""Build the same section navigation for every localized WebView asset."""
from pathlib import Path
import re

PAGES = ("index.html", "europa.html", "nachrichten.html", "wetter.html")
NAMES = ("Deutschland", "Europa", "Nachrichten", "Wetter")
ACTIONS = ("Region.show(false)", "Region.show(true)", "Region.news()", "Region.weather()")

def build_topnav(assets):
    original = (assets / PAGES[0]).read_text()
    brand = re.search(r'<strong><svg.*?</strong>', original, re.S)[0]
    for index, name in enumerate(PAGES):
        path = assets / name
        page = path.read_text()
        if 'id="ttn-sections"' in page:
            continue
        header = re.search(r'<header>(.*?)</header>', page, re.S)
        if index == 0:
            controls = re.search(r'<div>(.*?)</div>', header[1], re.S)[1]
            page = re.sub(r'<header>.*?</header>\s*<div class="tabs">.*?</div>', '@@HEADER@@', page, count=1, flags=re.S)
        else:
            nav = re.search(r'<nav>.*?</nav>', header[1], re.S)
            controls = re.search(r'<button aria-label="App-Info".*?</button>', nav[0])[0]
            details = header[1][nav.end():]
            page = page[:header.start()] + '<header class="ttn-details">' + details + '</header>' + page[header.end():]
            page = page.replace('<main>', '@@HEADER@@<main>', 1)
            page = re.sub(r" const euButton=document.querySelector\('header nav button:nth-child\(2\)'\).*?euButton.onclick=\(\)=>Region.show\(true\)\n", '', page, count=1, flags=re.S)
        buttons = []
        for n, (label, action) in enumerate(zip(NAMES, ACTIONS)):
            state = ' class="on" aria-current="page"' if n == index else ' onclick="'+action+'"'
            ident = ' id="weatherButton"' if index == n == 3 else ''
            buttons.append('<button'+ident+state+'>'+label+'</button>')
        header_html = '<div id="ttn-top"><header class="ttn-brand">'+brand+'<div class="ttn-tools">'+controls+'</div></header><div id="ttn-sections" role="navigation">' + ''.join(buttons) + '</div></div>'
        page = page.replace('@@HEADER@@', header_html).replace('</style>', '</style><link rel="stylesheet" href="topnav.css">', 1)
        path.write_text(page)
