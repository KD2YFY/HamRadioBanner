# Privacy Policy: Ham Radio Banner

_Last updated: December 20, 2026_

Ham Radio Banner is a free, open-source shack display for amateur radio operators, made by KD2YFY. This policy covers the Android app (Google Play and GitHub versions) and the desktop app for Windows, macOS and Linux.

**In short:** there are no accounts, ads, analytics or tracking. Your settings stay on your device. The app only contacts the public data services listed below to show the information you've asked for.

## What stays on your device

Everything you enter stays in the app's own storage on your device and is never sent to the developer:
- your callsign
- your weather location
- your settings
- any weather station IDs and API keys
- your news feeds
- any background picture you choose

Uninstalling the app deletes all of it.

## What the app sends, and to whom

To show the weather, band conditions and news, the app downloads data from these services. Like any website, each one sees your device's IP address when the app connects to it.

| Service | Why | What it receives |
|---|---|---|
| Open-Meteo (open-meteo.com) | Weather forecast, and turning the place you typed into map coordinates | The location you typed, then its coordinates |
| ipapi.co | Finding your approximate area, **only if you leave the location blank** | Your IP address (that's how it estimates your location) |
| US National Weather Service (api.weather.gov) | Readings from your nearest weather station, if you choose that option | Your coordinates or the station ID |
| Weather Underground, Ambient Weather, Ecowitt, aprs.fi, Synoptic Data | Readings from your own or a nearby station, **only if you set one up** | The station ID and the API keys you entered, sent only to that service |
| KD2YFY.net (the developer's website) and HamQSL.com | Solar and HF band conditions | Nothing beyond the request itself |
| KD2YFY.net and NOAA Space Weather Prediction Center | The VHF outlook (aurora chance) | Your approximate location, rounded to about 10 km, if the VHF outlook is turned on |
| The news sites you chose (ARRL, Amateur Radio Newsline and DX-World by default) | News headlines | Nothing beyond the request itself |
| GitHub (github.com) | Showing the download links for your other devices, and update checks in the GitHub version | Nothing beyond the request itself |

All connections use encrypted HTTPS.

The developer's website (KD2YFY.net) only passes along public space-weather data. It doesn't store your location, and it doesn't use any request to identify you. Like most websites, its hosting provider may keep standard short-term server logs, such as IP addresses, for security.

Each third-party service handles its data under its own privacy policy.

## What the developer collects

Nothing. The developer doesn't collect, store, sell or share any personal information. Nothing about you is used for advertising.

## Location

The app doesn't use your device's GPS or location permission. It uses the place you type in Settings or, if you leave that blank, an approximate area based on your IP address. You can type any town or ZIP code you like.

## Children

The app is made for amateur radio operators and isn't directed at children under 13.

## Changes

If this policy changes, the new version will be posted here with a new date. The full history is in this project's GitHub repository.

## Contact

Questions? Open an issue at https://github.com/KD2YFY/HamRadioBanner/issues or contact KD2YFY through https://kd2yfy.net.
