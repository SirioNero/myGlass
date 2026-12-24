# Making a widget

The editor on the phone does all of this without files: **hold the Home > Widgets > New widget**. This page is
for writing one by hand, or for adding a ready-made one in `app/src/main/assets/widgets/`.

A widget is a list of parts on a base. Boxes are in fractions of the widget (0 to 1) and what is inside fills
its box, so a widget keeps its look at any size.

```json
{
    "name": { "en": "Countdown", "it": "Conto alla rovescia" },
    "w": 2, "h": 2,
    "base": { "ground": "glass", "radius": 30 },
    "parts": [
        { "kind": "text", "x": 0.10, "y": 0.09, "w": 0.80, "h": 0.46, "text": "{until:12-25}", "weight": 300 },
        { "kind": "text", "x": 0.11, "y": 0.58, "w": 0.78, "h": 0.13, "text": "days to Christmas", "colour": "accent" }
    ],
    "texts": { "it": { "days to Christmas": "giorni a Natale" } }
}
```

**Base**: `ground` (`glass`, `colour`, `none`, `auto`), `colour`, `clear` (0 opaque, 1 clear), `radius` in dp, `relief`.
With `auto` the widget lies right on the wallpaper where all of it can be read there, and has the glass of the theme
under it where it can't: then its parts are laid out 16 dp further in on every side, and of the base only `radius`
and `relief` count. A version that doesn't know `auto` reads `glass`.

**Parts**

| `kind` | Shows | Its own fields |
| --- | --- | --- |
| `text` | A text with placeholders | `text`, `weight` (100–900), `align` (`start`, `centre`, `end`), `lines` |
| `ring`, `bar` | How far along something is | `measure`: `battery`, `storage`, `hour`, `day`, `week`, `month`, `year` |
| `dial` | A clock with hands | `seconds` |
| `month` | The month, with today marked | `weight` |
| `app` | An app's icon | `app` |
| `photo` | A picture | chosen on the phone: it never leaves with the widget |
| `shape`, `pane` | A plain shape; a pane of glass | |

All of them take `colour` (`ink`, `accent`, `p1`–`p9` from the theme, or `#RRGGBB`), `alpha`, `thick` (thickness
or rounding, 0 to 1) and `tap`: `alarms`, `calendar`, `torch`, `app:<key>` or `url:<address>` (web, mail, phone
and map addresses only).

**Placeholders**: `{time}` `{hour}` `{minute}` `{second}` `{weekday}` `{day}` `{month}` `{year}` `{date}` `{week}`
`{battery}` `{alarm}` `{storage}` `{until:12-25}` (days to a date, every year) or `{until:2027-06-01}` (once).
`{WEEKDAY}` gives capitals, `{weekday:3}` and `{month:3}` the short name.

The ready-made ones keep to a few things, so that they look like one family on a Home: the curve of every other
pane (`radius` 30, which is what a base has when it says none; less only for a widget of one cell); three
weights, 300 for a number as large as its widget, 600 for titles and small numbers, 500 for the rest; a title,
where there is one, in the accent, and nothing made fainter with `alpha`; and about a tenth of a small widget free
on every side. On a Home what is written in the accent stays in the accent only if it stands out 4.5 to 1 from what
it lies on, its glass or the wallpaper, in every widget there: if one doesn't, all of them are in the colour of the
text. `relief` is times
the theme's: 0 is a flat pane with no lens, 1 the pane of the theme, more a deeper edge.
