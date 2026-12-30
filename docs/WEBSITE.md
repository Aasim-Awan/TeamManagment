# Website

Files are in `web/`: home, `/privacy`, `/terms` and `/delete-account`. **Live since 2026-12-30** at https://squadtally.web.app.

It is its own site in the Firebase project `gemstack12`, next to the GemStack site. `firebase.json` names the site `squadtally`, so a deploy from this folder cannot replace GemStack.

## Publish a change

1. Deploy from the project folder:

```bash
firebase deploy --only hosting --project gemstack12
```

2. Open all four pages signed out, and open https://gemstack12.web.app to see that GemStack is unchanged.
3. The app opens `https://squadtally.web.app/privacy` (`privacyPolicyUrl` in `gradle.properties`). Use the same address in Play Console, and `/delete-account` where it asks how users delete data.
4. The old Google Sites privacy page (https://sites.google.com/view/teamfund-manager-privacy/home) can then be removed.

The Play buttons lead nowhere until the store listing is live. After that, set `publicAppUrl` in `gradle.properties`, so "Share SquadTally" includes the link.

## Keep it correct

- `web/privacy.html` has the text of `docs/PRIVACY_POLICY.md`. Change both.
- The home page tells one match as a scorebook. Its five pictures, `web/img/slip-*.webp`, are cut from real app screens with the made-up team: `won` and `costs` from `store-assets/raw/06-match.png`, `owing` from `01-team.png`, `message` from `02-remind.png`, and `paid` from `app/build/promo/video1-english-after.png` (made by `PromoFramesTest`). If a screen changes, cut it again: full width, 780 px wide, WebP. The amounts in the text must match the pictures.
- After changing `web/style.css`, raise the number in `/style.css?v=2` on all four pages, so returning visitors do not get the old styles.
