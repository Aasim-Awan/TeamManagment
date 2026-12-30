# Plan: team online, SquadTally Pro (version 1.1)

**Plan only, written 2026-12-30. Nothing is built.** Start after the first (offline) release is live and the owner says so. Check prices, Play rules and library versions again then.

## Owner's decisions (2026-12-30)

1. A player sees **only their own amounts, plus the team's expenses**. Not what others owe.
2. The **payment account does not go online**. Players pay outside the app, as today. The player then taps **"I have paid"** and the captain (the head of the team) confirms.
3. Team online is part of **Pro** (paid).
4. **Firebase** for now, in a project made with the owner's **official Google account**.
5. **Prices by country**, Rs 100 a month in Pakistan: the table under "Price". No daily plan.
6. **Pro 1.1 has three things:** team online, automatic backup and the season report.
7. **The website moves** from `gemstack12` to the new SquadTally Firebase project, together with this work.

## In short

The captain keeps the book as today. With Pro they can put a team online and send each player a personal code. The player types it once and sees their own account on their own phone.

- **Off by default.** Without it nothing changes: no account, everything on the phone.
- **Captain:** Google sign-in and Pro.
- **Player:** free, no sign-in, only the code.
- **No signal:** the captain keeps working and the changes go up later. A player sees the last version they loaded, with its time.

Not in this version: a second person who edits, chat, notifications, paying through the app, an iPhone app or a web view.

## Who sees what

| | Captain | Player |
|---|---|---|
| Fund and total to collect | Yes | Yes |
| Team expenses: title, date, amount | Yes | Yes |
| Own amount, what it is for, own payments | Yes | Yes |
| What another player owes or paid | Yes | **No** |
| Phone numbers, notes, payment account | On the captain's phone only | **No, never sent** |
| Add, change or delete a record | Yes | No, only "I have paid" |

An expense shows no names, so a player cannot work out who paid for it or who shares it.

## The steps people take

**Captain, first time**

1. Settings, "Team online". The screen says what players will see, and the price.
2. Buy Pro, then sign in with Google.
3. Turn it on for this team. The first copy goes up.
4. Player screen, "Send code": the chat opens with a ready message in English or Roman Urdu, as for a reminder. The captain presses send.

**Player**

1. Install the app. On Welcome tap "I have a code", or later in the team list.
2. Type the code. The team opens as a read-only screen: "You owe $28", what it is for, own payments, then the team's fund and expenses.
3. After paying outside the app, tap **"I have paid"** and enter the amount.

**Captain, after that**

1. The Team screen shows "Sam says they paid $28", with "Confirm" and "Not received".
2. Confirm saves an ordinary payment, the same as "Mark paid", with Undo. **The fund never changes before the captain confirms.**

## How it works

The captain's phone stays the original. The app sends a **copy** after each change, so there is nothing to merge.

| Online document | Holds | Who can read | Who can write |
|---|---|---|---|
| `teams/{random id}` | Team name, currency, fund, to collect, latest 100 expenses, time of the last change | Anyone who has the id, which comes with a player's document | Its captain |
| `players/{code}` | First name, amount owed and the reasons, latest 50 payments, id of the team | Anyone with that code | The team's captain |
| `claims/{code}` | "I have paid": amount and time | The team's captain, and that code | That code can make one at a time; the captain removes it |

- **Code:** 12 random letters and digits without look-alikes (no 0/O or 1/I), for example `K7QM-2XPD-9RWT`. It cannot be guessed and lists are refused.
- **Lost or shared by mistake:** "New code" for that player stops the old one.
- **Player leaves the team:** their document and code are deleted.
- **Phone database:** no change and no migration. The team's id and the codes are settings in `UserPreferencesRepository`, also added to `replace`, so a backup carries them.
- **Sums:** taken from `TeamState` (`finance`, `summary`, `owedLines`), so a player sees exactly the captain's figures.
- **Fewer writes:** changes wait a few seconds and go together, and only documents that changed are sent.

## Security rules

- Lists are refused everywhere, except a captain's own claims.
- Only the signed-in captain who made a document can change or delete it. Its owner cannot be changed.
- A claim needs a code that exists, a positive amount and nothing else. One open claim for each player.
- Every field has a type and a size limit.
- App Check with Play Integrity: only the real app from Google Play gets in.
- Tests for the rules: stranger, second captain, wrong code, old code, listing, oversized document, a claim that tries to change an amount owed, a second claim.

## Pro

**Approved by the owner, 2026-12-30:**

| Free, for ever | Pro 1.1 | Pro, later |
|---|---|---|
| Everything in version 1.0 | Team online for all of the captain's teams, with "I have paid" | Notifications: new cost, payment confirmed |
| Opening a team with a code | Automatic backup | A second person who can edit |
| Backup to a file by hand | Season report as a PDF with the team's name | |

Nothing that is free in 1.0 moves to Pro, and there is no limit on players or matches in the free version.

**Automatic backup** can go to the captain's own Google Drive, in the app's private folder, with the same Google sign-in. That costs us nothing and we never hold the file. It uses the backup file the app already makes. Check Google's rules for this Drive permission first.

### Price

The app is for the whole world (owner, 2026-12-30), so each country group has its own price. **Approved by the owner, 2026-12-30.**

| Where | Monthly | Yearly | Monthly in dollars, about |
|---|---|---|---|
| Pakistan | Rs 100 | Rs 1,000 | $0.36 |
| India | ₹49 | ₹399 | $0.53 |
| Bangladesh | ৳50 | ৳500 | $0.40 |
| Sri Lanka, Nepal, Afghanistan | Same level as Bangladesh | | $0.40 |
| UAE, Saudi Arabia, Qatar, Kuwait, Oman, Bahrain | AED 9.99 or the same value | AED 79.99 | $2.70 |
| United Kingdom | £2.49 | £19.99 | $3.20 |
| United States, Canada, Europe | $2.99 or the same value | $24.99 | $2.99 |
| Australia, New Zealand | A$4.49 or the same value | A$36.99 | $2.90 |
| South Africa, West Indies and all others | Value of $0.99 | Value of $7.99 | $0.99 |

Dollar values use the State Bank of Pakistan's [rates of 16 December 2026](https://www.sbp.org.pk/assets/document/mark-to-market-revaluation-exchange-rate-16-december-2026.pdf), with the dollar worked out as about Rs 276. Set the prices again from the day's rates before launch.

What others charge, looked up 2026-12-30 (partly from other people's articles, which do not all agree):

| App | Price |
|---|---|
| CricHeroes Pro, India | [₹199 a month, ₹699 a year](https://iframe.cricheroes.in/cricheroes-pro) |
| CricHeroes, US App Store | [$9.99 a month, $24.99 a year](https://apps.apple.com/us/app/cricheroes-cricket-live-score/id1222844050) |
| Splitwise Pro, US | [About $4.99 a month, $39.99 a year](https://getfinny.app/blog/splitwise-pricing-2026) |
| Heja Pro, US | [$13.49 a month, $99.99 a year](https://www.koachvolleyball.com/guides/team-app-cost-comparison) for a team |
| TeamSnap | [From about $9 to $11 a month](https://www.koachvolleyball.com/guides/team-app-cost-comparison) for a team |
| Spotify, Pakistan | About Rs 350 to 380 a month |

So SquadTally starts below all of them: it is new and does less. Raising a price later is harder than lowering it, so do not go below these.

- **No daily plan.** [Google's list](https://support.google.com/googleplay/android-developer/answer/140504?hl=en) for renewing subscriptions starts at weekly. Rs 5 a day also comes to Rs 150 a month, more than the monthly plan. "About Rs 3 a day" can be said in the text instead.
- **Free trial: one month**, so the captain can show it to the team. Google allows [3 days to 3 years](https://support.google.com/googleplay/android-developer/answer/12154973?hl=en).
- **Google keeps a [service fee](https://support.google.com/googleplay/android-developer/answer/112622?hl=en)**, 15% or less for subscriptions, so about Rs 85 or more of each Rs 100 is left, before tax.
- **Not checked:** the lowest price Google allows in each currency. Play Console shows it when the price is typed. Rs 100 and the other low prices depend on it.
- **Payout:** a [guide for Pakistan](https://pakera.pk/google-play-console-payout-pakistan-wire-transfer/) says Google pays by wire from $100. At about Rs 85 for each captain that is about 325 monthly payments from Pakistan alone, or about 40 at $2.99. Check this in Play Console.
- **Risk:** Google's page for [paying in Pakistan](https://support.google.com/googleplay/answer/2651410?hl=en&co=GENIE.CountryCode%3DPK) showed only Visa, Mastercard and JCB cards when it was read. Many captains may have no card. Check on a phone, in Google Play under Payments and subscriptions, whether a mobile balance or wallet can be used.

### Rules for Pro

- **Library:** Play Billing 9.1.0 from the shared standard. A new purchase must be [acknowledged within three days](https://developer.android.com/google/play/billing/integrate), or Google refunds it.
- **Checking the purchase:** Google recommends a server for this. Start with the check on the phone plus App Check, without a server. Limit: a determined person could still get round it. Add a Cloud Function when there are enough buyers for that to matter; it needs a paid Firebase plan with a card.
- **When Pro ends:** no record is lost. The copy stops updating, players see how old it is, and the captain can still turn it off and delete it. With Pro again it continues.
- **Also needed:** a payments profile in Play Console, "Restore purchase", a link to manage or cancel, and clear price text before buying.

## Cases that must be right

1. **Two phones.** After a restore both could send. The copy remembers which phone sends; the other one asks before it takes over.
2. **Old backup restored.** Ask before older records replace a newer copy.
3. **Delete everything** also removes the online copy, or says clearly that it could not (no signal).
4. **Turn off** deletes the team, all player documents and claims. Records on the phone stay.
5. **Sign-in lost, or Pro not checked because there is no signal:** the book keeps working.
6. **Claim confirmed twice** or on a bad connection: the payment is saved once.
7. **Claim is more than owed:** the captain sees both amounts before confirming. The rest is "paid extra", as today.
8. **Two players with the same name:** the code decides, not the name.
9. **Pending payment for Pro:** no access until Google says it is paid.
10. **Currency changed:** the copy is sent again in full.

## Work, in order

| Step | What | Done when |
|---|---|---|
| 1. Design | Online screen, Pro screen, send code, player's view, "I have paid", confirm, turn off. In the existing design artifact, light and dark | Owner approves |
| 2. Firebase | New project under the official account, rules and their tests | All rule tests pass |
| 3. Captain | Sign-in, switch, sending the copy, codes | A change shows online; aeroplane mode loses nothing |
| 4. Player | Code entry and read-only screen | A second phone shows the same sums and no other player's data |
| 5. Claims | "I have paid", confirm, not received | The fund changes only on confirm, and only once |
| 6. Pro | Subscription, restore, end of Pro, automatic backup, season report | Test purchases pass: buy, pending, cancel, end, buy again |
| 7. Leaving | Turn off, new code, delete account | Nothing is left online |
| 8. Website and texts | Move the site, then everything below | Old and new links work, and no page promises what is no longer true |
| 9. Release | Internal testing, then an update over 1.0 | Old records are the same before and after |

Each step needs the owner's yes before code.

**Code:** new `data/online/`, `feature/online/` and `data/pro/`; small changes in `AppContainer`, `UserPreferencesRepository`, Settings, Welcome, the team list, Team and Player screens. App log lines for sign-in, sending, claims and billing result codes, never names, codes or purchase tokens.

**Gradle (steps 2, 3 and 6, ask first):** Google services plugin, Firebase BoM, Auth, Firestore, App Check, Google sign-in, Play Billing. Versions from `~/.claude/android-toolchain.md` (BoM 35.2.0; the project still lists 34.15.0, unused). The app gets the internet permission. Check the app size and the release build again.

**Tests:** what is in each document (no phone number, note, account or other player's name), code format, claim to payment, two phones, end of Pro, and the update from 1.0.

## Moving the website

The site is live since 2026-12-30 at https://squadtally.web.app, in the project `gemstack12`. A site cannot be handed from one Firebase project to another, and a `web.app` name belongs to one site at a time. So the new project gets a **new address**, and the old one must keep working: version 1.0 on people's phones opens `squadtally.web.app/privacy`.

1. Decide the address first. *Suggestion: an own domain, for example squadtally.app if it is free. It can move between projects later without changing. It costs money every year.* Without one, choose another `web.app` name.
2. In the new project create the site. Change the project in `.firebaserc`, the site in `firebase.json`, and the address in `web/` (links, `sitemap.xml`, `robots.txt`).
3. Deploy there, with the new texts below, and check all four pages signed out.
4. Change `privacyPolicyUrl` in `gradle.properties` before the 1.1 build.
5. Change the addresses in Play Console: website, privacy policy, delete account. Also in `store-assets/listing.md`, `docs/WEBSITE.md` and the AdMob or Google sign-in settings, if used by then.
6. Last, make the old site send every page to the same page on the new one (a permanent redirect). **Do not delete the old site**, or the privacy link in version 1.0 stops working.

Done when: old and new links both open the right page, and GemStack's site is unchanged.

## Texts that stop being true

"No account", "no internet permission" and "nothing leaves the phone" are promised today in:

- `docs/PRIVACY_POLICY.md` and `web/privacy.html`
- `web/index.html`, `web/terms.html`, `web/delete-account.html`
- `store-assets/listing.md`, screenshot 8 ("No account"), `store-assets/UPLOAD_CHECKLIST.md`
- `README.md` and the store video ("No account. Works offline.")

New wording: works offline without an account; an account is needed only to put a team online. The terms also need the subscription: price, renewal, cancelling. The new privacy policy must be live **before** the update.

Play Console:

- Data safety: names, email, user ID, purchase history and financial records, only when Team online is used.
- [Account deletion](https://support.google.com/googleplay/android-developer/answer/13327111?hl=en): possible inside the app and on a working web page. `/delete-account` must explain a real deletion, with an address to ask.
- The listing must say that the app has in-app purchases and what is free.

## Cost

Firestore's [free amount](https://firebase.google.com/pricing): 50,000 reads, 20,000 writes and 20,000 deletes a day, and 1 GiB stored (looked up 2026-12-30).

Rough estimate, not measured:

| | For each team, each day |
|---|---|
| Reads | 15 players × 3 opens × 2 documents = 90 |
| Writes | About 40: two shared costs (16 documents each) and a few payments |

That is about **500 active teams** a day before the free amount ends. On the free plan the online part then stops until the next day; it does not send a bill. With paying teams the owner can move to the paid plan, with a budget alert.

## Still open, before step 1

1. The one-month free trial: suggested, not yet confirmed.
2. How captains without a card can pay.
3. Whether Google allows the low prices (Rs 100, ₹49, ৳50). If not, use the lowest price it allows.
4. The website's address after the move: an own domain or another `web.app` name.
5. The exact address of the official Google account. Keep it out of this file: the repository is public today.

## Is it wanted?

Before building, ask the first teams on 1.0: do players ask the captain what they owe, is the shared picture not enough, and would the captain pay for this? If few say yes, start Pro with automatic backup alone; it is much less work.

## Later, only if needed

- Notifications, as in the Pro list.
- A second person who can edit. A much larger job: every record needs an ID that is unique across phones, deleted records must be tracked, and the database needs a migration.
