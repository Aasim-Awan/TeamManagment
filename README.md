# SquadTally

An Android app for the person who keeps the money of a cricket team or any weekend team. It shows what is in the fund, who has paid and who still owes.

Everything stays on the phone. There is no account, no server and no internet permission.

The app was called TeamFund before its first release. The application ID is `com.sainnovation.squadtally`; the code still uses the package `com.teamfund.manager`.

## What it does

- **Team:** fund balance, amount to collect, and one tap to mark a player as paid, with Undo.
- **Costs:** split a cost between everyone or some players, paid from the fund or by a player.
- **Charges:** monthly dues, match fees and fines. Players can pay a part.
- **Messages:** a ready-written reminder in English or Roman Urdu, and a team list as a picture or text. The user sends them from their own messaging app.
- **Matches:** fixtures, results, who played, player stats and match costs, by season.
- **History:** every entry with filters, and totals by category.
- **Your data:** back up everything to one file and restore it; CSV export and import.
- Several teams, kit list, currencies, light and dark themes.

## Built with

Kotlin, Jetpack Compose (Material 3), Room, DataStore, Navigation Compose, coroutines and Flow. Android 7 (API 24) or newer; targets API 36.

## Run it

1. Open the folder in Android Studio and let Gradle sync. Gradle must run on JDK 17; set `org.gradle.java.home` in `~/.gradle/gradle.properties` if needed.
2. Run the `app` configuration on an emulator or phone.

Unit tests, including a walk through the real screens:

```bash
./gradlew :app:testDebugUnitTest
```

## Where things are

| Path | What |
|---|---|
| `app/src/main/java/com/teamfund/manager/feature` | Screens and view models |
| `app/src/main/java/com/teamfund/manager/domain` | Models and money calculations |
| `app/src/main/java/com/teamfund/manager/data` | Room database, repository, backup |
| `docs/PAYMENT_RULES.md` | How money is counted. Change this before the code |
| `docs/PRIVACY_POLICY.md` | Privacy policy text |
| `docs/RELEASE.md` | How to build and test a release |
| `store-assets/` | Play Store images, listing text and upload steps |
| `web/` | Website: home, privacy, terms, delete your data. See `docs/WEBSITE.md` |
| `PROJECT_MEMORY.md` | Current state, decisions and change log |
