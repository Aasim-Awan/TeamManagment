# Website

Files are in `web/`: home, `/privacy`, `/terms` and `/delete-account`. **Not live yet.** The address will be https://squadtally.web.app.

It is its own site in the Firebase project `gemstack12`, next to the GemStack site. `firebase.json` names the site `squadtally`, so a deploy from this folder cannot replace GemStack.

## Go live

1. Create the site once. If the name is taken, choose another and change it in `firebase.json`, `web/` and this page.

```bash
firebase hosting:sites:create squadtally --project gemstack12
```

2. Deploy from the project folder:

```bash
firebase deploy --only hosting --project gemstack12
```

3. Open all four pages signed out, and open https://gemstack12.web.app to see that GemStack is unchanged.
4. In `gradle.properties` set `privacyPolicyUrl=https://squadtally.web.app/privacy`. Build the release after this, not before.
5. Use the same address in Play Console, and `/delete-account` where it asks how users delete data.
6. The old Google Sites privacy page (https://sites.google.com/view/teamfund-manager-privacy/home) can then be removed.

The Play buttons lead nowhere until the store listing is live. After that, set `publicAppUrl` in `gradle.properties`, so "Share SquadTally" includes the link.

## Keep it correct

- `web/privacy.html` has the text of `docs/PRIVACY_POLICY.md`. Change both.
- Screenshots in `web/img` are made from `store-assets/raw`:

```bash
for p in 01-team:team 02-remind:remind 03-split:split 04-share:share 05-player:player 06-match:match 07-totals:totals 08-backup:backup; do cwebp -quiet -q 86 -resize 540 0 store-assets/raw/${p%%:*}.png -o web/img/${p##*:}.webp; done
```
