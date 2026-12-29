<p align="right"><b>English</b> · <a href="README.it.md">Italiano</a></p>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/readme/banner-dark.svg">
  <img src="docs/readme/banner-light.svg" width="100%" alt="A search field of glass and, above it in a fan, what it finds: apps, people, events, music, a light of the house, chats, files, settings and the web">
</picture>

<h1 align="center"><img src="docs/readme/icon.svg" alt="" width="44" height="44" align="top"> myGlass</h1>

<p align="center">
  <b>One search for your apps, your people, your&nbsp;events and your house.</b><br>
  A glass Home screen for GrapheneOS.
</p>

<p align="center">Free software (AGPL-3.0)&nbsp;· no root, no ADB&nbsp;· no ads, no tracking, no Google Play Services&nbsp;· the network only for the web results you ask for&nbsp;· Android 13 or newer</p>

<p align="center">
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/SirioNero/myGlass"><b>Add&nbsp;to&nbsp;Obtainium</b></a>&nbsp;&nbsp;·&nbsp;
  <a href="https://github.com/SirioNero/myGlass/releases/latest"><b>Download&nbsp;the&nbsp;APK</b></a>&nbsp;&nbsp;·&nbsp;
  <a href="#what-leaves-the-phone">What&nbsp;leaves&nbsp;the&nbsp;phone</a>&nbsp;&nbsp;·&nbsp;
  <a href="#pour-binks-a-sake">Pour&nbsp;Binks&nbsp;a&nbsp;sake</a>
</p>

## One search

<p align="center">
  <picture><source media="(prefers-reduced-motion: reduce)" srcset="docs/screenshots/search-en-still.webp"><img src="docs/screenshots/search-en.webp" width="400" alt="Six searches one after the other: cal finds two apps, a contact and two files; kitchen brings that room of the house; tomorrow brings a birthday that lasts all day, then tomorrow's events with their hours; pier finds two messages; 3.5 km in miles gives 2.1748 mi; headphones finds the Bluetooth page"></picture>
</p>

<p align="center"><i>Six searches, as they come on the phone. Names and data are invented.</i></p>

Pull down the Home, or tap **Search**, and type. One field finds your apps and the actions inside them, your chats by
their name, Android's settings, sums and measures, your contacts with what you can do with them, your events, files,
songs, text messages and notifications, the things of your house, apps to download and, with a tap, the web. Apps,
sums and settings come with the letter itself; the rest right after. And what you write can become an event in your
calendar, or a note in a list of your house.

| You type | You get |
|---|---|
| `cal` | Calendar among the apps, a contact whose name starts that way with buttons to text and call, the files named that way |
| `kitchen` | That room of your Home Assistant, with Plancia: its lights, its music, everything in it |
| `tomorrow` | Tomorrow's events: what lasts all day in one line, then the first one with its time, its place and an arrow for the way there |
| `dentist` | The next event with that name; a line opens the past ones, and when none is to come the last one is there, marked *Past* |
| `dentist on Tuesday at 3pm` | A new event, already filled in: a tap opens it in your calendar, and you save it there |
| `buy milk` | A note, for a list of your Home Assistant or for your notes app |
| `pier` | The text messages and the notifications that say it |
| `3.5 km in miles` | 3.5 km = 2.1748 mi |
| `15% of 80` | 12 |
| `headphones` | The Bluetooth page of Android's settings |
| the title of a song | The song among your files, and a row for each music app you turn on: Spotify opens on its results, others answer right here, in the search. With myCar, also a row for each of its services: a tap hands the words to myCar, which looks for them on the web page of that service |
| an app you don't have | Apps to download, from the list of F-Droid that myGlass carries inside |
| anything, then a tap | The first results from Wikipedia: *Show results from the web* |

Close the search by mistake and you find it as it was, for as long as you choose. Under the apps you use most are
your recent searches.

Contacts, events, files and messages stay out until you turn them on, each with its own permission. What you type
stays on this phone, and the keyboard is asked not to learn it: the searches that took you somewhere stay under
*Recent searches*, out of backups, for a week or for as long as you choose, even not at all. It leaves myGlass only
when you open a result in another app, with a tap or with Go on the keyboard; when you tap *Search “…” in* a music or
video app; when you tap the row of a new event or of a note, which hands it to your calendar, to your notes app or to
your house; or when you tap *Show results from the web*, which sends it to Wikipedia. Looking for apps to download
asks F-Droid nothing.

## Say it, or type it

<p align="center">
  <picture><source media="(prefers-reduced-motion: reduce)" srcset="docs/screenshots/voice-en-still.webp"><img src="docs/screenshots/voice-en.webp" width="400" alt="The search with a microphone in its field. A tap on it, and the field says I’m listening; then the field has the words Set a timer for 10 minutes, and a card says New timer, 10 minutes, Start it with Clock"></picture>
</p>

<p align="center"><i>Speak, and the words appear in the field. Nothing starts until you tap the card.</i></p>

The search also understands four sentences, typed or said the way you speak. A light turns on or off only with a tap on
its button, a timer or an alarm starts only with a tap on its card: never with Go.

| You say or type | You get |
|---|---|
| `where is Ginevra` | Where she is, if she lives in your house: the zone, since when, an arrow for the way there |
| `turn on the kitchen light` | That light, with *Turn on* in the accent colour |
| `set a timer for 10 minutes` | A card: a tap starts it with your clock app |
| `wake me up at 7` | A card: a tap sets it with your clock app, for the next 7:00 |

The voice is off at first: turn it on at the top of the search settings, and only then does Android ask for the
microphone. Then tap the microphone in the field and say a sentence: its words are written as if you typed them. It
needs an app that writes what you say, chosen in Android's settings, as myGlass has none of its own: the sound goes
only to that app, one sentence at a time, and only the words reach myGlass. If the app that listens doesn't answer
myGlass, or lacks the language, the search says so, and in the search settings *Open* takes you where to fix it.

## Your house, from the search

With [Plancia](https://github.com/SirioNero/Plancia) on the phone, once you turn the house on in both apps, the search
knows your Home Assistant.

<p align="center">
  <img src="docs/screenshots/house-en.webp" width="400" alt="The word kitchen brings the room: a bar for its lights, one for its music playing, a tile for each thing, and the island lamp, held, with its own bar at 20%"><br>
  <img src="docs/screenshots/people-en.webp" width="400" alt="where is Ginevra brings her from the house: at the gym for 2 hours, with an arrow for the way there">
</p>

<p align="center"><i>The kitchen, with a light going down; and where Ginevra is. The house is invented.</i></p>

- **Type the name of a thing**, a light, a blind or a sensor: it comes and says how it is, with a button for what can be
  done from there.
- **Type the name of a room** and the room comes: a bar for its lights, which a tap turns on or off and a finger
  sideways makes brighter or dimmer; a bar for its music, with the volume and the pause; a tile for everything else.
- **Hold a light that dims**, and it gets a bar of its own.
- **Type the name of someone who lives there**, or ask “where is Ginevra”: at home or away, since when, the zone, and
  an arrow that opens your map, if you allow it in Plancia.
- **Some things never have a button**: doors, gates, garages, locks and alarms. Plugs, climate, scenes, scripts and
  buttons want a second tap, and only if you allow them in Plancia.
- **Write a note and tap a list**: the shopping, the things to do, any list of your Home Assistant that you allow in
  Plancia. *Undo* takes it out again.
- **Only then does Plancia get what you type**, with your tap on that list. myGlass knows no address and no token of
  your house: Plancia talks to Home Assistant. In myGlass the things of the house stay in memory, at most ten minutes
  after your last search; on disk only the id and the name of the list you choose for notes, out of backups. And the
  house asks Android for no permission.

Rooms and people need Plancia 0.1.46 or newer; notes need 0.1.65 or newer.

## The look

<p align="center">
  <img src="docs/screenshots/home-light-en.webp" width="400" alt="The Home in the Light theme: the date, a large clock, the battery and today, the apps and the dock">
  <img src="docs/screenshots/home-dark-en.webp" width="400" alt="The same Home in the Dark theme">
</p>

<p align="center"><i>The same Home in Light and in Dark.</i></p>

- **Nine themes**: Light, Dark, Monokai, Amber, Dune, Lagoon, Paper, Sunrise and Velvet. Transparency, frost, relief,
  accent colour and the shape of the icons can be changed, and you see each choice while you make it. Behind it all
  there can be a photo of yours.
- **Glass where it helps**: a thin sheet that blurs what is under it and catches the light as you turn the phone. It
  comes by itself behind the widgets that the wallpaper would make hard to read; hold a widget to add it or take it away.
- **Widgets**: eleven ready-made ones, among them *Agenda* and *Now playing*, an editor to make your own, and the
  widgets of your other apps beside them. Hold one and tap *Resize*: what is around it makes room.
- **A Home made to measure**: 3 to 6 columns, 4 to 8 rows, 3 to 6 places in the dock, folders, a dot or a number on the
  icons of the apps with notifications.
- **The whole phone**: lock screen, quick settings, Settings and apps with dynamic colours follow the theme.

<details>
<summary>The other seven themes</summary>
<br>
<p align="center">
  <img src="docs/screenshots/themes-en.webp" width="100%" alt="The Home in the Monokai, Amber, Dune, Lagoon, Paper, Sunrise and Velvet themes"><br>
  <sub>Monokai · Amber · Dune · Lagoon · Paper · Sunrise · Velvet</sub>
</p>
</details>

## Also

- **All your apps** in one list or in collections. Android's private space (Android 15 and newer) is at the end: it
  opens with its own lock, and while it is closed nothing says what is in it.
- **"Add to Home screen"**, in a browser or in another app, reaches myGlass: a site, a contact, a widget. And the actions
  of an app can be carried to the Home.
- **Everything in one file**: the Home, your widgets, themes, photos and choices, to keep or to take to another phone.

## Installing

myGlass needs Android 13 or later. [Obtainium](https://github.com/ImranR98/Obtainium) installs it from here and
keeps it up to date.

1. With Obtainium on the phone, tap **[Add myGlass to Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/SirioNero/myGlass)**
   (it goes through Obtainium's website), or paste this address into *Add app*:

   ```
   https://github.com/SirioNero/myGlass
   ```

2. Add it and install it from Obtainium.
3. Open myGlass, choose a theme and tap **Use myGlass as Home**. Then tap myGlass again among your apps, and in
   **Look > On the whole phone** set it as the wallpaper too (choose *Home and lock screen*). Hold an empty place on the
   Home to edit it.

If Android ever asks which Home to use after an update, choose myGlass and *Always*.

Without Obtainium, download `myGlass.apk` from the [Releases](https://github.com/SirioNero/myGlass/releases): you
will have to look for new versions yourself.

## What leaves the phone

myGlass uses the network for one thing only: when you tap “Show results from the web”, it sends what you typed to
Wikipedia and shows its first results. *Search on the web* hands the words to your browser, which looks with its own
search engine or with the one you write in the search settings: myGlass has none of its own. In the same way a tap on
*Search “…” in* a music or video app, or an app store, hands the words to that app, which may send them to its
services; for a store that doesn't take them, they are copied, to paste there. With myCar, a tap on *Search “…” in* one
of its services hands the words to myCar, which looks for them on the web page of that service. With Plancia, a command
for your house, or a note that you write in one of its lists, goes to Plancia, which sends it to your Home Assistant;
the rest of what you type stays here. A new event goes to your calendar app, and a note to your notes app, when you
tap its row. A timer or an alarm goes to your clock app, only how long or what time, when you tap its card. The arrow
of a person or of an event hands that place to your maps app. With the voice on, the sound goes only to the app that
listens, chosen in Android's settings, which writes the words in the search: myGlass keeps nothing of the sound, and
what happens to it there is up to that app. Whisper, one of those apps, writes the sentence it heard in Android's log:
it does so on its own, outside myGlass. Nothing else leaves the phone.

Six permissions stay off until you turn on what needs them:

- *All files access*: to find files by their name, and songs also by who made them.
- *Contacts*.
- *Calendar*: only to read your events, for the search and the *Agenda* widget. A new event is saved by you, in your
  calendar app.
- *SMS*, which Android calls "send and view": myGlass only reads them, and only while you search.
- *Notification access*: for the messages in them, which myGlass only reads, and only while you search; for the dots on
  the icons, and there it only counts them; for the *Now playing* widget, which reads none of them.
- *Microphone*: only with *Voice* on, so that the app that listens can hear you for the search.

Everything else works without them. The things of your house ask Android for nothing: you allow them in Plancia. One
more, *access hidden profiles*, Android gives without asking, and only to the Home of the phone: it is there to show the
private space. Three more come with the app and ask nothing: *request delete packages*, for *Uninstall* in the menu of
an app, where Android asks you each time; *set an alarm*, for the card of a timer or an alarm, which gives your clock
app only the numbers; and, on GrapheneOS, *Sensors*, for *Light that follows you* in Look: without it the light on the
glass stays still.

## What Android does not allow

Without root, no app can change the *shape* of quick settings, notifications, Settings or other apps: there
myGlass brings its colours and its wallpaper, not its glass. Android applies new colours the next time the
screen goes off, and only you can switch the phone between light and dark mode.

## Status

An early version: every one is tried on emulators with Android 15 and 17, and then used on a real phone with
GrapheneOS. Made with the help of Claude.

## Make it yours

[Making a theme](docs/THEMES.md) · [Making a widget](docs/WIDGETS.md). Both are data files: no code needed.
[What is in the file with everything](docs/BACKUP.md).

## Pour Binks a sake

<p align="center">
  <img src="docs/pour-binks-a-sake.svg" alt="Pour Binks a sake: a QR code for Bitcoin and one for Lightning" width="820">
</p>

myGlass is a free app, with no ads and no tracking. Pour Binks a sake to support the project.

**Bitcoin**: send any amount to this address from your Bitcoin wallet.

```
bc1qu8q2sc5kuccjj3zpzzfpj85xn7szp73nae9xlx
```

**Lightning**: send any amount to this offer from a Lightning wallet that reads BOLT12 offers. The same offer works
every time.

```
lno1pgqppmsrse80qf0aara4slvcjxrvu6j2rp5ftmjy4yntlsmsutpkvkt6878s8qcdajhkvvql4u7uzy3kprze6scetxlelt6zsez7cvr9gu8r5hv8qgp5lxfp2qmwy5p2373s6v2uk3qhf37j7jswy4attxwv4guvjpwwlygqx0zjdyg56psvp2dp85030cva49xwpu2kzy42jv4qemts386yhdfe8673xfvhmv20c9pqq96lxfjht0gmjwrsx6lesqazfguy0w8d4py64upykyrhc9tp950tqlhmvej3xqcnet5pqqedmqpphys3at8e8tsj4sm6p0ejgm0q6h3sn8ha7gl6vqhxcp6e2n2ehz3qq2afrj9kmuych7gdjwkr4uvq
```

In the app it is at the bottom of Look, under More: *Pour Binks a sake*, with a button that opens your wallet.

## License

Copyright (C) 2026 SirioNero. myGlass is free software under the [AGPL-3.0](LICENSE). The Inter typeface comes
under the [SIL Open Font License 1.1](licenses/Inter-OFL.txt). The list of the apps to download is made from
[F-Droid's index](licenses/F-Droid-list.txt), which is under the AGPL-3.0 too. The icons of the first of those apps are
theirs, each under the license of its app: see [F-Droid-icons.tsv](licenses/F-Droid-icons.tsv).
