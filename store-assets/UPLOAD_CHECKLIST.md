# Play Store upload

Package `com.sainnovation.squadtally`, version 1.0 (1). First release, not uploaded yet. Build and test it with `docs/RELEASE.md` first.

## Files

| File | Where it goes |
|---|---|
| `play-icon-512.png` | App icon, 512 × 512 |
| `feature-graphic-1024x500.png` | Feature graphic |
| `screenshots/01` to `08` | Phone screenshots, 1080 × 1920, in number order |
| `asset-manifest.json` | Alt text for each image |
| `listing.md` | App name, short and full description, release notes |
| `squadtally-play-store-kit.zip` | All of the above in one file |

`raw/` holds the plain app screens and `preview.png` shows all screenshots together. Neither is uploaded.

## Make the images again

The screens come from the real app with a made-up team. Run this after a visible change:

```bash
./gradlew :app:testDebugUnitTest --tests '*StoreScreenshotTest*' -Proborazzi.test.record=true
```

```bash
node scripts/build-store-assets.cjs
```

The script needs Node and Google Chrome. Look at every image before uploading. If they changed, make the zip again.

## Steps in Play Console

1. Create the app. Set the name, language, type (App), category and countries. An app offered free cannot be changed to paid later, but it can add in-app purchases.
2. Add the icon, feature graphic, screenshots, alt text and listing text.
3. Add the privacy policy address and open it signed out. It is `/privacy` on the website (`docs/WEBSITE.md`). For data deletion use `/delete-account`.
4. Data safety: the app has no internet permission, ads, analytics or account. Records leave the phone only when the user shares, exports or backs up, or through Android's own backup. Read Google's current definitions before answering.
5. App access: no login needed. Ads: none in this version.
6. Content rating, target audience and financial features: answer these yourself. The app records payments. It does not move money, lend, or hold accounts.
7. Finish developer verification, and the closed test if your account needs one.
8. Upload the signed bundle to internal testing first. Read the pre-launch report and do the phone checks in `docs/RELEASE.md`.
9. Move to production when both are clean.

## Google's rules

- [Preview images](https://support.google.com/googleplay/android-developer/answer/9866151)
- [Target API level](https://support.google.com/googleplay/android-developer/answer/11926878)
- [Data safety](https://support.google.com/googleplay/android-developer/answer/10787469)
- [Privacy](https://support.google.com/googleplay/android-developer/answer/10144311)
