# Plan: team online (version 1.1)

**Plan only, written 2026-12-30. Nothing is built.** Start after the first (offline) release is live. Read it again then: prices, Play rules and library versions may have changed.

## What it does

The captain keeps the book as today. If they want, they put a team online, and players see it on their own phones.

- **Off by default.** Without it the app works as it does now: no account, everything on the phone.
- **The captain** signs in with Google, turns on "Team online" and sends the team a code.
- **Players** type the code. No sign-in. They can look, not change: the fund, what is left to collect, and who owes what and why.
- **No signal:** the captain keeps working and the changes go up later. Players see the last version they loaded, with its time.

Not in this version: players entering payments, two people editing one team, chat, notifications, paying through the app, an iPhone app or a web view.

## How it works

Only the captain writes, so nothing has to be merged. The captain's phone stays the original, and the app puts a **read-only copy** of the team online after each change.

| Part | Choice | Why |
|---|---|---|
| Server | Firebase: Google sign-in and Firestore | No server of our own to run |
| Copy | One document per team: totals, players with what they owe and why, latest entries, time of the last change | One read each time a player opens it |
| Code | Long and random, and also the document's name | Cannot be guessed; the rules forbid listing teams |
| Database on the phone | **No change, no migration** | The records already on phones are not touched |
| Link between a team and its code | A setting in `UserPreferencesRepository` | Also added to `replace`, so backups carry it |

A document can hold at most 1 MiB, so it has the latest 100 entries, not the full history.

## What goes online

| Online | Never online |
|---|---|
| Team name, currency, player names, amounts owed and reasons, fund totals, latest entries | Phone numbers, notes, pictures, backup files, other teams |

The payment account is the owner's decision (see below). Anyone who has the code can see the team, so the screen must say that before the captain turns it on. "New code" stops the old one.

## Security rules

- Read: one document, by its full code. Listing is refused.
- Create, change, delete: only the signed-in captain who owns it. The owner cannot be changed.
- Size and field checks, so nobody can store other things there.
- App Check, so other programs cannot use our quota.
- The rules get their own tests: a stranger, a second captain, a wrong code, listing, an oversized document.

## Cases that must be right

1. **Two phones.** After a restore, the old and the new phone could both send. The copy remembers which phone sends; the other one asks before it takes over.
2. **Restore of an old backup.** Ask before older records replace a newer online copy.
3. **Delete everything** in Settings also removes the online copy, or says clearly that it could not (no signal).
4. **Turning it off** deletes the online copy. Records on the phone stay.
5. **Undo and quick changes** are sent together after a few seconds, not one by one.
6. **Sign-in lost or cancelled:** the app keeps working offline and says that the online copy is old.
7. **Two teams:** each has its own switch and code.

## Work, in order

| Step | What | Done when |
|---|---|---|
| 1. Design | Turn on, code, player's view, turn off. In the existing design artifact, light and dark | Owner approves |
| 2. Firebase | Own project for SquadTally, so its quota and rules are apart from GemStack | Rules and their tests pass |
| 3. Captain | Sign-in, the switch, sending the copy | A change on the phone shows online; aeroplane mode loses nothing |
| 4. Player | "I have a team code" on Welcome and in the team list, then a read-only screen | A second phone shows the same sums as the captain's |
| 5. Leaving | Turn off, new code, delete account | Nothing is left online |
| 6. Texts | All places below | No page still promises what is no longer true |
| 7. Release | Internal testing, then an update over 1.0 with real-looking records | Old records are the same before and after |

Each step needs the owner's yes before code. Steps 2 and 3 change Gradle files.

**Code that changes:** new `data/online/`, new screens in `feature/online/`, `AppContainer`, `UserPreferencesRepository`, Settings, Welcome and the team list. The copy is made from `TeamState`, so the sums are the ones the captain sees.

**Gradle:** Google services plugin, Firebase BoM, Auth, Firestore, App Check and Google sign-in. Versions from `~/.claude/android-toolchain.md` (BoM 35.2.0 there; the project still lists 34.15.0, unused). The app gets the internet permission. Test the app size and the release build again.

## Texts that stop being true

"No account", "no internet permission" and "nothing leaves the phone" are promised today in:

- `docs/PRIVACY_POLICY.md` and `web/privacy.html`
- `web/index.html`, `web/terms.html`, `web/delete-account.html`
- `store-assets/listing.md`, screenshot 8 ("No account"), `store-assets/UPLOAD_CHECKLIST.md`
- `README.md` and the store video ("No account. Works offline.")

New wording: works offline without an account; an account is needed only to put a team online. The new privacy policy must be live **before** the update.

Play Console:

- Data safety form: names, email or user ID and financial records are collected when "Team online" is on.
- [Account deletion](https://support.google.com/googleplay/android-developer/answer/13327111?hl=en): an app with accounts needs deletion inside the app and a working web page. `/delete-account` must then explain a real deletion, with an address to ask.

## Cost

Firestore's [free amount](https://firebase.google.com/pricing) is 50,000 reads, 20,000 writes and 20,000 deletes a day, and 1 GiB stored (looked up 2026-12-30).

Rough estimate, not measured: 15 players who open the app 3 times a day make 45 reads, so about 1,000 active teams fit in a day. On the free plan the online part stops for the day at the limit; it does not send a bill. Paid use needs a card and a budget alert, set by the owner.

## Owner decides before step 1

1. Do players see everyone's amounts, or only the totals and their own? *Suggestion: everyone's, like the picture shared today.*
2. Does the payment account go online? *Suggestion: only if the captain switches it on.*
3. Free for all, or part of a later Pro version? *Suggestion: free at first, to see if it is used.*
4. Who creates the Firebase project, and with which Google account?

## Is it wanted?

Before building, ask the first teams on 1.0: do players ask the captain what they owe, and is the shared picture not enough? If few say yes, automatic backup may help more than this.

## Later, only if needed

- A player taps "I have paid" and the captain confirms.
- A second person who can edit. This is a different and larger job: every record needs an ID that is unique across phones, deleted records must be tracked, and the database needs a migration.
