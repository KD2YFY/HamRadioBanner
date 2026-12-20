# Publishing Ham Radio Banner on Google Play

This is a step-by-step guide to the Google Play Console, with the text and answers ready to paste in.

## What's already done in the code

- **A separate Google Play build.** Play doesn't allow apps to install their own updates, so the Play version has no self-installer and no "install apps" permission. Google Play keeps it updated instead. The GitHub APK still updates itself as before.
- **An app bundle (.aab).** Play needs this format instead of an APK. Every build now makes one, signed with your existing key. Download it from the build's page on GitHub: **Actions → Build apps → (latest run) → Artifacts → HamRadioBanner-Play-bundle**.
- **Up to date with Play's requirements:** the app targets Android 16 (API 36).
- **A privacy policy:** `PRIVACY.md` in the repository.
- **Store graphics** in `docs/play/`:
  - `icon-512.png`, the store icon
  - `feature-graphic.png`, the 1024 × 500 banner

## 1. Create the app

**Play Console → Create app**

| Field | Answer |
|---|---|
| App name | Ham Radio Banner |
| Default language | English (United States) – en-US |
| App or game | App |
| Free or paid | Free |
| Declarations | Tick both (Developer Program Policies, US export laws) |

## 2. App signing

The first time you upload a bundle, Play asks how the app should be signed.

**Recommended:** choose **"Let Google manage and protect your app signing key"**. The bundle you upload is signed with your existing key, which becomes your *upload key*. Keep the keystore safe as before.

**What to know:** the Play version is then signed by Google and the GitHub APK by your key. Android treats them as the same app with different signatures, so to switch from the GitHub version to the Play version, uninstall the GitHub one first. Settings would need to be entered again.

**The alternative:** you can make the two versions interchangeable by choosing **"Use a different key" → "Export and upload a key from Java keystore"** and uploading your existing `hamradiobanner-release.keystore` with Google's PEPK tool. It's more steps, needs Java on your computer, and the choice can't be undone. Ask if you want help with it.

## 3. Set up your app (Dashboard → "Set up your app")

### Privacy policy

URL: `https://github.com/KD2YFY/HamRadioBanner/blob/main/PRIVACY.md`

You could also post it as a page on kd2yfy.net.

### App access

**All functionality is available without any access restrictions.** No login is needed.

Station API keys are optional extras, so reviewers don't need them.

### Ads

**No, my app does not contain ads.**

### Content rating

Start the questionnaire.

- **Email:** yours.
- **Category:** "All other app types", or "Reference, News or Educational" if offered.
- **Questions:**
  - Violence, sexuality, language, drugs, gambling and similar: **No** to all.
  - User interaction or chat: **No**. Users can't talk to each other.
  - Shares location with others: **No**.
  - Digital purchases: **No**.
  - News: if asked, **yes**, it shows headlines from public ham radio news feeds (ARRL, Amateur Radio Newsline, DX-World).

The expected rating is **Everyone / PEGI 3**.

### Target audience and content

- **Target age groups:** 18 and over, or 13+ if you prefer. Don't tick under-13 groups, or extra family-policy rules apply.
- **Appeals to children:** No.

### News apps

**No.** It isn't a news publication. It shows a few headlines as one feature of a station display.

### Data safety

Paste these answers.

| Question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | **Yes**. The weather location goes to the weather services, which Google counts as "collected" even though you never see it. |
| Is all user data encrypted in transit? | **Yes** (HTTPS everywhere) |
| Do you provide a way for users to request that their data be deleted? | **No**. There are no accounts and nothing is stored off the device; uninstalling deletes everything. If the form insists, use the GitHub Issues link. |

Data types to select:
- **Location → Approximate location**
  - Collected: **Yes**. Shared: **No**. The weather and space-weather services are service providers acting on the app's behalf.
  - Processed ephemerally: **Yes**.
  - Required or optional: **Optional**. Users can type any town, and the VHF outlook can be turned off.
  - Purpose: **App functionality**.

Leave everything else unselected: personal info, financial info, messages, photos, files, contacts, app activity, web browsing, device IDs. The background picture never leaves the phone.

### Government apps, financial features, health

No, none, and none.

## 4. Store listing (Grow → Store presence → Main store listing)

**App name:** Ham Radio Banner

**Short description (80 characters max):**
```text
UTC clocks, weather, HF/VHF band conditions and ham news for your shack
```

**Full description:**
```text
Turn a phone or an old tablet into a dedicated display for your ham shack.

Ham Radio Banner shows everything you glance at while operating, in big, readable type:

• Your callsign, with UTC and local clocks and the date
• Live weather: temperature, conditions, today's high/low and a 24-hour high/low for daily observations
• Your own weather station: Weather Underground, Ambient Weather or Ecowitt, or the nearest NWS station, a CWOP/APRS backyard station or Synoptic Data
• Sunrise and sunset in local time (AM/PM or 24-hour) or UTC, for grey-line DX
• Solar and propagation ticker: solar flux (SFI), A and K index, X-ray, solar wind and Bz, plus HF band conditions for day and night. Choose which bands scroll.
• VHF outlook: aurora chance, 6 m F2 and sporadic-E season
• Ham radio news ticker: ARRL, Amateur Radio Newsline, DX-World or any RSS feed you like. Tap a headline to read the story.
• Make it yours: background colour or your own photo behind the tickers, and adjustable ticker transparency

Free and open source (MIT licence). No ads, no account, no tracking. Your settings stay on your device.

There's also a free desktop version for Windows, macOS and Linux that docks to the top of your screen like a taskbar. Find it in the app under Settings → Updates → Get it on your computer.

Solar data courtesy of N0NBH (HamQSL) and NOAA SWPC. Weather by Open-Meteo and the US National Weather Service.

73 de KD2YFY
```

| Field | What to use |
|---|---|
| App icon | `docs/play/icon-512.png` |
| Feature graphic | `docs/play/feature-graphic.png` |
| Phone screenshots | **At least 2** taken on your phone. Good ones: the shack display sideways (landscape), the display upright, and the Settings screen. Use the phone's power + volume-down screenshot. |
| Tablet screenshots | Optional, but worth it if you use it on a tablet. 7" and 10" screenshots let it be listed as "designed for tablets". |
| Category | **Tools** (or Weather) |
| Tags | Weather, Tools, Utilities |
| Contact email | One you're happy to show publicly |
| Website | `https://github.com/KD2YFY/HamRadioBanner` (or kd2yfy.net) |

## 5. Testing before you can go public

Google requires **new personal developer accounts** to run a **closed test** before releasing to everyone:
- at least **12 testers**
- opted in for **14 days in a row**

**Test and release → Testing → Closed testing → Create track:**
1. Add testers by email, or with a Google Group. Fellow hams from your club or Reddit are ideal.
2. **Create new release** → upload `HamRadioBanner-Play.aab` → release name e.g. `1.8.4` → release notes → **Save → Review → Start rollout**.
3. Send testers the opt-in link from the track's **Testers** tab. They must opt in **and** install it from Play.
4. After 14 days with 12+ testers, apply for production access from the Dashboard. Google asks a few questions about the test.

If your account is an **organization** account, or older than November 2023, you can skip this and go straight to **Production**.

## 6. Every later release

Each new version builds its `.aab` automatically, attached to that release's run under **Actions** as **HamRadioBanner-Play-bundle**. Upload it under **Test and release → Production (or your testing track) → Create new release**.

Uploading to Play can be automated later with a Google service account if you want. Ask when you're ready.
