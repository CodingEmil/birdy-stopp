# Birdy Stopp

Sperrt YouTube Shorts und Instagram Reels. YouTube und Instagram selbst bleiben nutzbar.

- **Sofort oder nach deiner Zeit:** Shorts und Reels bekommen je eine eigene Zeit am Tag, oder gar keine.
- **Restzeit im Blick:** Groß in der App und als dünne Leiste, während Shorts oder Reels laufen.
- **Auch klein:** Schließt gesperrte Kurzvideos im Bild-im-Bild-Fenster.
- **Privat:** Keine einzige Berechtigung, kein Internetzugriff, kein Konto, kein Tracking. Rund 100 KB.

Die Sperre stammt aus [Birdy](https://github.com/CodingEmil/birdy-minimal), dem minimalen Launcher. Dort ist sie eingebaut, wer Birdy nutzt, braucht diese App nicht.

<p align="center">
  <img src="docs/images/app.png" width="90%" alt="Drei Bildschirme: Einrichtung, 15 Minuten Reels übrig und die Sperrseite „Genug Reels für heute.“">
</p>

## Einrichten

APK aus den [Releases](../../releases) laden und installieren, dann:

1. Birdy Stopp öffnen und auf **Bedienungshilfe einschalten** tippen.
2. In den Einstellungen **Birdy Stopp** wählen und einschalten. Fertig.

Ab Android 8.

## Häufige Fragen

**„App wurde zum Schutz dieses Geräts blockiert.“** Google Play Protect lässt Apps mit Bedienungshilfe nicht über Browser oder Dateimanager installieren. Per PC geht es: `adb install birdy-stopp.apk`. Eine Version für den Play Store ist in Arbeit.

**Der Schalter ist ausgegraut.** Android sperrt das bei Apps, die nicht aus dem Play Store kommen. App-Info von Birdy Stopp öffnen, oben rechts auf ⋮ tippen, **Eingeschränkte Einstellungen zulassen** wählen und es noch einmal versuchen.

**Shorts oder Reels werden nicht mehr erkannt.** YouTube und Instagram ändern ab und zu ihren Aufbau. Bitte [ein Issue schreiben](../../issues), am besten mit der Version der betroffenen App.

**Es geht nicht mit dem erweiterten Schutzmodus.** Android 17 schaltet in diesem Modus die Bedienungshilfen aller Apps ab, die keine Hilfsmittel für Menschen mit Behinderung sind.

**Reels aus Nachrichten gehen auch nicht auf.** Instagram zeigt sie im selben Player, deshalb gilt die Sperre auch dort.

## Für Entwickler

Reines Java auf dem Android-Framework, keine Abhängigkeit in der APK.

```bash
./gradlew installRelease        # baut und installiert, lokal mit dem Debug-Schlüssel
./gradlew testReleaseUnitTest   # Tests mit Robolectric (braucht JDK 21)
./gradlew lintRelease           # Android Lint, Warnungen sind Fehler
```

| Datei in `app/src/main/java/dev/birdy/stopp/` | Aufgabe |
|:--|:--|
| `Feeds` | View-IDs der Player, Einstellungen, Zeit von heute |
| `FeedService` | Bedienungshilfe: erkennt den Player und verlässt ihn |
| `TimeBar` | Leiste mit der Restzeit |
| `BlockActivity` | Sperrseite über YouTube oder Instagram |
| `MainActivity` | Die App selbst: Restzeit, Minuten, Einrichtung |

Ändern YouTube oder Instagram ihre View-IDs, gehört die Korrektur in `Feeds.java` hier **und** in Birdy.

Veröffentlichen: [docs/play/README.md](docs/play/README.md). [Datenschutz](PRIVACY.md).

---

<sub>Schriften: [Gabarito](https://github.com/naipefoundry/gabarito) und [Manrope](https://github.com/googlefonts/manrope), angepasst, [SIL Open Font License](LICENSE-Fonts.txt)</sub>
