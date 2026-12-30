# Plan: team online, SquadTally Pro (version 1.1)

**Plan only, written 2026-12-30. Nothing is built.** Start after the first (offline) release is live and the owner says so. Check prices, Play rules and library versions again then.

## Owner's decisions (2026-12-30)

1. A player sees **only their own amounts, plus the team's expenses**. Not what others owe.
2. The **payment account does not go online**. Players pay outside the app, as today, and the payment is then updated in the app.
3. Team online is part of **Pro** (paid).
4. The Firebase project is made with the owner's **official Google account**.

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

"I have paid" is how decision 2 is understood here. If the owner meant that only the captain updates payments, leave it out: the rest of the plan stays the same and is smaller.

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

| Free | Pro |
|---|---|
| Everything in version 1.0, for ever | Team online for all of the captain's teams |
| Opening a team with a code | |

Nothing that is free in 1.0 moves to Pro.

- **Subscription**, monthly and yearly, because the online copy has a running cost. The owner sets the price in Play Console, by country.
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
| 6. Pro | Subscription, restore, end of Pro | Test purchases pass: buy, pending, cancel, end, buy again |
| 7. Leaving | Turn off, new code, delete account | Nothing is left online |
| 8. Texts | Everything below | No page promises what is no longer true |
| 9. Release | Internal testing, then an update over 1.0 | Old records are the same before and after |

Each step needs the owner's yes before code.

**Code:** new `data/online/`, `feature/online/` and `data/pro/`; small changes in `AppContainer`, `UserPreferencesRepository`, Settings, Welcome, the team list, Team and Player screens. App log lines for sign-in, sending, claims and billing result codes, never names, codes or purchase tokens.

**Gradle (steps 2, 3 and 6, ask first):** Google services plugin, Firebase BoM, Auth, Firestore, App Check, Google sign-in, Play Billing. Versions from `~/.claude/android-toolchain.md` (BoM 35.2.0; the project still lists 34.15.0, unused). The app gets the internet permission. Check the app size and the release build again.

**Tests:** what is in each document (no phone number, note, account or other player's name), code format, claim to payment, two phones, end of Pro, and the update from 1.0.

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

## Still to decide, before step 1

1. Is "I have paid" right, or does only the captain update payments?
2. Price, monthly and yearly, and whether there is a free trial. *Suggestion: a trial, so a captain can show it to the team first.*
3. The exact address of the official Google account. Keep it out of this file: the repository is public today.

## Is it wanted?

Before building, ask the first teams on 1.0: do players ask the captain what they owe, is the shared picture not enough, and would the captain pay for this? If few say yes, automatic backup may be the better Pro feature.

## Later, only if needed

- Notifications: "a new cost was added", "your payment was confirmed".
- A second person who can edit. A much larger job: every record needs an ID that is unique across phones, deleted records must be tracked, and the database needs a migration.
