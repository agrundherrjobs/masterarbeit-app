# Masterarbeit-App

Kleine Android-App, die ausgeschriebene Masterarbeiten zeigt und sich meldet, wenn neue dazukommen.

- `liste.json`: die Stellen, wird werktags aktualisiert. Die App lädt diese Datei.
- `app/`: Quellcode. `app/build.sh app/index.html` baut die APK ohne Gradle. Signaturschlüssel und persönliche Startdaten liegen nicht hier.

Status, Notizen und Termine speichert die App nur auf dem Handy.
