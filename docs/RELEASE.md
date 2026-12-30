# Release a version

Build and test here first. Then follow `store-assets/UPLOAD_CHECKLIST.md` in Play Console. The listing text is in `store-assets/listing.md`.

## 1. Before the build

- [ ] `versionCode` in `app/build.gradle.kts` is higher than every uploaded one. The first release is 1.
- [ ] Every database change has a migration and a test. Migrations run from version 3 to 10. Versions 1 and 2 are not supported; opening one fails without erasing it.
- [x] The website is live and `privacyPolicyUrl` points to it. See `docs/WEBSITE.md`.
- [x] Store images show the current app (2026-12-30).

## 2. Test

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:lintRelease
```

## 3. Sign and build

The owner creates and keeps the upload key. Never commit the key or its passwords, and never paste them into a chat. Keep a second copy of the key outside this computer.

Set `KEYSTORE_PATH`, `STORE_PASSWORD` and `KEY_PASSWORD` in the terminal. Set `KEY_ALIAS` too if it is not `upload`. Then:

```bash
./gradlew :app:verifyPlaySigning :app:bundleRelease
```

- The bundle is `app/build/outputs/bundle/release/app-release.aab`. Without the three values it is built unsigned, and Play refuses it.
- Keep `app/build/outputs/mapping/release/mapping.txt` for every upload, so crash reports can be read.

## 4. Try the signed build on a phone

The old TeamFund app (`com.teamfund.manager`) and SquadTally are two separate apps, so both can be on one phone. Records do not move by themselves. On a phone with real records:

1. In the old app: Settings > Back up. Do this last, because later entries are not in the file.
2. Install SquadTally and choose "Restore a backup" on the first screen.
3. Compare the fund, the amount to collect and the players.
4. Remove the old app only when everything matches. Keep the backup file.

A debug build of SquadTally cannot be updated from Play. Back up, uninstall it and install from Play instead.

Then check:

- [ ] Set up a team, split a cost, mark it paid, undo, and enter a part payment
- [ ] Finish a match and share the result
- [ ] Remind a player and share the team list
- [ ] Back up, restore, and undo the restore
- [ ] Export and import a CSV
- [ ] Rotation, large text, dark theme, keyboard and icon
- [ ] The splash animation on Android 12 or newer, in light and dark
- [ ] The update prompt: install an older version from internal testing, then publish a higher `versionCode`. It never shows on debug or sideloaded builds
- [ ] Read the app-flow log once: `adb logcat -s SquadTally`
- [ ] How fast History opens with many entries
