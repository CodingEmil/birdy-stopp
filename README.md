# Birdy Stop

Blocks YouTube Shorts and Instagram Reels. YouTube and Instagram themselves keep working.

<p align="center">
  <img src="docs/images/app.png" width="90%" alt="Three screens: 11 minutes of Reels left, the question before a limit goes up, and the block screen “Enough Reels for today.”">
</p>

- **Right away or after your time:** Shorts and Reels each get their own minutes a day, or none at all.
- **More time? Sleep on it:** A lower limit applies at once, a higher one from tomorrow, or just for today after a short wait.
- **Your own reminder:** What you want the time for, in your words, on the block screen.
- **Time left at a glance:** big in the app, and as a thin bar while Shorts or Reels play.
- **Picture-in-picture too:** closes blocked short videos in the small window.
- **Private:** not a single permission, no internet access, no account, no tracking. About 100 KB.

The app speaks English and German.

The block comes from [Birdy](https://github.com/CodingEmil/birdy-minimal), a minimal launcher that has it built in. If you use Birdy, you do not need this app.

## Setup

Download the APK from the [releases](../../releases) and install it, then:

1. Open Birdy Stop and tap **Turn on accessibility service**.
2. Pick **Birdy Stop** in the settings and turn it on. Done.

Android 8 and newer.

## Questions

**“App blocked to protect your device.”** Google Play Protect does not let apps with an accessibility service be installed from a browser or file manager. It works from a computer: `adb install birdy-stop.apk`. A Play Store version is on its way.

**The switch is greyed out.** Android does that to apps from outside the Play Store. Open the app info of Birdy Stop, tap ⋮ at the top right, choose **Allow restricted settings** and try again.

**Shorts or Reels are no longer recognised.** YouTube and Instagram change their insides now and then. Please [open an issue](../../issues), ideally with the version of the app in question.

**It does not work with Advanced Protection.** In that mode Android 17 turns off the accessibility services of every app that is not a tool for people with disabilities.

**Reels from messages do not open either.** Instagram shows them in the same player, so the block applies there too.

## For developers

Plain Java on the Android framework, no dependency in the APK.

```bash
./gradlew installRelease        # builds and installs, locally with the debug key
./gradlew testReleaseUnitTest   # tests with Robolectric (needs JDK 21)
./gradlew lintRelease           # Android Lint, warnings are errors
```

| File in `app/src/main/java/dev/birdy/stopp/` | Job |
|:--|:--|
| `Feeds` | View ids of the players, settings, today's time |
| `FeedService` | Accessibility service: recognises the player and leaves it |
| `TimeBar` | The bar with the time left |
| `Sheet` | Every pop-up of the app |
| `BlockActivity` | Block screen over YouTube or Instagram |
| `MainActivity` | The app itself: time left, minutes, setup |

Texts are in `res/values/strings.xml` (English) and `res/values-de/strings.xml` (German). When YouTube or Instagram change their view ids, the fix belongs in `Feeds.java` here **and** in Birdy.

Publishing (in German): [docs/play/README.md](docs/play/README.md). [Privacy policy](PRIVACY.md).

---

<sub>Fonts: [Gabarito](https://github.com/naipefoundry/gabarito) and [Manrope](https://github.com/googlefonts/manrope), adapted, [SIL Open Font License](LICENSE-Fonts.txt)</sub>
