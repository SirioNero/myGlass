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
    "plane": "#1B1C17",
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
| `turnedAccent` | The accent on a Home that a photo of the other side turns around, dark under a light theme, where `accent` would be lost. Without it, what isn't seen there in `accent` is in the colour of the writing. On the veil of a light theme one with a luminance of 0.45 is seen over any photo, and on that of a dark theme, light, one with a luminance of 0.057: the themes of myGlass have the hue of their `accent`, the four light ones as light as that, the five dark ones as dark |
| `plane` | What the pages lie on, such as Look, and what the glass of the Home is over a photo it isn't read on. Without it, the colour of the glass (see below) |
| `palette` | Up to nine colours, for glass icons and for widgets (`p1`, `p2`, ...) |
| `lamp` | The colour of a light that is on, among the things of a house that the search finds: its gold. Without it, the colour of `palette` or `accent` whose hue is nearest to gold. Either way it is made lighter or darker, of its hue, until it stands out by 1.8 to 1 from the ground of a bar (`ink` at 9%) on the glass of what is found, or on the veil of a Home over a photo; what is written over it is `ink` or the colour of that glass, the one that stands out more (`ui/Lamp.kt`) |
| `past` | The colour of what is over, among the events that the search finds: the capsule "Past" over the title of the card, with its word in this colour on this colour at 16%. Without it, an orange of hue 28° (`#FF871F`). Either way it is made lighter or darker, of its hue, until that word is read by 4.6 to 1 on the card that Go opens (`ink` over the glass of what is found, or over the veil of a Home over a photo), so that on the real glass it stays over 4.5 (`ui/PastTint.kt`) |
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

`glass` says what the panes are made of. All of it is optional, and with none of it a pane is a thin sheet
of glass: the same from side to side, a thread of light on its edge, a wide and faint shadow.

| Field | 0 | 1 | Default |
| --- | --- | --- | --- |
| `cover` | the tint is invisible | the tint hides what is behind | 0.30 |
| `frost` | clear | frosted | 0.88 |
| `vivid` | grey | natural colours; above 1, stronger | 1.35 |
| `relief` | a flat sheet with a narrow edge | a pane with a bevel, lit on one side and shaded on the other | 0.12 |
| `rim` | no line | a thread of light along the edge, on the side the light comes from | 0.70 |
| `outline` | the thread only where the edge faces the light | the thread all around the pane | 0.08 |
| `bend` | no lens | the edge bends what is behind it | 1.0 |
| `split` | none | the edge separates the colours | 0.05 |
| `shade` | no shadow | half the `shadow` colour at the outline of the pane, some three quarters of it right underneath | 0.14 |

`tint` and `shadow` are colours. `corner` is the shape of the corners: 2 is a circle, 2.6 the default,
higher starts the curve earlier. With no `tint` the glass is white. What is there to be read on, the menus, the
questions and the pages, is `tint` with all but a hint of the wallpaper hidden, if `ink` stands out from it by 4.5
to 1; on a glass that only shines through, white under white text, it would not be read: then they are nearly
black, or white, whichever `ink` stands out from (`GlassTheme.sheet`).

A page has no glass: it covers the whole screen, and what is on it lies flat on a plane. In a light theme that is
the colour of the glass. In a dark one the glass has to be seen on a dark Home, so it is lighter than the night
around it, and a whole screen of it is a washed out grey: there `plane` says a colour of its own, nearly black and
of the hue of the wallpaper's darkest part. It covers 0.92 of the wallpaper too, which no slider moves, and the
icons of Android's bars go dark or light with it. One that `ink` doesn't stand out from by 4.5 to 1 is left aside,
and the page has the colour of the glass (`GlassTheme.page`). Menus, questions, an open folder, the field of the search
and what it finds float: they are half way between that colour and that of the glass (`GlassTheme.floating`).

An icon from before Android's adaptive icons is a picture with an outline of its own, which can't be cut to the shape of
the others: with `colour` icons it is drawn at 0.72 of its size on a plate of that shape. The plate is the icon's own, and no
theme chooses it: each old icon has two, of the colour of its drawing, a pale one and a deep one (a lightness of 0.91 and of
0.24, as HSL counts it), and neither is ever white. A drawing in black, white and greys, or with many colours and none that
wins, has grey ones. A theme says only which of the two is tried first: the pale one in a light theme and the deep one in a
dark theme, and the other way round over a photo that turns the Home around. A drawing that would be lost on it goes on the
other one. On a deep plate that is where less than a quarter of it stands out, by 2 to 1 and lighter; on a pale one, where a
few lines are enough to say what a pale sheet is, less than 6 points in a hundred, by 1.5 to 1 and darker. So a black drawing
is on its pale plate in a dark theme too, a white one on its deep plate in a light theme, and a yellow one, lost on its pale
yellow, on its deep plate everywhere. The rules are in `theme/Plates.kt`. A file made for an older myGlass may still say a
`plate`: it is read, and of it only whether it is light or dark counts. One that is a tile or a disc of one colour already,
with no hole in it, has no plate: that colour goes on to the edge. Nor has a tile that shades, has a frame or is a picture,
nor a disc whose rim is of one colour: it is made as large as the shape (`apps/Ground.kt`). Where that colour is white, the
icon is a stamp instead: its drawing alone, as large, lies on its pale plate in every theme, if the white is told from it along
its edge (`apps/WhiteTile.kt`).

`relief` is how deep the edge of a pane is, and with it how wide: at 0 the edge is three tenths of the bevel
its pane has room for (6 dp on a card, 2.7 on an icon), from 0.75 on all of it. The themes of myGlass go from 0
(Paper) to 0.30 (Lagoon); the slider of the relief in Look adds up to 1.2 to it, so at its end any theme has
panes with a deep bevel. The thread of light is 0.7 dp wide: all of `rim` where the edge faces the light, a
glint at the corner opposite, and around the rest what `outline` says (Amber, black on black, has 0.45 of it;
Paper, which is flat, 0.50). On the veil of a dark Home (see below) it is 0.30 at the least, and more with a `rim`
under 0.85, so that as much of the line is seen in every theme: over a photo that is nearly black the glass is as
dark as the photo, and a closed folder is told by that line alone. The shadow is half
of `shade` at the outline of a pane and fades to nothing
within some 30 dp of a card, half of that of an icon; with `shade` 0 none is drawn. Its colour and its depth are
for the wallpaper of the theme: over a photo, or that wallpaper made darker, it is black, and of 0.12 at the most.
A blue one would be a glow there, and one as deep as a dark theme needs it on a wallpaper that is nearly black
would be a dark box around every pane.

Up to 0.4.0 a pane was a cushion, and a theme that said nothing of them had `relief` 0.75, `rim` 0.80 and
`shade` 0.40: a file that leaves them out has a sheet now. So has a theme that says those very numbers, if it was
imported with 0.4.0 or before, or shared from it: myGlass leaves out of what it writes what a theme would have
anyway. Any other number is kept, and makes a finer line and a lighter shadow than it did, and the same bevel from
a `relief` of 0.75 up. A file that says those three, imported again, has its bevel back: it is written down now.

A theme is drawn for its own wallpaper, and over that one its panes are exactly as its file says. Over a photo
of the user's, or that wallpaper made darker, dark text can end up on dark glass and light text on light glass.
There a pane stays the glass of the file as long as, where the photo is farthest from its colour, `ink` stands out
from it by 4.5 to 1, `accent` by 2.1, and it is still of its own colour: a light glass, with dark text, has 0.85 of
the brightness of its `tint` where the photo is darkest (a photo counts as dark from a brightness of 0.2 down, and
less and less up to 0.5, from where the glass has only to be no darker than the photo); a dark glass the same in a
mirror, where the photo is brightest. Glass that covered as much as it just took to be read on was a grey halfway,
neither glass nor its colour, so there is none. The rule is `clearOver` in `glass/Cover.kt`; it counts on `ink` and
`accent` standing out from `tint`, which is what covers.

Where the glass doesn't stay, what covers the Home for a while, a menu or a question, is a sheet of it: `tint` covers
0.92 of what is behind it, as it does under the pages, and as it does where the transparency slider ends. All that lies
on the Home, the dock, the folders, the field over the apps and what is found, is one veil, with the writing of the names
of the apps on it. Over a photo of the same side as the theme it is of the colour of the pages, `plane` or `tint`: a dark
theme with no `plane` whose glass is a slate has a thicker one, for a slate is nearer to its text. Over one of the other
side, dark under a light theme, it is of the colour of `ink`. It covers from 0.30 on, in steps of 0.05, as little as it
takes for small writing to be read on the darkest and on the brightest of the photo, and never less than `cover` in the
place of the glass. `accent` stays as long as a sign in it is seen there, by 3 to 1; on a Home of the other side it is
`turnedAccent`, if the theme has one and the user hasn't chosen an accent of their own. The rule is `veilOver`, in the same
file. The transparency slider moves the veil too.

## The built-in themes

| File | Name | What it is |
| --- | --- | --- |
| `light` | Light | Blue and coral bands on white |
| `dark` | Dark | The same bands at night, one of them orange |
| `monokai` | Monokai | The colours of the editor theme; glass icons, each in one of them |
| `amber` | Amber | All black, for screens whose black pixels are off, and one colour lit: black panes with a lit outline, icons drawn in the accent |
| `dune` | Dune | Ridges of sand under a pale sky; the warmest glass, with a warm shadow |
| `lagoon` | Lagoon | The sea at night, one crest lit; glass that bends like water along the deepest edge, icons in the colours of the sea |
| `paper` | Paper | White sheets and one red dot; matte, flat panes held by their shadow, icons drawn in ink |
| `sunrise` | Sunrise | The sun behind pastel hills; the clearest glass |
| `velvet` | Velvet | Purple openings down to a light; the most frosted glass |

The first three come first in the app, the others after them in the order of their file names.

`BuiltInThemesTest` reads every file in `assets/themes` and says what is wrong with one:

- a field the app does not know: the app would skip it without a word, so a misspelt one would be lost;
- a wallpaper that is missing, or over 120 KB;
- an id that another theme has;
- the plane of the pages: `ink` has to stand out from it by 7 to 1 whatever the wallpaper, and a flat button, which
  is `ink` at 9% over it, by 1.15 (on one that is all black, 1.16). In a dark theme it has to be nearly black, in a
  light one the colour of the glass;
- the side of the plates of the old icons: the pale one is tried first in a light theme, the deep one in a dark one;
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
`assets/wallpapers`, 1440 by 3200, as WebP (it needs `pip install skia-python`, which the app does not; on a
machine with no screen Skia asks for `libEGL.so.1` too, from the package `libegl1`). Every pixel comes from two
shaders of ours; a wallpaper is a few lines of colours and places in the script.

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
