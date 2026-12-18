# TTN AkkuMonitor

[Android APK · Version 1.1](https://github.com/starbase64/TTN-Stromnetz-DE-Live/releases/download/akku-v1.1/TTN-AkkuMonitor-1.1.apk)

Eigenständige Android-App für Live-Akkudaten, Gerätehardware und lokale Lade- und Entladekurven im Stil von TTN Stromnetz. Android 8 oder neuer. Deutsche Oberfläche bei deutscher Systemsprache, sonst Englisch. Keine Werbung und keine In-App-Käufe.

Strom und Leistung zeigen den Nettofluss am Akku. Android entscheidet, welche Messwerte verfügbar sind. Der Verlauf speichert sieben Tage lokal. Bei geöffneter App wird alle zehn Sekunden gespeichert. Im Hintergrund plant Android periodische Stichproben, die sich im Energiesparmodus verschieben können. Die Diagramme und die 24-Stunden-Statistik verwenden Minutenmittel. Kamera- und Sensorinformationen kommen aus öffentlichen Android-Schnittstellen. Nur die manuelle Updateprüfung benötigt Internet.

## Build

JDK 17, Gradle 8.9, Android SDK 35. Mit `gradle assembleDebug` bauen. Release-Builds verwenden das konfigurierte Signatur-Secret und eigene Tags mit dem Präfix `akku-v`.

## Fehlerberichte / Bug reports

Der dritte Reiter integriert die lokale Berichtsauswertung von TTN AkkuCheck 1.9. ZIP- oder batterystats-Textdateien öffnen oder über Android teilen. Android 10+ speichert geteilte Originale zusätzlich in Downloads. Bereits dort gespeicherte Dateien können erneut importiert werden. Versionscode und Versionsname stammen aus `version.json`.
