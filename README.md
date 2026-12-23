# TTN AkkuMonitor

[TTN-Stromnetz-DE-Live-1.38.apk](https://github.com/starbase64/TTN-Stromnetz-DE-Live/releases/download/v1.38/TTN-Stromnetz-DE-Live-1.38.apk) · [TTN-AkkuMonitor-1.38.apk](https://github.com/starbase64/TTN-Stromnetz-DE-Live/releases/download/akku-v1.38/TTN-AkkuMonitor-1.38.apk) · [Änderungsprotokoll](CHANGELOG.md)

[Android APK · Version 1.19](https://github.com/starbase64/TTN-Stromnetz-DE-Live/releases/download/akku-v1.19/TTN-AkkuMonitor-1.19.apk)

Eigenständige Android-App für Live-Akkudaten, Gerätehardware und lokale Lade- und Entladekurven im Stil von TTN Stromnetz. Android 8 oder neuer. Deutsche Oberfläche bei deutscher Systemsprache, sonst Englisch. Keine Werbung und keine In-App-Käufe.

Strom und Leistung zeigen den Nettofluss am Akku. Android entscheidet, welche Messwerte verfügbar sind. Der Verlauf speichert 366 Tage lokal. Bei geöffneter App wird alle zehn Sekunden gespeichert. Im Hintergrund plant Android periodische Stichproben, die sich im Energiesparmodus verschieben können. Die Diagramme und die 24-Stunden-Statistik verwenden Minutenmittel. Kamera- und Sensorinformationen kommen aus öffentlichen Android-Schnittstellen. Nur die manuelle Updateprüfung benötigt Internet.

## Fehlerberichte / Bug reports

Der dritte Reiter integriert die lokale Berichtsauswertung von TTN AkkuCheck 1.9. ZIP- oder batterystats-Textdateien öffnen oder über Android teilen. Android 10+ speichert geteilte Originale zusätzlich in Downloads. Bereits dort gespeicherte Dateien können erneut importiert werden. Versionscode und Versionsname stammen aus `version.json`.

## Widgets

Zehn kompakte Widgets und eine horizontal und vertikal skalierbare Übersicht. Unter Widgets in der App können Livewerte bei aktivem Display eingeschaltet und der Android-Nutzungszugriff für die Displayzeit geöffnet werden. Ohne Livebetrieb aktualisiert Android die Widgets periodisch. Beim Laden wird die Zeit bis 100 %, beim Entladen die geschätzte Restlaufzeit angezeigt. Laufzeit beginnt beim beobachteten Abziehen. Bei verspäteter Erkennung steht ≈. Während des Ladens bleiben die Zeiten des letzten Entladeabschnitts sichtbar. Fehlende Werte werden als — angezeigt.

Das flexible Widget zeigt zusätzlich die Akkutemperatur. Links öffnet es die App, rechts schaltet es die hintere Taschenlampe um. Ohne verwertbare Android-Nutzungsereignisse wird bei Livebetrieb mindestens die beobachtete Displayzeit (≥) angezeigt.

Version 1.4 berücksichtigt den Strom-Messbereich des SM-S928B mit Build CP2A.260605.016. Der Rohwert und die verwendete Einheit stehen in den Akkudetails. Die Anpassung gilt für neue Messungen.

Version 1.5 startet den Live-Dienst bei platzierten Widgets automatisch. Bei aktivem Display erfolgt alle fünf Sekunden eine Messung; die flexible Übersicht zeigt die Messzeit mit Sekunden. Ein ausdrücklich deaktivierter Livebetrieb bleibt deaktiviert.

Version 1.6: Im Reiter Verlauf können die einzelnen Messpunkte für 24 Stunden, 7 Tage, 30 Tage oder den gesamten gespeicherten Verlauf (366 Tage) als CSV exportiert werden. Zeitstempel in UTC. Spannung und berechnete Nettoleistung sind für neue Messungen verfügbar. Die Kurzzeitdiagramme zeigen weiterhin bis zu sieben Tage.

Version 1.7: Verlaufsvorschauen zeigen 30 Minuten. Antippen öffnet die Querformatansicht für 24 Stunden, Monat, drei Monate, Jahr oder einen Kalendertag. Zwei-Finger-Zoom und Zoomtasten verändern den Zeitraum. Die Messlinie zeigt den zeitlich nächsten Originalmesspunkt des gewählten Modus.

Version 1.8: Zeitzoom mit feststehenden Achsen und stabiler Werteskala.

Version 1.9: Im vergrößerten Diagramm verschiebt horizontales Wischen das Zeitfenster. Antippen setzt die Messlinie, Ziehen direkt auf der Linie bewegt den Cursor.

## Ereignis-Log

Lokales App-Protokoll mit Originaleinträgen und separater Einordnung. Automatische Stichproben während der Nutzung und bei Android-Hintergrundjobs. Eine manuell gestartete Diagnose nutzt einen Vordergrunddienst mit Benachrichtigung für Anschluss-, Display- und Energiesparereignisse. Gleichartige Messungen werden höchstens alle 30 Sekunden gespeichert. Aufbewahrung 366 Tage. Das CSV enthält die Felder sowie den unveränderten JSON-Eintrag. USB-Busspannung und Hardware-Unterspannung werden aus diesen Messwerten nicht bestimmt.

Version 1.11 behebt den Widget-Button der Übersicht und zeigt für von Android gemeldete USB-Host-Geräte den deklarierten Maximalstrom pro Konfiguration an.

Version 1.12 prüft veröffentlichte AkkuMonitor-Releases mit APK, liest den Versionscode aus dem jeweiligen Tag und zeigt installierte und verfügbare Version an.

Version 1.13: Die Verbrauchswache im Ereignis-Log wertet mindestens 30 Minuten im Akkubetrieb aus. Warnung ab 10 Prozentpunkten pro Stunde bzw. 4 bei ausgeschaltetem Display in allen Stichproben, mindestens 2 Punkte Verlust. App-Nutzungsereignisse sind optional und werden bei einer Warnung lokal protokolliert.

Version 1.14 zeigt den direkten APK-Download als Schaltfläche und Dateilink im Inhalt des Updatefensters.

Version 1.15: Das unveränderte Ereignisprotokoll hat einen eigenen Scrollbereich. Beim Lesen älterer Zeilen bleibt der Ausschnitt stabil.

Version 1.18 zeigt in den Akkudetails die aktuelle Akkuspannung (V), den Netto-Akkustrom (A) und die daraus berechnete Leistung (W). Bei externer Versorgung werden verfügbare Android-Maximalangaben separat angezeigt.

Version 1.19: Strom, Akkustand, Temperatur, Spannung und Nettoleistung sind in Vorschau und Detailgrafik kombinierbar. Mehrere Kurven werden relativ zu ihren eigenen Wertebereichen dargestellt.
