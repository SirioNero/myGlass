# Making a theme

A theme is one JSON file. Put it in `app/src/main/assets/themes/` to build it into the app, or send it to
somebody: **Look > Swap themes** opens it from a file or the clipboard, no build needed.

```json
{
    "id": "monokai",
    "name": { "en": "Monokai", "it": "Monokai" },
    "dark": true,
    "wallpaper": "monokai.webp",
    "ink": "#F8F8F2",
    "accent": "#A6E22E",
    "palette": ["#66D9EF", "#A6E22E", "#E6DB74", "#FD971F", "#F92672", "#AE81FF"],
    "system": ["#A6E22E", "#F92672", "#66D9EF"],
    "icons": "glass",
    "iconInk": "palette",
    "glass": { "tint": "#3A3B33", "cover": 0.42 }
}
```

| Field | What it does |
| --- | --- |
| `id` | Its name for the app: letters and digits, unique |
| `name` | By language; `en` is used where a language is missing |
| `dark` | Tells Android whether text on the wallpaper is light |
| `wallpaper` | A file in `assets/wallpapers`. A shared theme uses one of the built-in ones |
| `ink`, `accent` | Text and drawings; the colour that stands out |
| `palette` | Up to nine colours, for glass icons and for widgets (`p1`, `p2`, ...) |
| `system` | Up to three colours for the rest of the phone: Android builds its palette from the first (see below) |
| `icons` | `colour` (the app's own icon) or `glass` (its drawing on a pane) |
| `iconInk` | What glass icons are drawn with: `ink`, `accent` or `palette` |

Outside myGlass, Android builds the palette of the whole phone from one colour, the first that myGlass's
wallpaper gives it. That is, in this order: the accent the user picked by hand; else the most present colour
of the photo they set as wallpaper; else the first of `system` (or `accent`, when `system` is empty). A grey is
skipped, because Android builds nothing from it and uses its own blue. The colours after the first are only
further choices in Android's own "Wallpaper & style", and they are given a hair off (mostly one level of red
or blue out of 255, which no eye sees): Android keeps the colour it has for as long as it is among the ones it
is given, and this way a colour that was the first never is. And when the phone starts Android reads the
colours again in an order of its own: they are off by as much as it takes for the first to be the first there
too. The rule is `systemColours` in `theme/SystemColours.kt`.

`glass` says what the panes are made of. All of it is optional:

| Field | 0 | 1 | Default |
| --- | --- | --- | --- |
| `cover` | the tint is invisible | the tint hides what is behind | 0.30 |
| `frost` | clear | frosted | 0.88 |
| `vivid` | grey | natural colours; above 1, stronger | 1.35 |
| `relief` | flat | deep light and shade on the bevel | 0.75 |
| `rim` | no line | bright line along the edge | 0.80 |
| `bend` | no lens | the bevel bends what is behind it | 1.0 |
| `split` | none | the bevel separates the colours | 0.05 |
| `shade` | no shadow | full `shadow` colour | 0.40 |

`tint` and `shadow` are colours. `corner` is the shape of the corners: 2 is a circle, 2.6 the default,
higher starts the curve earlier.

A theme is drawn for its own wallpaper, and over that one its panes are exactly as its file says. Over a photo
of the user's, or that wallpaper made darker, dark text can end up on dark glass and light text on light glass:
there the panes cover more than `cover`, as much as it takes for `ink` and `accent` to be read and no more. Not
if the user moved the transparency slider: then the panes are as they left them. The rule is `clearOver` in
`glass/Cover.kt`; it counts on `ink` and `accent` standing out from `tint`, which is what covers.

## The built-in themes

| File | Name | What it is |
| --- | --- | --- |
| `light` | Light | Blue and coral bands on white |
| `dark` | Dark | The same bands at night, one of them orange |
| `monokai` | Monokai | The colours of the editor theme; glass icons, each in one of them |
| `amber` | Amber | All black, for screens whose black pixels are off, and one colour lit: black panes with a lit outline, icons drawn in the accent |
| `dune` | Dune | Ridges of sand under a pale sky; warm glass with the deepest relief |
| `lagoon` | Lagoon | The sea at night, one crest lit; glass that bends like water, icons in the colours of the sea |
| `paper` | Paper | White sheets and one red dot; matte, nearly flat panes, icons drawn in ink |
| `sunrise` | Sunrise | The sun behind pastel hills; the clearest glass |
| `velvet` | Velvet | Purple openings down to a light; the most frosted glass |

The first three come first in the app, the others after them in the order of their file names.

`BuiltInThemesTest` reads every file in `assets/themes` and says what is wrong with one:

- a field the app does not know: the app would skip it without a word, so a misspelt one would be lost;
- a wallpaper that is missing, or over 120 KB;
- an id that another theme has;
- the three `system` colours. The first is the one that counts, and it must be a strong colour: Android throws
  away one that is nearly grey and turns the phone to its own blue. No colour may be in two themes. In a light
  theme the first must not be near that blue (`#1B6EF3`), or the theme would seem not to reach the phone; Light
  is blue by choice.

Three more things no test can see, to check on the pictures of the Preview:

- names of apps stand on the bare wallpaper in `ink`, so a dark theme has no large bright area and a light one
  no dark area;
- a theme should not be another one in different colours: it has its own wallpaper, its own glass, its own way
  with icons;
- what the phone makes of the first `system` colour. Android keeps its hue alone and paints with it pale (the
  lit tiles of the quick settings) or dull (Settings, the clock of the lock screen), so colours that are far
  apart in the files can come out alike: an orange, a red and a rose all give nearly the same pink tile, while
  yellows, greens and blue-greens stay well apart. `system-quick-<id>.png`, `system-lock-<id>.png` and
  `system-settings-<id>.png` show it for every theme.

## Making a wallpaper

`python3 tools/wallpapers/make_wallpapers.py` draws the wallpapers of the built-in themes into
`assets/wallpapers`, 1440 by 3200, as WebP (it needs `pip install skia-python`, which the app does not). Every
pixel comes from two shaders of ours; a wallpaper is a few lines of colours and places in the script.

- `bands.sksl`: bands across the picture, all tilted the same way. A band is a colour and where its edge sits.
  Light, Dark and Monokai are in `BANDS`.
- `sheets.sksl`: up to twelve sheets one over the other, each with a lit rim and a soft shadow on what is
  under it. The others are in `SHEETS`, made of three kinds of sheet:
  - `line(colour, y, ...)`: all that lies under a line, straight or wavy, at any tilt: waves, hills, dunes, a
    fan of paper;
  - `disc(colour, x, y, radius, ...)`: a round one: a sun, a dot, a ring of light when it is black on black;
  - `hole(colour, x, y, radius, ...)`: a sheet over the whole picture, but for a round opening.

Places are measured from the middle of the picture in heights of it: `y` from -0.5 at the top to 0.5 at the
bottom, `x` from -0.225 to 0.225. A look also says what is under the sheets (`ground`, two or three colours
from top to bottom), the colour of the light (`glow`), what a shadow keeps of each colour (`shade`), and how
strong shadow, rim and light are; each sheet can have its own share of them. The comments in `sheets.sksl`
say what each number does.

To add one, write its look under a new name, run the script, and name the file in the theme's `wallpaper`.
The script draws them all again, and those that were there come out the same byte for byte: `git status`
shows only the new one. Keep it under 120 KB (a look with few colours and soft edges is 30 to 60).

Where things are on the first Home of a tall phone: the widgets cover the picture from about `y` -0.42 to
0.06, the icons from 0.08 to 0.29, the dock from 0.38 down. What gives the theme its character is best put
where the glass shows it; what is bright in a dark picture, or dark in a light one, is best kept small.

Pictures by others need a licence that allows them here.
