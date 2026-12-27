# Money Manager

An offline Android app that separates your own money from the money you hold for other people.

If your brother gives you 6,000 to shop, the app keeps that 6,000 apart from your balance, tracks what you spend from it, and shows what is left to give back.

## What it does

- Income, expenses and money received from others, in DZD, EUR and USD. Currencies are never mixed.
- Debts in both directions, with repayments and due dates.
- Budgets, savings goals, people, categories and one-tap labels.
- Weekly, monthly and yearly reports.
- Repeating entries, debt reminders, budget alerts and a daily reminder.
- PIN and fingerprint lock.
- Three home screen widgets: Balance, Quick add and Held for others.
- Export to Excel, a one-file backup you can restore, and an automatic daily backup to a folder you choose.
- English and Arabic, dark and light themes, six colors with a matching launcher icon.

Your records never leave the phone unless you export them. The only network request is on the About page, which reads [updates.json](app/src/main/assets/updates.json) from this repository to see if there is a newer version. Backup files are not encrypted, so keep them somewhere private.

## Build

Needs JDK 17 and the Android SDK (API 35). Runs on Android 8.0 and later. The live blur needs Android 12; older versions get a solid bar.

```
./gradlew :domain:test
./gradlew :app:assembleDebug
```

Every push is built by GitHub Actions and kept as an artifact of its run in the Actions tab. To get a signed APK there, add four repository secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`. Without them the APK is unsigned and Android will not install it.

## Structure

- `:domain` is plain Kotlin with no Android code. It holds the money rules, backup format, Excel writer and tests.
- `:app` holds Room storage, `FinanceRepository`, `AppViewModel` and the Compose interface.
- `ui/kit` holds the shared pieces: pages, sheets, forms, the ring and the logo.

## Money rules

- Left = original + added + moved in − spent − returned − moved out.
- Money you hold for someone never counts as your income or your spending.
- Returning money and moving it between people are not expenses.
- Goal contributions are set aside from your balance, not spent.
- Balances are always calculated from the records, never stored.

## Known limits

- A debt's interest rate is stored but not applied.
- Excel summaries contain values, not live formulas.

## Credits

- Icons: [Ionicons](https://ionic.io/ionicons), MIT License.
- Font: [Inter](https://rsms.me/inter/), SIL Open Font License 1.1.
- Blur: [Haze](https://github.com/chrisbanes/haze), Apache License 2.0.
