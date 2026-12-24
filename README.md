# TTN WorldView

[TTN-Stromnetz-DE-Live-1.51.apk](https://github.com/starbase64/TTN-Stromnetz-DE-Live/releases/download/v1.51/TTN-Stromnetz-DE-Live-1.51.apk) · [TTN-AkkuMonitor-1.38.apk](https://github.com/starbase64/TTN-Stromnetz-DE-Live/releases/download/akku-v1.38/TTN-AkkuMonitor-1.38.apk) · [Änderungsprotokoll](CHANGELOG.md)

An interactive globe for energy, weather, infrastructure, nature and space. We built this Android app using the public datasets, APIs and map geometry credited below. English is the default. Devices whose primary language is German use German. Times refer to Berlin unless marked UTC.

## Prices and exports

Open **Prices** to explore the DE-LU day-ahead wholesale price in euro cents per kWh. Zoom from 1× to 8× and use the arrows to move through the day. Tap the first and last quarter-hour to select an interval. The summary includes both slots and shows their mean, minimum and maximum. Missing slots are flagged and excluded from the statistics. Export the selection to CSV (UTC interval boundaries) or PNG (Berlin time) using Android’s file picker. Choose a runtime from one to four hours to find the cheapest continuous upcoming window in the available prices.

The dashboard also shows generation, demand, frequency, forecasts, weather warnings and storage. Tap a neighbouring country on the flow or trade map for the meaning of its value. Charts distinguish readings, estimates, forecasts and day-ahead prices. Official warning text and geographical names may appear in their original language.

## Deutsch

Eigenständiges Android-Dashboard für das deutsche Stromnetz. Die App verwendet die unten aufgeführten Datenquellen, Schnittstellen und Kartendaten.

Unter **Preise** lässt sich die Kurve bis auf 8× vergrößern. Mit den Pfeilen verschiebst du den Ausschnitt. Tippe die erste und die letzte gewünschte Viertelstunde an. Beide zählen mit. Die App zeigt Durchschnitt, Minimum und Maximum an und kennzeichnet Lücken. CSV und PNG speichern die Auswahl über den Android-Dateidialog. Mit 1 bis 4 Stunden suchst du das günstigste zusammenhängende Zeitfenster. Börsenpreise verstehen sich ohne Netzentgelte und Steuern. Die App verwendet bei deutscher Gerätesprache Deutsch, sonst Englisch. Alle angezeigten Uhrzeiten gelten für Berlin.

## Sources / Quellen

| Source | Contribution / Verwendung |
| --- | --- |
| [StromLive DE](https://stromnetz-live.de/) · [live endpoint](https://stromnetz-live.de/api/live) · [model information](https://stromnetz-live.de/info) | Additional forecasts, control areas, pumped-storage estimates, gas data and the 2026 household-price model / Prognosen, Regelzonen, Speicher und Preismodell. |
| [Fraunhofer ISE Energy-Charts](https://www.energy-charts.info/) · [API](https://api.energy-charts.info/) | Direct requests for generation, load, frequency, day-ahead prices, physical cross-border flows and commercial exchanges / direkter Abruf der Strommarktdaten. Values are grouped and units converted in the app. |
| [Bundesnetzagentur – SMARD](https://www.smard.de/) · [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) | Electricity market data credited in the underlying project / im Ausgangsprojekt genannte Strommarktdaten. The app does not directly query SMARD. |
| [Deutscher Wetterdienst](https://www.dwd.de/DWD/warnungen/warnapp/json/warnings.json) | Official weather alerts / amtliche Wetterwarnungen. |
| [GIE](https://www.gie.eu/) and [ENTSOG](https://www.entsog.eu/) | Upstream gas infrastructure data supplied via StromLive DE / Gasdaten über StromLive DE. |
| [isellsoap/deutschlandGeoJSON](https://github.com/isellsoap/deutschlandGeoJSON) · DIVA-GIS | Simplified state boundaries / vereinfachte Ländergrenzen. |
| [Electricity Maps](https://www.electricitymaps.com/) | Design reference for distinguishing data types and explaining flows / Anregung zur Datenkennzeichnung. No API connection. |

## Europe / Europa

Switch between Germany and Europe at the top. The app remembers your choice. The Europe map covers 28 selected countries and fetches Energy-Charts data directly on the phone as you use the view. Tap a country for details. Coverage counts indicate how many countries contribute to each total. Continental grid frequency is measured in Germany.

Oben zwischen Deutschland und Europa wechseln. Die Europaansicht lädt 28 ausgewählte Länder schrittweise direkt auf dem Handy und merkt sich die Auswahl. Länder antippen für Strommix, Last und zonale Preise. Die Gesamtwerte nennen die jeweils enthaltene Länderzahl. Grundlage ist die Europaansicht des Stromnetz-Home-Assistant-Dashboards 4.1 mit vereinfachten Ländergrenzen von [Natural Earth](https://www.naturalearthdata.com/). Stromdaten stammen von [Fraunhofer ISE Energy-Charts](https://www.energy-charts.info/).

## News / Nachrichten

Open News from Germany or Europe. The app checks six German RSS feeds hourly while the news view is active. Search and filter articles about the grid, solar, plug-in solar, storage, energy markets and policy. English devices translate visible headlines locally with Google ML Kit after the model downloads. German devices show original titles. Links always open the publisher's article in the browser.

Der Nachrichtenbereich entspricht dem Home-Assistant-Dashboard 4.2. Er lädt die RSS-Feeds auf dem Handy, speichert gelesene Feeddaten für Ausfälle und zeigt zu jeder Meldung die Quelle. Die deutsche Ansicht zeigt Originaltitel, die englische übersetzt Überschriften auf dem Gerät.

Sources / Quellen: [pv magazine](https://www.pv-magazine.de/), [Solarserver](https://www.solarserver.de/), [Balkon.Solar](https://balkon.solar/), [Erneuerbare Energien](https://www.erneuerbareenergien.de/), [Bundesnetzagentur](https://www.bundesnetzagentur.de/) (press releases and Große Beschlusskammer).

## Weather and GitHub updates / Wetter und GitHub-Updates

The weather map is based on the Home Assistant dashboard 4.4. It shows model forecasts from [Open-Meteo](https://open-meteo.com/) for 84 reference locations, including clouds, precipitation, wind and solar irradiance. Tap a country or city for the 24-hour outlook. Weather data is rounded and visualised under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Country outlines are based on Natural Earth.

Der Wettertab lädt Open-Meteo direkt auf dem Gerät. Die App prüft beim Öffnen höchstens einmal täglich nach erfolgreicher Prüfung das neueste stabile GitHub-Release. „Updates“ startet die Prüfung jederzeit. Bei einer neueren Version öffnet „APK herunterladen“ den offiziellen GitHub-Download. Anschließend die heruntergeladene Datei öffnen und die Installation in Android bestätigen.

Version 1.4 starts the persistent signing identity. Uninstall earlier test builds once before installing 1.4. Future releases use the same signing identity for in-place updates. Release builds on main require the ANDROID_RELEASE_SIGNING repository secret.

Pinch the weather map to zoom up to 6×. Drag with one finger while zoomed. / Wetterkarte mit zwei Fingern bis auf 6× vergrößern und mit einem Finger verschieben.

[TTN Akku Monitor](https://github.com/starbase64/TTN-Stromnetz-DE-Live/tree/akku-monitor)

## Geologie & Gebirge · Geology & mountains

Die kombinierte Ansicht zeigt Beben, Vulkane und Plattengrenzen. Zeitfilter und Wiedergabe reichen bis 30 Tage zurück. Pulsierende Ringe veranschaulichen Ereignisse und simulieren keine Wellenausbreitung. Der Ticker nennt bis zu zwei starke Beben ab M 5 der letzten 24 Stunden und bis zu zwei gemeldete Eruptionen aus dem Wochenbericht. Daten können verzögert und regional unvollständig sein. Keine Warnanwendung.

The combined view displays earthquakes, volcanoes and plate boundaries. Time filters and playback cover up to 30 days. Animated rings are symbolic. Reports are delayed and incomplete. This is not a warning service.

- [USGS earthquake feeds](https://earthquake.usgs.gov/earthquakes/feed/v1.0/geojson.php) · [Smithsonian Global Volcanism Program, Volcanoes of the World](https://volcano.si.edu/) · [Smithsonian / USGS Weekly Volcanic Activity Report](https://volcano.si.edu/reports_weekly.cfm). Refresh at dashboard data builds. Activity reports cover selected volcanoes.
- [Peter Bird (2003), PB2002 via fraxen](https://github.com/fraxen/tectonicplates) · [ODC-By 1.0](https://opendatacommons.org/licenses/by/1-0/). Simplified segments with modeled relative velocities.
- [GEM Global Active Faults Database](https://github.com/GEMScienceTools/gem-global-active-faults) · [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/) · [reformatted fault data with selected fields](https://starbase64.github.io/TTN-Stromnetz-Live-HA/globe/geo/faults.gz) under the same license.
- Named summits with elevation © OpenStreetMap contributors via [Toposcope](https://github.com/Levan2002/toposcope), [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/). Derived peak data under ODbL 1.0. [Download index](https://starbase64.github.io/TTN-Stromnetz-Live-HA/globe/geo/peaks.json) contains [latitude index, longitude index, count, first five points]. For counts above five, remaining points are at the same base URL under p/{latitude index}_{longitude index}.json. Points contain longitude, latitude, name, elevation in metres and optional German name. Above 8000 m only the 14 independent summits are included. Overview shows a selection, zoom in for detail.

## Statistik und Messdaten · Statistics and observations

- Bevölkerung, Fläche, Lebenserwartung, BIP, Arbeitslosigkeit, Mobilfunk, Internet, Stromzugang und Waldanteil stammen aus den [World Development Indicators](https://data.worldbank.org/) der Weltbank. Die Kontinentwerte summieren die Länder und Gebiete mit Daten für 2024. Länder zeigen das letzte verfügbare Jahr. Bei Grenzfällen gilt die Einteilung von [mledoze/countries](https://github.com/mledoze/countries) (ODbL).
- Für Regionen verwenden wir [Countries States Cities](https://github.com/dr5hn/countries-states-cities-database) (ODbL, unterschiedliche Bezugsjahre), für Deutschland BKG VG250-EW 31.12.2025 © BKG 2026 (bearbeitet, dl-de/by-2-0), für Orte GeoNames (CC BY 4.0). Die abgeleiteten Tabellen stehen [hier](https://github.com/starbase64/TTN-Stromnetz-Live-HA/tree/main/atlas-data) einschließlich der [ODbL-Bedingungen](https://opendatacommons.org/licenses/odbl/1-0/) für stats.json und states.json bereit.
- [Our World in Data](https://ourworldindata.org/) verarbeitet die Daten zu [Süßwasserentnahmen](https://ourworldindata.org/grapher/annual-freshwater-withdrawals), [Strombedarf](https://ourworldindata.org/grapher/electricity-demand), [Gas](https://ourworldindata.org/grapher/gas-consumption-by-country), [Fleischangebot](https://ourworldindata.org/grapher/meat-supply-per-person) und [Produktion](https://ourworldindata.org/grapher/meat-production-tonnes) sowie [reinem Alkohol aus Bier ab 15 Jahren](https://ourworldindata.org/grapher/beer-consumption-per-person). Bier in Litern pro Person laut [Kirin 2024, Tabelle 4](https://www.kirinholdings.com/en/newsroom/release/2025/1222_01.html).
- Betriebszahlen 2025 für Deutschland nach bft (Straßentankstellen), Zentralverband des Deutschen Bäckerhandwerks (Handwerksbetriebe) und FFA (Spielstätten), für Österreich nach WKO (öffentliche Tankstellen und Kinos). Schweiz und optionale Länderabfragen zählen © OpenStreetMap-Mitwirkende, ODbL, über Overpass (amenity=fuel, shop=bakery, amenity=cinema). Je nach Erfassung sind Lücken und Mehrfachzählungen möglich. Stand der Tabellen 24.12.2026.
- [Umweltbundesamt](https://luftdaten.umweltbundesamt.de/) und Messnetze der Länder. [Hamburg Traffic Lights](https://suche.transparenz.hamburg.de/dataset/traffic-lights-data-hamburg5), Freie und Hansestadt Hamburg, dl-de/by-2-0. [NDW](https://opendata.ndw.nu/planningsfeed_brugopeningen.xml.gz) liefert niederländische Brückenmeldungen. Zeitfenster können sich ändern. Keine Navigationshilfe.
- Ozeane nach [Bongiovanni et al.](https://nora.nerc.ac.uk/id/eprint/530930/), Five Deeps, Fächerecholot. Seen nach Great Baikal Trail, FAO, IGKB, INRA und Environmental Fluid Mechanics 21 (2021), 305–316. Die Markierung ≈ bezeichnet eine ungefähre Lage.

## Weltkarte 1.44

[Quellen, Bearbeitungen und Lizenzen der Weltkarte](https://github.com/starbase64/TTN-Stromnetz-Live-HA#astronomie) · [Regionalstatistik](https://github.com/starbase64/TTN-Stromnetz-Live-HA#regionale-statistik) · [Tierwanderungen](https://github.com/starbase64/TTN-Stromnetz-Live-HA#tierwanderungen) · [Katastrophen](https://github.com/starbase64/TTN-Stromnetz-Live-HA#katastrophen). Keine Warn-App.

[Stromflussquellen und Lizenzen](https://github.com/starbase64/TTN-Stromnetz-Live-HA#grid-437) · Brasilien zeigt archivierte Stundenmittel. Nicht freigegebene Direktabrufe wurden deaktiviert.

[Diagnose und Exportformat](https://github.com/starbase64/TTN-Stromnetz-Live-HA#diagnose--4380) · Encrypted export uses TweetNaCl.js 1.0.3 (public domain).

## European grid data · Europäische Stromdaten

- [Elia Open Data](https://opendata.elia.be/pages/licence/) · [ODS160](https://opendata.elia.be/explore/dataset/ods160/) und [ODS057](https://opendata.elia.be/explore/dataset/ods057/) · [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Physikalische Grenzflüsse (MW, abgeschlossene Viertelstunden, positiv aus Belgien). Frequenz im belgischen Netz, 10-Sekunden-Werte, letzter verfügbarer Messtag mit Publikationsverzug.
- Source: Energinet ([www.energidataservice.dk](https://www.energidataservice.dk/tso-electricity/ElectricityProdex5MinRealtime)) · [Nutzungsbedingungen](https://www.energidataservice.dk/terms-and-conditions) · [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Vorläufige Messwerte in MW je fünf Minuten. Positiv nach Dänemark. DK1 und DK2 für Schweden und Deutschland zeitgleich summiert. Bornholm bereits enthalten. Keine internen Flüsse über den Großen Belt.
- [Volton Technology OÜ (2026), Estonia grid frequency](https://public-data.volton.energy/grid-frequency/) · Elering via Volton · [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Fünf-Minuten-Mittel im kontinentaleuropäischen Verbund, stündlich veröffentlicht. Bis sieben Tage Verlauf. Alle drei Quellen werden nach Messzeit gefiltert, formatiert und grafisch aufbereitet. Je Länderpaar gilt die neueste verfügbare Meldung.

### Monde in Großansicht · Moon close-ups

Unter Mars, Jupiter, Saturn, Uranus oder Neptun „Monde · Großansicht“ auswählen oder in der Systemansicht einen Mond antippen. Die Pfeile wechseln zum benachbarten Eintrag im Katalog. Alle Modelle verwenden eine Kugel und eine illustrative Drehgeschwindigkeit. Schwerkraft, Fluchtgeschwindigkeit und Dichte sind Näherungen aus GM und mittlerem Radius. Ohne Bildkarte zeigt die App ein Koordinatengitter. Fehlende Bildbereiche in den Mosaiken sind keine Aussagen über die Bodenfarbe.

- Courtesy NASA/JPL-Caltech/USGS · Viking and Voyager image mosaics from JPL Solar System Simulator, resized to 1024 × 512. [Mars](https://maps.jpl.nasa.gov/tmaps/mars.html) · [Jupiter](https://maps.jpl.nasa.gov/tmaps/jupiter.html) · [Saturn](https://maps.jpl.nasa.gov/tmaps/saturn.html) · [Uranus](https://maps.jpl.nasa.gov/tmaps/uranus.html) · [Neptune](https://maps.jpl.nasa.gov/tmaps/neptune.html) · [JPL Image Use Policy](https://www.jpl.nasa.gov/jpl-image-use-policy/).
- Titan · [PIA14908](https://science.nasa.gov/resource/map-of-titan-april-2011/) · NASA/JPL-Caltech/Space Science Institute · Cassini, cropped to map frame and resized.
- [JPL satellite physical parameters](https://ssd.jpl.nasa.gov/sats/phys_par/) · [JPL mean orbital elements](https://ssd.jpl.nasa.gov/sats/elem/).

### Webcams · Camera data

Kamerabilder werden erst nach Auswahl geladen. Externe Links führen zu den jeweiligen Anbietern. Die Zahlen in den Gruppen zählen Einträge, zu denen auch regionale Karten und aufgezeichnete Zugfahrten gehören. Die Kameraansichten können verzögert oder offline sein. Keine Gewähr für Aktualität oder Vollständigkeit.

Images are fetched on demand. Map clusters count entries including regional portals and recorded rail journeys. Images may be delayed or offline. Locations are approximate.

- Source: [Fintraffic / digitraffic.fi](https://www.digitraffic.fi/en/road-traffic/), [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Station records filtered by status, names reformatted, directions grouped. Images unchanged. [Terms and disclaimers](https://www.digitraffic.fi/en/terms-of-service/).
- Contains information from [LTA Traffic Images (API) · data.gov.sg](https://data.gov.sg/datasets/d_6cdb6b405b25aaaacbaf7689bcc6fae0/view) under the [Singapore Open Data Licence](https://data.gov.sg/open-data-licence). Camera times shown in UTC.
- [www.foto-webcam.eu](https://www.foto-webcam.eu/webcam/infos/) · Linked 16:9 images. Click each image to open its original page.
