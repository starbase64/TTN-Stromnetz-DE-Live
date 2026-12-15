# TTN Stromnetz DE Live

[Download Android APK / Android-APK herunterladen](https://github.com/starbase64/TTN-Stromnetz-DE-Live/releases/download/v1.5/TTN-Stromnetz-DE-Live-1.5.apk) · Version 1.5 · Signed release / Signierte Version

An independent Android dashboard for the German electricity grid, inspired by **StromLive DE**, the energy dashboard developed by **Mikhail Solovev from Chemnitz**. We built this Android app using the existing dashboard concept, public datasets, APIs and map geometry credited below. English is the default. Devices whose primary language is German use German. All times on screen refer to Berlin.

## Prices and exports

Open **Prices** to explore the DE-LU day-ahead wholesale price in euro cents per kWh. Zoom from 1× to 8× and use the arrows to move through the day. Tap the first and last quarter-hour to select an interval. The summary includes both slots and shows their mean, minimum and maximum. Missing slots are flagged and excluded from the statistics. Export the selection to CSV (UTC interval boundaries) or PNG (Berlin time) using Android’s file picker. Choose a runtime from one to four hours to find the cheapest continuous upcoming window in the available prices.

The dashboard also shows generation, demand, frequency, forecasts, weather warnings and storage. Tap a neighbouring country on the flow or trade map for the meaning of its value. Charts distinguish readings, estimates, forecasts and day-ahead prices. Official warning text and geographical names may appear in their original language.

## Deutsch

Eigenständiges Android-Dashboard für das deutsche Stromnetz. Die Grundidee stammt von **Mikhail Solovev aus Chemnitz**, dem Entwickler von **StromLive DE**. Für die Android-App haben wir auf diesem Dashboard-Konzept aufgebaut und die unten aufgeführten vorhandenen Datenquellen, Schnittstellen und Kartendaten verwendet.

Unter **Preise** lässt sich die Kurve bis auf 8× vergrößern. Mit den Pfeilen verschiebst du den Ausschnitt. Tippe die erste und die letzte gewünschte Viertelstunde an. Beide zählen mit. Die App zeigt Durchschnitt, Minimum und Maximum an und kennzeichnet Lücken. CSV und PNG speichern die Auswahl über den Android-Dateidialog. Mit 1 bis 4 Stunden suchst du das günstigste zusammenhängende Zeitfenster. Börsenpreise verstehen sich ohne Netzentgelte und Steuern. Die App verwendet bei deutscher Gerätesprache Deutsch, sonst Englisch. Alle angezeigten Uhrzeiten gelten für Berlin.

## Sources / Quellen

| Source | Contribution / Verwendung |
| --- | --- |
| [StromLive DE](https://stromnetz-live.de/) · [live endpoint](https://stromnetz-live.de/api/live) · [model information](https://stromnetz-live.de/info) | Original dashboard concept, additional forecasts, control areas, pumped-storage estimates, gas data and the 2026 household-price model / Dashboard-Grundidee, Prognosen, Regelzonen, Speicher und Preismodell. |
| [Fraunhofer ISE Energy-Charts](https://www.energy-charts.info/) · [API](https://api.energy-charts.info/) | Direct requests for generation, load, frequency, day-ahead prices, physical cross-border flows and commercial exchanges / direkter Abruf der Strommarktdaten. Values are grouped and units converted in the app. |
| [Bundesnetzagentur – SMARD](https://www.smard.de/) · [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) | Electricity market data credited in the underlying project / im Ausgangsprojekt genannte Strommarktdaten. The app does not directly query SMARD. |
| [Deutscher Wetterdienst](https://www.dwd.de/DWD/warnungen/warnapp/json/warnings.json) | Official weather alerts / amtliche Wetterwarnungen. |
| [GIE](https://www.gie.eu/) and [ENTSOG](https://www.entsog.eu/) | Upstream gas infrastructure data supplied via StromLive DE / Gasdaten über StromLive DE. |
| [isellsoap/deutschlandGeoJSON](https://github.com/isellsoap/deutschlandGeoJSON) · DIVA-GIS | Simplified state boundaries / vereinfachte Ländergrenzen. |
| [Electricity Maps](https://www.electricitymaps.com/) | Design reference for distinguishing data types and explaining flows / Anregung zur Datenkennzeichnung. No API connection. |

## Build / Selbst bauen

Android 8 or later with a current Android System WebView. Build on Linux with JDK 17 or 21, Python 3, Gradle 8.9, Android SDK Platform 35 and Build Tools 35.0.0. Set ANDROID_HOME and KEYSTORE (path to your signing key), supply STOREPASS in the environment, then run `bash build.sh`. Output: `out/TTN-Stromnetz-DE-Live-1.4.apk`. Updates require the same signing key as the installed APK.

Unter Linux mit eigenem Signaturschlüssel wie oben bauen. Die App benötigt den Internetzugriff. Zuletzt empfangene Werte speichert sie lokal.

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
