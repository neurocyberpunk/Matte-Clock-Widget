# Matte Clock

**English** · [Русский](README.ru.md)

Home screen widgets for Android: a clock, living weather and the price of a cryptocurrency, in matte black with soft light. Free, without ads, accounts or tracking.

![A day in all four designs](docs/day.webp)

## Install

1. Download [matte-clock-1.3.4.apk](download/matte-clock-1.3.4.apk?raw=true).
2. Open it on the phone. Android asks once whether your browser may install apps: allow it.
3. Open Matte Clock and press **+ Add** under a design, or hold a finger on the home screen → Widgets → Matte Clock.

It needs Android 13 or newer.

## What it can do

- **Four designs:** Dial, Pages, Gauges and Horizon. Each has its own layouts, from about 2×1 to 4×5 cells.
- **Only what changes moves.** A new minute turns the page or rolls the digit. The price and the weather stay where they are until they change.
- **Living weather.** Sun rays, clouds, fog, rain, snow, thunderstorms and stars move across the whole widget while the home screen is visible. You can switch this off.
- **Any city.** The weather comes from where you are, or from a city you choose. Each widget can have its own.
- **277 coins,** with a chart for a day, a week, a month or a year. Each widget can have its own coin and chart.
- **Ten themes,** each dark and light, with adjustable transparency.
- **Three touch targets.** The clock, the weather and the price each open an app of your choice.
- **35 languages.**

![Six kinds of weather](docs/weather.png)

![Ten themes](docs/themes.png)

## Privacy

There is no account and no analytics. The app talks to two services:

- **Open-Meteo** gets the coordinates of the place, rounded to about a kilometre, and what you type into the city search.
- **Kraken** gets the code of the coin.

Both see the IP address of the phone, as any website does. The name of the place where you are comes from Android itself, which usually asks Google.

The location permission is optional: choose a city instead.

## Build it yourself

You need JDK 17 or newer and the Android SDK 35.

```bash
./gradlew assembleRelease      # app/build/outputs/apk/release/app-release.apk
./gradlew testReleaseUnitTest  # draws every design, theme and language into app/build/look/
```

Without `keystore.properties` the APK is signed with the debug key of your computer. Android does not install it over a released version: remove that one first.

To sign with your own key, create `keystore.properties`:

```properties
file=my-key.jks
alias=my-alias
password=my-password
```

### Where things are

| What | Where in `app/src/main/java/app/softclock/` |
|---|---|
| The four designs | `Face.kt` (shared parts and Dial), `PagesFace.kt`, `GaugesFace.kt`, `HorizonFace.kt` |
| Themes and colours | `Theme.kt` |
| Relief, shadows, hands | `Soft.kt` |
| Weather layers | `Sky.kt` |
| Loading weather, prices and cities | `Feed.kt` |
| Adding a widget from the app | `Ask.kt` |
| The screen of the app | `MainActivity.kt`, `Sheets.kt`, `Coins.kt`, `Cities.kt`, `Taps.kt`, `Parts.kt` |

Some files are made by scripts. Change the script, not the result:

- `gen.py` makes the widget layouts, the animations, the weather icons and the texts in `res/`.
- `texts.py` holds all texts in 35 languages.
- `digits/make.py` works out how the thin digits of Horizon flow into each other.
- `previews.py`, `samples.py`, `towns.py` and `show.py` make the previews, the test prices, the list of cities and the film of a day.

### Why nothing blinks

At every update Android applies all earlier orders to a widget again. If an order starts an animation, that animation runs again each minute. Here every digit has two sides, and only a switch from one side to the other moves it. The same order given again changes nothing. `TurnTest` checks this.

## Data and licences

- The code is under the [MIT licence](LICENSE).
- Weather data by [Open-Meteo.com](https://open-meteo.com/), under CC BY 4.0. Their free service is for non-commercial use.
- City names from [GeoNames](https://www.geonames.org/), under CC BY 4.0.
- Prices from the public market data of [Kraken](https://www.kraken.com/). Commercial use needs their permission.
- The digits are from Google Sans Flex, under the SIL Open Font License (`app/src/main/assets/OFL.txt`).
- Coin symbols from [web3icons](https://github.com/0xa3k5/web3icons) by 0xa3k5, under the MIT licence. The logos belong to their projects.
- The names of the themes say where a palette comes from. This project has no connection to those brands, films or companies.

If you publish your own version with ads or paid features, you need your own agreements with Open-Meteo and Kraken.
