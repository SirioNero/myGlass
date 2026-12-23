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
further choices in Android's own "Wallpaper & style", and they are given a hair off (the last bit of their
blue, which no eye sees): Android keeps the colour it has for as long as it is among the ones it is given,
and this way a colour that was the first never is. The rule is `systemColours` in `theme/SystemColours.kt`.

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

New wallpapers for the built-in themes come from `tools/wallpapers`: colours and positions of the sheets are
in `make_wallpapers.py`. Pictures by others need a licence that allows them here.
