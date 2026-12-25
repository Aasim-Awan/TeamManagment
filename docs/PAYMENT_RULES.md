# Payment rules

How SquadTally counts money. The code, the tests and the app's help text follow this page.
Logic: `AllocatePaymentsUseCase`, `CalculatePlayerBalancesUseCase`, `CalculateTeamBalanceUseCase`.

## The basics

1. **A charge is not a payment.** A shared cost, match fee, fine or due adds to what a player owes. No money has moved.
2. **A payment is money that moved.** Either a player paid the team, or the team paid a player.
3. **A player's balance** = everything they paid (to the team, or to a shop for the team) − money the team paid back − all their charges. Below zero, the player owes. Above zero, the player has paid extra or the team owes them.
4. **Oldest first.** A payment that names an expense clears that share. Any other payment clears the player's oldest open charge first. A part payment leaves the rest open.
5. **Paid too much** stays with the player as credit and comes off the next charge.
6. **Totals are worked out from the entries.** Nobody edits a total by hand.

## Add

| What happened | Entry | Player owes | Fund |
|---|---|---|---|
| Team fund paid a shared cost | Expense, paid by Team Fund | up by their share | down |
| A player paid a shop for the team | Expense, paid by that player | their payment covers their own share first; the team owes them the rest | no change |
| Match fee, fine or monthly due | Charge | up | no change |
| Player pays the team | Payment ("Mark paid" or another amount) | down | up |
| Team pays a player back | "We paid" on the player screen | the team owes them less | down |

## Change

- **Payment:** change the amount, date or note. What it cleared is worked out again.
- **Expense:** a new amount or split changes each share. What players already paid is kept; any extra becomes credit.
- **Match fee or ground fee, by editing the match:** charges follow the new fee and line-up. The ground fee is shared by the players who played. Charges changed or removed by hand stay as they are. A charge for a player taken out of the line-up is removed.

## Remove

- **Payment:** the money leaves the fund total and the player owes it again. Only for entries made by mistake. If money was really returned, record "Give money back" instead.
- **Expense:** the charge goes away for everyone. Money already paid for it stays with the player as credit.
- **Fine or charge:** the player no longer owes it. If it was saved as paid, its own payment is removed with it.
- **Match:** its automatic match fees and ground expense are removed. Entries made by hand stay.
- **Player with records:** the player is made inactive. Their records and balance stay.
