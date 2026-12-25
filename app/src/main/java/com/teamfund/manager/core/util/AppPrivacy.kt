package com.teamfund.manager.core.util

/** Local privacy disclosure. The public policy also needs the publisher's contact details. */
object AppPrivacy {
    val disclosure = """
        SquadTally: privacy and data
        Updated December 25, 2026
        Publisher: S&Ainnovation
        Privacy and support: sainnovation14@gmail.com

        Information you enter
        SquadTally stores team names, player names and optional phone numbers, match details, expenses, contributions and settlements on your device. This information supports your roster, fixture schedule and financial records.

        Storage and access
        SquadTally works locally and has no online account or team synchronization service. Anyone who can access your unlocked device may be able to view your team records. Protect your device and obtain permission before entering another person's contact details.

        Sharing and exports
        CSV exports, match details, payment reminders and the team list are shared only when you choose a receiving app. That app handles the shared content under its own privacy policy. Exports can contain player names and financial information; choose recipients carefully.

        Device backups
        Android may back up and restore app data according to your device and account settings. Manage these backups through Android and your backup provider. CSV exports are reports, not backups.

        Backup files you make
        Back up in Settings saves all records and settings to one file in the place you choose, such as this phone or your cloud storage. The file has no password. It holds player names, phone numbers, money records and the payment account you entered, so keep it private. SquadTally does not upload it. Before a restore, SquadTally keeps one copy of the current records on this phone until the next restore or Delete everything.

        Retention and deletion
        Records remain locally until you delete them or use Settings → Delete everything. Deactivating a player keeps their financial history. Delete everything removes this app's local teams and records, but does not delete backup files or files already exported, shared copies or device backups. Manage those copies separately in their receiving apps and backup settings.

        Payments
        SquadTally records payments for bookkeeping. It does not transfer money. You can enter the account number and name where players should pay you. They stay on your device and appear only in messages and pictures you choose to share. SquadTally never asks for a PIN, password or card details.

        Permissions and external services
        You choose files through Android's file picker. Sharing uses Android's share sheet. Google Play on your phone tells the app when a new version is ready, and downloads it if you agree. SquadTally does not request notification permission and sends nothing by itself. When you choose to remind a player, a messaging app on your phone opens with the message, the amount owed and, if you saved it, the player's phone number. You press send in that app. Opening public policy or support links uses your chosen external app, which may process connection information under its own policy.

        Children and team members
        Team managers are responsible for permission to enter players' details, including permission from a parent or guardian where required. Enter only information needed for team administration.

        Changes
        Review this disclosure and the published privacy policy when updating the app. Contact S&Ainnovation at sainnovation14@gmail.com for privacy questions. Support emails are used to answer your enquiry and retained only as needed to resolve it and meet applicable obligations. Request deletion through the same address.
    """.trimIndent()
}
