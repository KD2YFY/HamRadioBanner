# Ham Radio Banner

A free, always-on-top desktop banner for your shack. It shows your **callsign**, **UTC and local time**, **live weather**, **solar and band conditions**, and **ham radio news** at a glance. It runs on Windows, macOS and Linux, and there's an Android app for a phone or tablet shack display.

![Ham Radio Banner: callsign, UTC and local clocks, weather, a solar/propagation ticker and a news ticker](assets/banner.png)

**Features**
- **Clocks:** UTC and local time with the date, in big, readable digits.
- **Weather:** current temperature and conditions (sunny, rain, snow, windy…), today's high/low, and a 24-hour high/low ending at a set time (6:30 AM by default) for daily observations.
- **NWS weather alerts:** watches, warnings and advisories for your location (US) appear in a coloured bar; click or tap it for the full text.
- **Sunrise and sunset:** today's times at your location, in local time (AM/PM or 24-hour) or UTC, for grey-line DX.
- **Real station readings:** from your nearest NWS station (US), a CWOP/APRS backyard station, Synoptic Data, or **your own** Weather Underground, Ambient or Ecowitt station.
- **Solar and propagation ticker:** SFI, A/K index, X-ray, solar wind and Bz, HF band conditions day/night, and a VHF outlook (aurora, 6m F2, sporadic-E), from N0NBH/HamQSL and NOAA.
- **News ticker:** headlines from any RSS feed (ARRL, Newsline and DX-World to start). Click a headline to read the story.
- **Fits your shack:** stays on top, docks to the top of the screen like a taskbar, shows one banner per monitor, and has adjustable font sizes for every part.
- **Easy to run:** starts with your computer, updates with one click, and needs no Python or account.

| Download | |
|---|---|
| **Windows / macOS / Linux** | [Latest release](../../releases/latest): download the zip for your computer, unzip it, and run **HamRadioBanner** |
| **Linux** | `.deb` (Mint/Ubuntu/Debian), `.rpm` (Fedora) and Arch packages on the [latest release](../../releases/latest) |
| **Android** | [HamRadioBanner-Android.apk](../../releases/latest/download/HamRadioBanner-Android.apk), or scan the QR code in the desktop app's **Settings → Updates** |

<details><summary>Settings window screenshot</summary>

![Settings window](assets/settings.png)
</details>

Free and open source under the [MIT License](LICENSE). No ads, accounts or tracking: see the [privacy policy](PRIVACY.md). Bug reports and ideas are welcome in [Issues](../../issues).

---

## Install

Pick **one** of these options.

### Option A: Download the app (easiest, no Python needed)

1. Go to the [**Releases**](../../releases) page.
2. Download the zip for your computer: `HamRadioBanner-Windows.zip`, `HamRadioBanner-macOS.zip` or `HamRadioBanner-Linux.zip`.
3. Unzip it and double-click **HamRadioBanner**.

No downloads on the Releases page yet? Use Option B for now.

> **Windows:** if SmartScreen says "Windows protected your PC", click **More info → Run anyway**.
> **Mac (Apple Silicon: M1 and newer):** drag **HamRadioBanner** into your **Applications** folder first, since updates can't replace it while it's in Downloads. The app isn't signed with a paid Apple certificate, so macOS blocks it the first time:
> 1. Double-click it, and when macOS says it can't be opened, click **Done**.
> 2. Open **System Settings → Privacy & Security**, scroll down to the message about HamRadioBanner, and click **Open Anyway**.
>
> If macOS says the app **"is damaged and can't be opened"**, open Terminal and run `xattr -dr com.apple.quarantine /Applications/HamRadioBanner.app`, then open it again. The banner's icon appears in the menu bar at the top right.

### Linux: install the package (recommended)

Download the package for your distribution from the [latest release](../../releases/latest) and install it like any other app:

| Distribution | File | Install |
|---|---|---|
| **Linux Mint, Ubuntu, Debian** | `hamradiobanner_…_amd64.deb` | Double-click it, or `sudo apt install ./hamradiobanner_*_amd64.deb` |
| **Fedora** | `hamradiobanner-….x86_64.rpm` | `sudo dnf install ./hamradiobanner-*.x86_64.rpm` |
| **Arch** | `hamradiobanner-…-x86_64.pkg.tar.zst` | `sudo pacman -U hamradiobanner-*-x86_64.pkg.tar.zst` |

**Ham Radio Banner** appears in your applications menu, and you can also run `hamradiobanner` from a terminal. Remove it through your package manager as usual (e.g. `sudo apt remove hamradiobanner`). To update, install the newer package the same way. The banner tells you when one is out.

The packages run on 64-bit PCs with Linux Mint 21 or newer, Ubuntu 22.04 or newer, Debian 12 or newer, current Fedora, and Arch. On a Raspberry Pi, use Option C.

On Wayland desktops (the default on newer Ubuntu and Fedora), the banner runs through XWayland so that it can stay on top, remember its position and dock.

<details><summary>Alternative: install script (no root needed, updates itself)</summary>

The script installs into your home folder (`~/.local/share/HamRadioBanner`) instead of system-wide, adds a menu entry and desktop icon, and the banner can then update itself with one click. To read the script before running it:

```bash
curl -fsSLO https://raw.githubusercontent.com/KD2YFY/HamRadioBanner/main/install-linux.sh
```

```bash
less install-linux.sh
```

```bash
bash install-linux.sh
```

If you used the script before and switch to a package, remove the old copy first (see [Uninstall](#uninstall)).
</details>

### Android phone or tablet

1. On your phone, download [**HamRadioBanner-Android.apk**](../../releases/latest/download/HamRadioBanner-Android.apk). If the desktop banner is running, you can scan the QR code in **Settings → Updates** instead.
2. Open the downloaded file and tap **Install**. If Android asks, allow your browser to install apps.
3. Open **Ham Radio Banner** and enter your callsign in its Settings.

> **"Harmful app blocked" / Play Protect warning:** Google Play Protect warns about apps it hasn't reviewed yet, especially ones installed outside the Play Store that can update themselves. Ham Radio Banner is open source, has no ads or tracking, and only uses the internet (for weather, solar data, news and update checks) and permission to install its own updates. To install it anyway, tap **More details → Install anyway**. If Play Protect asks to scan the app, you can tap **Don't send** or **Scan app**; either is fine.

The Android app has the same clocks, weather (including your own station), propagation, VHF outlook and news, plus a custom background. It checks for updates daily and can install them by itself (**Settings → Updates**). Its **Get it on your computer** button shares the desktop downloads.

### Option B: Double-click launcher (needs Python 3.9+)

1. Install Python from [python.org](https://www.python.org/downloads/). On Windows, tick **"Add python.exe to PATH"** during install.
2. Download this project with the green **Code → Download ZIP** button and unzip it.
3. Double-click the launcher for your system:
   - **Windows:** `Start Banner (Windows).bat`
   - **Mac:** `Start Banner (Mac).command`
   - **Linux:** `./start_banner.sh`

The first launch takes about a minute because it installs what the banner needs. Later launches are instant.

### Option C: For Python users

```bash
pipx install git+https://github.com/KD2YFY/HamRadioBanner.git
```

```bash
hamradiobanner
```

---

## First run

On first run, a small window asks for your **callsign**. Your timezone is detected automatically, and so is your weather location. Click **Save** and you're done. A **Ham Radio Banner** shortcut with the antenna icon is added to your desktop. From then on, the banner starts by itself whenever you turn on the computer.

## Using it

| To…                       | Do this                                                  |
|---------------------------|----------------------------------------------------------|
| Move it                   | Click and drag anywhere on the banner                    |
| Resize it                 | Drag the bottom-right corner                             |
| Match sizes (multi-screen)| Resize one banner, then **Right-click → Make all banners this size** |
| Change settings           | **Right-click → Settings…** (or double-click the banner) |
| Update the weather now    | **Right-click → Refresh Weather**                        |
| Check for a new version   | **Right-click → Check for Updates…** (or the button in Settings) |
| Get the desktop shortcut back | **Settings → Create desktop shortcut**               |
| Quit                      | **Right-click → Quit**, or use the tray icon             |
| Find a hidden banner      | Click the tray icon (orange antenna tower), or start the banner again; it comes to the front |

The banner remembers its position and size between runs. A tray icon (an orange antenna tower) also appears in your system tray or menu bar, so you can find the banner or quit it. On Windows, the icon may be hidden under the **^** arrow by the clock; drag it onto the taskbar to keep it in view.

## Settings

All settings can be changed from **Right-click → Settings…**, organized in tabs: **General** (callsign, timezone, screens, on top, dock, startup), **Weather**, **Station data**, **Propagation**, **News**, **Text sizes** and **Updates**.

- **Callsign:** your amateur radio callsign.
- **Local timezone:** start typing to search, e.g. `New_York` or `London`.
- **Weather location:** leave blank to detect it automatically. If a place name isn't found, Settings offers the closest match (e.g. *Did you mean Gansevoort, NY?*); a ZIP code always works. You can also enter a town and state such as `Warrensburg NY` or `Albany, NY`, a ZIP code such as `12885`, a place such as `London, United Kingdom`, or coordinates such as `42.65, -73.75`. Include the state, since many towns share a name.
- **Temperature:** °F or °C.
- **Weather refresh:** how often to update, in minutes.
- **Weather:** untick **Show weather** to remove the weather from the banner completely. Nothing is downloaded for it while it's off.
- **Conditions:** show the current conditions after the temperature. These are *Sunny/Clear*, *Mostly sunny*, *Partly cloudy*, *Cloudy*, *Fog*, *Drizzle*, *Rain*, *Showers*, *Freezing rain*, *Snow* and *Thunderstorm*, plus *Windy (gusts 35 mph)* when it's breezy. They come from the weather model, which works worldwide. When an NWS station supplies the current temperature, its own observed description is used instead (e.g. *Light snow*). Off by default.
- **High/low:** show or hide today's forecast high and low.
- **24-hour:** show the highest and lowest temperatures over the 24 hours ending at a set time. The default is 6:30 AM, like a daily weather observation, and you can change it. It rolls over to the new day at that time.
- **Station data:** where the 24-hour high/low comes from. The banner shows the source: `24h KGFL→6:30a`, `24h home→6:30a`, or `24h model→6:30a` when it had to fall back to the model.
  - **NWS weather station (US):** real thermometer readings from an official National Weather Service station, usually the nearest airport. Leave **Station ID** blank to use the nearest one, or type an ID such as `KGFL` or `KALB`. No account needed. Outside the US, it falls back to the model.
  - **Weather model:** Open-Meteo's 15-minute model data for your location, anywhere in the world.
  - **CWOP / APRS weather near you (aprs.fi):** backyard stations from the Citizen Weather Observer Program; many of them also feed Weather Underground. You don't need a station of your own.
    1. Sign up free at [aprs.fi](https://aprs.fi/) and copy your API key from *Account settings*.
    2. Find a station near you on the aprs.fi map (weather stations have a WX icon) and enter its callsign or CWOP ID, e.g. `KD2XXX-13` or `EW1234`.

    aprs.fi only gives the *latest* reading, so the banner records the station every 10 minutes and shows the 24-hour high/low once it has a full day of readings. Until then it shows *collecting (6h of 24)*. If the computer is off for more than 2 hours, it collects again rather than show a high/low that may have missed the overnight low.
  - **Synoptic Data, stations near you:** combines 100,000+ stations (CWOP backyard stations, schools, DOT road sensors…) with full history, so the 24-hour high/low works right away. [Request a free open-access token](https://synopticdata.com/open-access) and paste it in. Leave **Station ID** blank for the nearest station within 15 miles, or enter one.
  - **My station:** your own home weather station. It supplies both the current temperature and the 24-hour high/low. Click **Test station** to check that it connects.
    - **Weather Underground:** your station ID (like `KNYWARRE12`) and the API key from *wunderground.com → My Profile → API Keys*, which is free for station owners. Davis, Acurite and other stations that upload to Weather Underground work this way.
    - **Ambient Weather:** an API key and an Application key from *ambientweather.net → Account → API Keys*. A MAC address is needed only if you have more than one station.
    - **Ecowitt:** your station's MAC address, plus the API key and Application key from *ecowitt.net → User Profile → Private Center*.

    **Also use the station for the current temperature** (on by default) takes the current temperature from the station too: the latest NWS reading (ignored if over 2 hours old), or your own station's live reading. Untick it to use the station only for the 24-hour high/low.

    Your keys are saved in `config.ini` on your own computer and are only sent to your station's service.
- **Text sizes:** font sizes in points, like in a document. Any size from 6 to 72 pt works, and the banner resizes to fit. The defaults are:
  - **Callsign:** 14 pt
  - **Clock times:** 18 pt
  - **Date:** 10 pt
  - **Clock labels** ("UTC", "New York"): 8 pt
  - **Temperatures:** 14 pt; this covers the town name and the readings
  - **WX labels** ("WX", "24h"): 8 pt
  - **Conditions** ("Cloudy", "Light snow"): 11 pt
  - **Ticker:** 11 pt
- **Show on:** *One screen*, or *Every screen* for a separate banner on each monitor. Drag each banner where you want it on its monitor; every position is remembered, and banners appear or disappear as you plug in or unplug monitors.
- **Install updates automatically:** install new versions without asking. See [Updating](#updating).
- **Show solar & band conditions ticker:** off by default. When ticked, a second line scrolls under the clock. It shows SFI, sunspots, A and K index, X-ray, solar wind, Bz, geomagnetic field and noise. It also shows HF band conditions for day and night, and a VHF outlook: Aurora Likely or Watch, Possible 6m F2, E-skip Season, or Flat/Tropo. The VHF outlook is based on NOAA's aurora model, the 30-minute Bz and the Kp forecast, plus HamQSL's sporadic-E flags. Colors run green (good), yellow (fair) and red (poor). The data refreshes hourly.
- **Ticker speed:** Slow, Normal or Fast.
- **Choose what the propagation ticker shows** (Propagation tab): the solar numbers, each HF band group (80–40m, 30–20m, 17–15m, 12–10m), the VHF outlook, and each sporadic-E or aurora item (6m, 4m, 2m, aurora). Untick the bands you don't operate, and only the rest scrolls. HamQSL rates HF in those four groups, so there's no separate 160m rating.
- **News ticker (News tab):** a second scrolling row with headlines from news feeds (RSS or Atom). It's off by default.
  - **Feeds:** put one per line. A website's normal address works too, since the banner finds the feed the site advertises. You can put a short name first: `ARRL | https://www.arrl.org/arrl.rss`.
  - **Starter feeds:** ARRL, Amateur Radio Newsline and DX-World are filled in. Delete them or add your own: local news, your club's site, NWS alerts, anything with a feed.
  - **Display:** headlines from the different feeds take turns, each labelled with its source. A feed that can't be read shows *couldn't load* in the ticker.
  - **Click a headline to read the full story** in your web browser. The row pauses while your mouse is over it, and the pointer turns into a hand over a headline. Dragging from the gaps between headlines still moves the banner.
  - **Options:** set the number of headlines per feed, the refresh time and the scroll speed here, and the text size on the Text sizes tab.
- **Always on top of other windows:** on by default. The banner stays above your other programs and has no taskbar button; use the tray icon to find it. Turn it off and the banner acts like a normal window with its own taskbar button.
- **Dock to top of screen:** off by default. When ticked, the banner becomes a full-width bar across the top of the screen, like a taskbar. Other windows, even maximized ones, fit underneath it instead of covering it. Full-screen games and videos can still use the whole screen. Untick it and the banner goes back to where you had it. With *Show on: Every screen*, each monitor gets its own docked bar. Docking works on Windows and on most Linux desktops (X11). On a Mac it pins the banner under the menu bar, but macOS doesn't let apps reserve screen space, so other windows can still go over it.
- **Start when the computer starts:** the banner opens by itself when you log in. This is on by default for new installs. Untick it to stop.

Settings are saved to `config.ini` next to the program. You can also edit that file in a text editor; changes (such as a different operator's callsign) show up within a second, no restart needed. If you installed with pipx or use the Mac app, `config.ini` is kept in your user settings folder instead. See `config.example.ini` for the format.

## Accessibility

- **Stop the scrolling:** set **Ticker speed** to **Still** (desktop: Settings → Propagation and News), or turn off **Scroll the tickers** (Android: Settings → Display). A still ticker can be read with the mouse wheel (desktop) or by swiping it (Android). On Android the tickers also stand still when the system **Remove animations** setting is on.
- **Screen readers:** the tickers' full text is available to screen readers (NVDA, VoiceOver, Orca, TalkBack). On the desktop, every news headline is also listed under **right-click → Headlines** (or the tray icon menu), where you can open it with the keyboard.
- **Text size:** every part of the banner has its own font size (desktop: Settings → Text sizes; Android: Settings → Display → Text size), and the Android app follows the system font size.
- **Colour:** band conditions are always written out (Good / Fair / Poor), not shown by colour alone.

Found something that's hard to use with your setup? Please [open an issue](../../issues).

## Updating

The banner checks for a new version once a day. To check right away, use **Right-click → Check for Updates…** or **Check for updates now** in Settings. When one is out, **⬆ Update available** appears on the banner.

- **One click:** right-click → **Install update now**. The banner downloads the new version, swaps it in and restarts itself in a few seconds. Your settings are kept.
- **Fully automatic:** turn on **Settings → Install updates automatically**, and new versions install by themselves with no click needed.

If the banner can't update itself, the menu shows **Download update…** instead and opens the Releases page. Download the new zip and unzip it over your old folder. This happens when the program is in a protected folder, or on a Mac when the app is still in Downloads (move it to Applications). If you installed with pipx, run `pipx upgrade hamradiobanner`.

**Android:** the app updates itself the same way; turn on **Install updates automatically** in its Settings, or tap the update chip when one appears. If you tried the 1.8.0-beta.1 preview, uninstall it once before installing 1.8.0, because that preview used a temporary signing key.

> Versions before 1.2.0 can't install updates themselves. Download 1.2.0 by hand once, and later versions will update themselves.

## Uninstall

First, so nothing is left starting at login: **right-click the banner → Settings → General**, untick **Start when the computer starts**, click **Save**, then **right-click → Quit**. After that:

**Windows:** delete the `HamRadioBanner` folder you unzipped (your settings are inside it) and the **Ham Radio Banner** shortcut on your desktop.

**macOS:** drag **HamRadioBanner** from Applications to the Trash and delete the shortcut on your desktop. To remove your settings too:

```bash
rm -rf ~/Library/Preferences/HamRadioBanner
```

**Linux, installed from a package:** remove it with your package manager:

```bash
sudo apt remove hamradiobanner
```

On Fedora use `sudo dnf remove hamradiobanner`, and on Arch use `sudo pacman -R hamradiobanner`. Then delete the desktop icon if you have one. To remove your settings too:

```bash
rm -rf ~/.config/HamRadioBanner
```

**Linux, installed with the script:** this removes the program, its settings, the menu entry, the icon and the start-at-login entry:

```bash
rm -rf ~/.local/share/HamRadioBanner ~/.local/share/applications/hamradiobanner.desktop ~/.local/share/icons/hamradiobanner.png ~/.config/autostart/hamradiobanner.desktop
```

Then delete the **Ham Radio Banner** icon on your desktop. If you're switching from the script to a package, run the same command first, so you don't end up with two menu entries.

## Credits

Weather from [Open-Meteo](https://open-meteo.com/). Automatic location from [ip-api.com](https://ip-api.com/).
Solar and band conditions from N0NBH ([hamqsl.com](https://www.hamqsl.com/solar.html)), and aurora and Kp data from [NOAA SWPC](https://www.swpc.noaa.gov/), both served through [KD2YFY.net/solar](https://kd2yfy.net/solar).

---

### For the maintainer: publishing a release

First change `__version__` near the top of `banner.py` to the new number (e.g. `"1.2.0"`) and commit it. The build stops with an error if that number doesn't match the version you release.

To publish a test build that nobody is offered automatically, use a version with a dash, such as `v1.4.0-beta.1`. It becomes a GitHub pre-release that only people who download it by hand will get.

The **Build apps** GitHub Action builds the Windows, macOS and Linux downloads and puts them on the Releases page. To publish a new version: go to the **Actions** tab, pick **Build apps**, click **Run workflow**, enter a version such as `v1.2.0`, and click the green button. Pushing a version tag does the same:

```bash
git tag v1.1.0
```

```bash
git push origin v1.1.0
```
