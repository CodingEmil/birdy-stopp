# Birdy Stop veröffentlichen

Stand der Google-Regeln: Dezember 2026. Paketname `birdy.stop`, nach dem ersten Upload nicht mehr änderbar.

## 1. GitHub

1. Repo `birdy-stopp` öffentlich anlegen und pushen. Die App und die Play Console verlinken auf `https://github.com/CodingEmil/birdy-stopp/blob/main/PRIVACY.md`.
2. Secrets anlegen (Settings → Secrets and variables → Actions):
   - `STOPP_KEYSTORE_B64`: Release-Keystore (Alias `stopp`), mit `base64 -w0` kodiert
   - `STOPP_KEYSTORE_PASSWORD`: sein Passwort
   - `PLAY_SERVICE_ACCOUNT_JSON`: Dienstkonto für den Play-Upload, dasselbe wie bei Birdy (erst nach Schritt 2)
3. In `CHANGELOG.md` über den Einträgen einen Abschnitt `## 1.0` anlegen, committen, Tag `v1.0` setzen und pushen. Die CI legt den GitHub-Release mit APK an; das Bundle für Google Play (`birdy-stop.aab`) liegt als Artefakt am Lauf.

## 2. Play Console

**App erstellen:** Name und Texte aus [listing.md](listing.md), Standardsprache **Englisch (USA)**, App, kostenlos. Deutsch danach als Übersetzung hinzufügen (Store-Eintrag → Übersetzungen verwalten). Kategorie: Produktivität.

**Automatischer Upload** (eingerichtet am 26.12.2026): Das Dienstkonto von Birdy hat Zugriff auf diese App, sein Schlüssel liegt im Secret `PLAY_SERVICE_ACCOUNT_JSON`. Die CI lädt jeden Tag `v*` in den geschlossenen Test (`alpha`, freigegeben seit 27.12.2026) hoch und schickt ihn zur Prüfung. Repo-Variablen: `PLAY_TRACK` = Track für alle Tags (`alpha`), `PLAY_STATUS` = `completed` (`draft` = nur Entwurf). Prüfstatus abfragen: `gh workflow run play-status.yml`. Englischen Store-Text und Screenshots aus diesem Ordner hochladen: `gh workflow run play-listing.yml`. Eine vorhandene Version in einen anderen Track bringen: `gh workflow run build.yml --ref v1.0 -f play_track=alpha`.

**App-Inhalte**

| Punkt | Antwort |
|---|---|
| Datenschutzerklärung | `https://github.com/CodingEmil/birdy-stopp/blob/main/PRIVACY.md` |
| Werbung | Nein |
| App-Zugriff | Ohne besondere Zugriffsrechte, keine Anmeldung |
| Zielgruppe | 18 Jahre und älter |
| Datensicherheit | Es werden keine Daten erhoben oder geteilt (kein Internetzugriff) |
| Barrierefreiheits-Tool? | Nein (`isAccessibilityTool="false"`) |

**Erklärung zur Accessibility API** (zum Kopieren):

```
Birdy Stop is a digital wellbeing app with one purpose: it lets users block the short-video feeds YouTube Shorts and Instagram Reels, right away or after a daily time they set, while both apps stay usable. This needs the AccessibilityService because Android offers no other way to tell the Shorts or Reels player from the rest of the app.

The service is restricted to com.google.android.youtube and com.instagram.android (android:packageNames). It retrieves window content only to look up the view ids of the full-screen Shorts/Reels player; it does not read text, comments, messages or input. Its behaviour is a fixed rule set by the user: when the blocked player fills the screen, it performs GLOBAL_ACTION_BACK and shows the app's own full-screen notice that the feed is blocked; if the player is still in front after that, it performs GLOBAL_ACTION_HOME. Back does not reach picture-in-picture windows, so when a YouTube/Instagram PiP window shows the blocked player, it dispatches one drag gesture that moves that window onto the system's dismiss target and shows a short notice. No other actions are performed.

The app has no internet permission and transmits nothing. It stores only the settings and today's minutes per feed, on the device. Before the user is sent to the accessibility settings, a prominent in-app disclosure explains this, with "Agree" and "Decline". The service can be turned off at any time.
```

**Video** (YouTube, nicht gelistet, etwa 45 Sekunden):
1. Birdy Stop öffnen (Handy auf Englisch) → „Turn on accessibility service“ → **den Hinweis vollständig zeigen** → „Agree“.
2. „Birdy Stop“ einschalten.
3. YouTube öffnen, ein normales Video zeigen, dann auf „Shorts“ tippen → die Sperrseite erscheint → „Got it“.
4. In Birdy Stop eine Zeit am Tag wählen, Shorts öffnen → die Leiste läuft.
5. Zeigen, wie man die Bedienungshilfe wieder ausschaltet.

**Test:** Private Konten, die nach dem 13. November 2023 erstellt wurden, brauchen auch für diese App einen eigenen geschlossenen Test mit mindestens 12 Testern über 14 Tage am Stück.

## 3. Vor dem ersten Release

- [ ] Auf einem echten Handy mit aktuellem YouTube und Instagram testen: Shorts, Reels, Bild-im-Bild
