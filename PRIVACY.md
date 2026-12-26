# Datenschutzerklärung für Birdy Stopp

Stand: 26. Dezember 2026

Birdy Stopp ist eine Android-App (Paket `birdy.stopp`), die YouTube Shorts und Instagram Reels sperrt.

**Kurz:** Birdy Stopp sendet nichts und hat keinen Internetzugriff. Alles, was die App speichert, bleibt auf deinem Gerät.

## Was Birdy Stopp auf deinem Gerät speichert

- Deine Einstellungen: ob Shorts und Reels gesperrt sind und wie viele Minuten am Tag erlaubt sind.
- Wie lange der Shorts- und der Reels-Player am letzten Tag der Nutzung offen war, je eine Zahl. Das passiert nur, wenn du eine Zeit am Tag erlaubst. Welche Videos liefen, erfährt Birdy Stopp nicht.

Diese Daten liegen im privaten Speicher der App. Wie bei jeder App kann die Gerätesicherung von Android (falls du sie eingeschaltet hast) sie in deinem Google-Konto sichern. Deinstallierst du Birdy Stopp, werden sie vom Gerät gelöscht.

## Bedienungshilfe (AccessibilityService)

Birdy Stopp verlangt keine Android-Berechtigungen. Es braucht aber die Bedienungshilfe „Birdy Stopp“, die du selbst einschaltest. Vorher erklärt die App das in einem eigenen Hinweis und fragt nach deiner Zustimmung.

Die Bedienungshilfe ist nur in YouTube und Instagram aktiv. Dort prüft sie anhand der technischen Kennungen der Bildschirmelemente (View-IDs), ob der Shorts- bzw. Reels-Player den Bildschirm füllt. Ist er gesperrt, löst sie „Zurück“ aus, falls das nicht reicht auch „Startbildschirm“, und Birdy Stopp zeigt seine Sperrseite. Läuft er in einem Bild-im-Bild-Fenster, zieht sie dieses Fenster auf das „Schließen“-Ziel von Android.

Birdy Stopp liest dabei keine Texte, Kommentare, Nachrichten oder Eingaben, schaut in keine anderen Apps und überträgt nichts. Außerdem fragt die App bei Android ab, welche Bedienungshilfen eingeschaltet sind, um dir zu zeigen, ob ihre eigene läuft und ob der Birdy-Launcher schon mitsperrt.

## Weitergabe an Dritte

Keine. Keine Werbung, keine Analyse- oder Tracking-Bibliotheken, keine Konten.

## Kontakt

Entwickler: CodingEmil
E-Mail: e43399274@gmail.com

---

# Privacy policy for Birdy Stopp (English)

Birdy Stopp is an Android app (package `birdy.stopp`) that blocks YouTube Shorts and Instagram Reels. **It sends nothing and has no internet access.** It stores only your settings and, if you allow a daily time, how long the Shorts and Reels players were open on the last day of use (one number each, not which videos). This stays in the app's private storage on your device (Android's own device backup may include it, if you turned it on) and is deleted when you uninstall the app.

The app requests no permissions. It uses an **accessibility service** that you enable yourself, after an in-app disclosure that asks for your consent. The service is active only in YouTube and Instagram and checks by view id whether the Shorts or Reels player fills the screen. If it is blocked, the service performs Back (and Home if that was not enough) and shows its own block screen, or drags a picture-in-picture window onto Android's close target. It reads no text, comments, messages or input, looks into no other app and transmits nothing. The app also reads the list of enabled accessibility services, to show whether its own is on and whether the Birdy launcher blocks the same feeds.

No ads, no analytics, no accounts, no third parties.

Contact: e43399274@gmail.com
