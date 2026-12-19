"""Generate the English asset from the dashboard and checked-in UI glossary."""
from pathlib import Path
import re

assets = Path(__file__).parent / "assets"
from topnav import build_topnav
build_topnav(assets)
pairs = dict(line.split("|", 1) for line in Path(__file__).with_name("en.tsv").read_text().splitlines())
pattern = "|".join(re.escape(key) for key in sorted(pairs, key=len, reverse=True))
# Translate UI phrases in one pass so translations cannot be translated twice.
pattern = r"(?<![A-Za-z])(?:" + pattern + r")(?![A-Za-z])"
for origin, target in [("index.html","en.html"), ("europa.html","europe.html"), ("nachrichten.html","news.html"), ("wetter.html","weather.html")]:
    source = (assets / origin).read_text()
    english = re.sub(pattern, lambda match: pairs[match[0]], source)
    english = english.replace('lang="de"', 'lang="en"').replace("'de-DE'", "'en-GB'").replace("Intl.DisplayNames('de'", "Intl.DisplayNames('en'")
    (assets / target).write_text(english)
