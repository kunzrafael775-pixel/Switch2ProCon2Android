# Switch2ProCon2Android

Eine Android-App, um einen Nintendo Switch 2 Pro Controller per Bluetooth mit dem
Handy zu koppeln und seine Tasten sowie Sticks zu testen.

## App verwenden

1. Halte die SYNC-Taste am Controller gedrückt, bis die Status-LEDs laufen.
2. Tippe in der App auf **Bluetooth-Controller suchen**.
3. Erlaube der App den Bluetooth-Zugriff und wähle den Controller in der Trefferliste aus.
4. Kehre zur App zurück und teste Tasten und Sticks.

Die App sucht selbst nach Bluetooth-Geräten und stößt die Kopplung über Android
an. Android kann dafür beim ersten Suchen nach Bluetooth-Berechtigungen fragen.
In der Trefferliste erscheinen nur Geräte, deren Bluetooth-Name „Pro Controller“
enthält; Android unterscheidet damit nicht unbedingt die Switch-Generation.
Die App zeigt verbundene Gamecontroller an und liest Controller-Eingaben,
solange sie geöffnet ist.

## APK erstellen

Das GitHub-Actions-Workflow **Build Android APK** baut die Debug-APK bei Pushes
auf `main` und Pull Requests. Diese Builds werden als Artefakt
`switch2procon2android-debug-apk` gespeichert, aber nicht als Release
veröffentlicht.

Ein GitHub Release mit APK wird nur veröffentlicht, wenn ein Versions-Tag mit
`v` beginnt (zum Beispiel `v1.0.1`). Tags lassen sich so erstellen und pushen:
Der Tag wird als App-Version übernommen; der Build-Zähler dient als Android-
Versionscode.

```sh
git tag v1.0.1
git push origin v1.0.1
```

Lokal kann die APK mit Gradle 8.9 und JDK 17 gebaut werden:

```sh
gradle assembleDebug
```

Die APK liegt anschließend unter `app/build/outputs/apk/debug/app-debug.apk`.
