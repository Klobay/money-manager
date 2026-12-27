<p align="center">
  <a href="https://klobay-money-manager.onrender.com/"><img src="docs/readme/banner.webp" alt="Know what's yours. Know what you're holding. Money Manager for Android." width="100%"></a>
</p>

<p align="center">
  A free, offline Android app that keeps your own money apart from the money people hand you.
</p>

<p align="center">
  <a href="https://github.com/Klobay/money-manager/releases/latest/download/MoneyManager.apk"><img src="docs/readme/download.svg" alt="Download the app" height="52"></a>
  &nbsp;
  <a href="https://klobay-money-manager.onrender.com/"><img src="docs/readme/website.svg" alt="Open website" height="52"></a>
</p>

<p align="center">
  Version 1.1.0 · Android 8.0 or newer · English and Arabic · MIT License
</p>

<br>

## Their money, not yours

Your brother Yacine gives you 6,000 to shop. You buy olives for 950. The app shows 5,050 left to give back, and your own balance doesn't move.

<p align="center">
  <img src="docs/readme/home.webp" alt="Home screen with balance, held money and recent entries" width="31%">
  <img src="docs/readme/held.webp" alt="6,000 DZD received from Yacine with 5,050 DZD left" width="31%">
  <img src="docs/readme/expense.webp" alt="Expense sheet with a keypad and quick labels" width="31%">
</p>

- Money you hold never counts as your income, and spending it never counts as your spending.
- When you're done, return the rest, move it, or keep it as yours.
- Adding an expense is amount, label, save. The labels you use most are already there.

## Debts, reports, goals

<p align="center">
  <img src="docs/readme/debts.webp" alt="Debts screen showing money owed both ways" width="31%">
  <img src="docs/readme/reports.webp" alt="Reports screen with monthly spending bars" width="31%">
  <img src="docs/readme/goal.webp" alt="Savings goal at 45,000 of 120,000 DZD" width="31%">
</p>

- **Debts** go both ways, with a reminder the day before and on the day.
- **Reports** show weeks, months or years, and which categories took the most.
- **Goals** set money aside without counting it as spent.
- **Budgets** warn you at 90% and when you go over.
- **Repeating entries** record salary, internet or rent on the right day.

## On your home screen

<p align="center"><img src="docs/readme/widgets.webp" alt="Three widgets: Balance, Quick add and Held for others" width="94%"></p>

With the app lock on, widgets and notifications hide amounts unless you allow them.

## Your style

<p align="center">
  <img src="docs/readme/home-purple.webp" alt="Home screen in purple" width="31%">
  <img src="docs/readme/home-light.webp" alt="Home screen in the light theme" width="31%">
  <img src="docs/readme/home-arabic.webp" alt="Home screen in Arabic" width="31%">
</p>

Six colors with a matching icon and widgets, dark and light themes, English and Arabic. Use DZD, EUR and USD side by side. Currencies are never mixed.

<p align="center"><sub>Screens show sample data.</sub></p>

## Install

1. [Download the APK](https://github.com/Klobay/money-manager/releases/latest/download/MoneyManager.apk) on your phone and open it.
2. Allow installs from your browser when Android asks. The app isn't on Google Play, so you may see a warning.
3. Open it and pick your language, currency and color.

Live blur needs Android 12. Older versions get a solid bar instead.

## Privacy

Your records stay on the phone unless you export them. There is no account. The app goes online in one place: the About page reads [updates.json](app/src/main/assets/updates.json) from this repository to see if there is a newer version.

- **Lock** the app with a PIN or your fingerprint.
- **Back up** to one file, or automatically every day to a folder you choose. Backup files are not encrypted, so keep them somewhere private.
- **Export** a day, a month, a year or everything to Excel.

## Build it yourself

You need JDK 17 and the Android SDK (API 35).

```
git clone https://github.com/Klobay/money-manager
cd money-manager
./gradlew :domain:test
./gradlew :app:assembleDebug
```

<details>
<summary><b>How the code is organized</b></summary>

- `:domain` is plain Kotlin with no Android code. It holds the money rules, backup format, Excel writer and tests.
- `:app` holds Room storage, `FinanceRepository`, `AppViewModel` and the Compose interface.
- `ui/kit` holds the shared pieces: pages, sheets, forms, the ring and the logo.
- `docs` holds the website, its screenshots and the APK.

</details>

<details>
<summary><b>Money rules</b></summary>

- Left = original + added + moved in − spent − returned − moved out.
- Returning money and moving it between people are not expenses.
- Goal contributions are set aside from your balance, not spent.
- Balances are always calculated from the records, never stored.

</details>

<details>
<summary><b>Signed builds on GitHub</b></summary>

Every push to the app is built by GitHub Actions and kept as an artifact of its run in the Actions tab. To get a signed APK there, add four repository secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD`. Without them the APK is unsigned and Android will not install it.

</details>

<details>
<summary><b>Known limits</b></summary>

- A debt's interest rate is stored but not applied.
- Excel summaries contain values, not live formulas.

</details>

## Credits

Icons by [Ionicons](https://ionic.io/ionicons) (MIT). Font is [Inter](https://rsms.me/inter/) (OFL 1.1). Blur by [Haze](https://github.com/chrisbanes/haze) (Apache 2.0).

Made by Merqace. Released under the [MIT License](LICENSE).
