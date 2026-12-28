# Making a widget

The editor on the phone does all of this without files: **hold the Home > Widgets > New widget**. This page is
for writing one by hand, or for adding a ready-made one in `app/src/main/assets/widgets/`.

A widget is a list of parts on a base. Boxes are in fractions of the widget (0 to 1) and what is inside fills
its box, so a widget keeps its look at any size.

```json
{
    "name": { "en": "Countdown", "it": "Conto alla rovescia" },
    "w": 2, "h": 2,
    "base": { "ground": "auto" },
    "parts": [
        { "kind": "text", "x": 0.026, "y": 0.12, "w": 0.95, "h": 0.48, "text": "{until:12-25}", "weight": 300 },
        { "kind": "text", "x": 0.046, "y": 0.62, "w": 0.95, "h": 0.09, "text": "days to Christmas", "weight": 600, "colour": "accent" }
    ],
    "texts": { "it": { "days to Christmas": "giorni a Natale" } }
}
```

`w` and `h` are the cells that it takes when it is put on the Home, 2 by 2 if they are not there. Then its size is changed
with a finger, from one cell to a whole page: hold the Home, and drag the arc in the corner of the widget; or touch the
widget, and drag one of the dots around it. What is beside it makes room on the same page. From then on it is the Home that
says how large it is: the editor opens it in the cells it has there, and leaves it in them. A ready-made one that was only
given another size is still a ready-made one: when a new version draws it better, it is renewed in the size it has.

**Base**: `ground`, `colour`, `clear` (0 opaque, 1 clear), `radius` in dp, `relief` (times that of the theme: 0 is a flat
pane with no lens, 1 the pane of the theme, more a deeper edge; under a theme whose glass is flat, like Paper, it does
nothing). A widget that leaves `radius` as every pane has it (30) is no rounder than a quarter of its width: about 20 in a
cell of the usual 4-column grid, as the torch; any other `radius` is kept as it is. `ground` is what is under the widget:

| `ground` | |
| --- | --- |
| `auto` | Nothing where all of it can be read right on the wallpaper, the glass of the theme where it can't |
| `glass` | A pane of glass, always: what is meant to be pushed, or to stand out wherever it is. A base that says nothing has it |
| `colour` | A plain colour |
| `none` | Nothing, whatever the wallpaper |

Glass lifts something off the wallpaper where that is needed: it is not the frame of every widget, so `auto` is what a
widget should have unless there is a reason. What `auto` calls read is 4.5 to 1 for writing, 3 to 1 for writing of 24 dp
or more, for rings, bars, dials and shapes. A colour that isn't read there gives way to that of the text; but if the
widget has two colours or more, they tell one thing from another, and it asks for the pane instead. Two widgets as high
as each other, side by side on the same rows, have the pane together, also when only one needs it. When it comes, the
parts are laid out 16 dp further in on every side, and of the base only `radius` and `relief` count: so draw them right
up to the box. It is the glass of the theme; but over a dark photo under a light theme, or the reverse, what is written
right on the photo is in the other colour, and there the pane is a veil of the colour of the text of the theme with that
same writing on it, as long as the colours that have to stay as they are, those of the rings, are read on it. It is the
veil that the dock and the folders are on such a Home, and there a base that says `glass`, and neither `colour` nor
`clear`, is it too. From the menu of a widget on the Home the pane can be put or taken away all the same. A version that
doesn't know `auto` reads `glass`.

Glass is never on glass. In a widget that has a pane under it, its own or the one that came, a part that is a `pane`, and an
`app` whose icon the theme draws on glass, are flat tiles, with a hint of the colour of the text. Right on the wallpaper
they are glass.

With `none` what has a colour of its own keeps it, read or not, and only `ink` is in the colour that is read there. And
whatever the ground, a part that lies on a `shape`, a `photo` or a `pane` of the same widget has the colour its file
gives it, and so has the shape under it: those two were chosen to go together. It lies on the last one before it that is
under half of it or more, or of the words of a text, and is half opaque at least; a `pane` in `ink` is the glass of the
theme, made to be written on.

**Parts**

| `kind` | Shows | Its own fields |
| --- | --- | --- |
| `text` | A text with placeholders | `text`, `weight` (100–900), `align` (`start`, `centre`, `end`), `lines` |
| `ring`, `bar` | How far along something is | `measure`: `battery`, `storage`, `hour`, `day`, `week`, `month`, `year` |
| `dial` | A clock with hands | `seconds` |
| `month` | The month, with today marked | `weight` |
| `date` | Today, or with `measure` `month` its month: laid out by itself at every size | `measure`: `day`, `month` |
| `app` | An app's icon | `app` |
| `photo` | A picture | chosen on the phone: it never leaves with the widget |
| `playing` | What plays on the phone: its cover, its title and who plays it, with the keys | |
| `agenda` | The events of the calendar: today, and what comes in the next seven days | |
| `shape`, `pane` | A plain shape; a pane of glass | |

All of them take `colour` (`ink`, `accent`, `p1`–`p9` from the theme, or `#RRGGBB`), `alpha`, `thick` (thickness
or rounding, 0 to 1) and `tap`: `alarms`, `calendar`, `torch`, `app:<key>` or `url:<address>` (web, mail, phone
and map addresses only).

**What plays** lays itself out in its box, as a month does, and what it writes never gets smaller: a long title takes one more
line, or ends with dots. In four cells by two there are the cover, the name of the app, the title, who plays it and three keys;
in two by two the cover with a key beside it, and the words under them; in one row the cover, the words and a key or two, as
many as there is room for; in one cell the cover alone. A song without a cover has the icon of its app in that place, 64 dp large
at the most, and in four cells by two the words begin beside it. In a widget with other parts it is the size of its box that counts:
at least 120 dp by 36 for words and a key, and 100 high for more than a row. Whatever its box is, it is laid out 16 dp from the
edge of a pane, and 8 dp from where the widget ends when there is none: so a widget with nothing else gives it the whole box.
Its `colour` is that of the name of the app, and all the rest is in that of the text; `thick` and `tap` say nothing to it: a
finger on a key asks the app for that, and beside the keys it opens the app. A file says nothing of what plays, and myGlass
saves nothing of it. It asks Android only while the Home is in view, and for that Android wants the access to the
notifications: myGlass asks for it when such a widget gets on the Home, and reads no notification for it. A version before
0.8.0 that finds this part in what it has saved leaves it out, and keeps the rest of the widget and of the Home; it does not
take a file with one in it, a widget that somebody shares or a copy of everything, and says so.

**The events** lay themselves out in their box too, in rows of the same height, and never smaller: as many rows as there is
room for, and a long title ends with dots. From three cells wide today is on the left, with the day of the month large, and the
events on the right; in two cells today is over them; in one row there is the first event, and if it is not today its day over
it, or beside its hours where there is no room; in one cell wide only today. Each event has the line of its calendar beside it, in the colour of that calendar made to
stand out from what is behind it, its title, and when it is, «12:30 – 13:00» or «Until 10:15»; the days after today have a row
of their own over their first event. Its `colour` is that of today, and all the rest is in that of the text; `thick` and `tap`
say nothing to it: a finger on an event opens it in the calendar of the phone, and anywhere else the calendar. Like what plays it
is laid out 16 dp from the edge of a pane and 8 dp from where the widget ends when there is none. A file says nothing of the
events, and myGlass saves nothing of them, nor writes them anywhere. It reads the calendar only while the Home is in view, again
when it changes, when an event begins or ends and at midnight, and for that Android wants a yes: myGlass asks when such a widget
gets on the Home, or when it is touched, and the same yes lets the search find the events. A version before 0.8.0 that finds this
part in what it has saved leaves it out, and keeps the rest of the widget and of the Home.

**Today and its month** (`date`) lay themselves out in their box as the events do, on the same lines, and never smaller than
they are read. Today has its name at the top, the day of the month as large as there is room for under it, and the month and
the year under that where the number keeps most of its size with them: on a pane at the bottom, on the line of the last line of
what plays beside it, and right on the wallpaper just under the number, as far from it as the name is over it; in one row the
number, with its name and the month beside it where they have room; in one cell the number, and its name over it where that has
room, short if it must be («WED»).
With `measure` `month` there is the name of the month, the initials of the days of the week and the days, today on a disc in
the accent; in one row the week of today; where the days have no room, today with the name of the month over it and the year
under it. A name has the room that the longest of its kind has, so the part is the same on every day of the year. Its `colour`
is that of the name, and the rest is in that of the text; `thick` says nothing to it, and `tap` is as for any part. Wherever
only the number is seen, TalkBack says the whole date. Like what plays it is laid out 16 dp from the edge of a pane and 8 dp
from where the widget ends when there is none. A version before 0.9.0 that finds this part in what it has saved leaves it out,
and keeps the rest of the widget and of the Home.

**Placeholders**: `{time}` `{hour}` `{minute}` `{second}` `{weekday}` `{day}` `{month}` `{year}` `{date}` `{week}`
`{battery}` `{alarm}` `{storage}` `{until:12-25}` (days to a date, every year) or `{until:2027-06-01}` (once).
`{WEEKDAY}` gives capitals, `{weekday:3}` and `{month:3}` the short name.

A ready-made one that is on a Home, and that nobody has changed, follows its file: when a version draws it otherwise it
becomes that, where it is and as large as it is. So does one that comes later as an older version had it, with a copy of
everything or as a file somebody shares. One that was changed, by one part or by one number, stays as it is.

The ready-made ones keep to a few things, so that they look like one family on a Home:

- glass only where it is needed (`auto`), but for the torch: it is a button, and its glass is what says so;
- the curve of every other pane when it comes (`radius` 30, which is what a base has when it says none; one cell wide
  that is about 20 by itself in the usual 4-column grid), the torch too;
- the weights: 300 for a number as large as its widget, 400 for the one in a ring, 600 for titles and small numbers, 500
  for the rest;
- a title, where there is one, in the accent, at the top, where the cover of In riproduzione and today in Agenda begin, as
  the name of the day in Today and of the month in Month, which lay themselves out on the same lines; made of a `text`, `h`
  0.08 in a widget two cells high (`y` 0.03), and nothing made fainter with `alpha`. The date over the big clock is no title,
  and larger (`h` 0.10): it is the other half of what that widget says.
  On a Home what is written in the accent stays in the accent only if it stands out 4.5 to 1 from what it lies
  on, its glass or the wallpaper, in every widget there: if one doesn't, all of them are in the colour of the text. A
  widget with a ground of its own colour is left out of that, both ways;
- what is written begins 8 dp in, in line with the icons under it: `x` 0.046 in a widget two cells wide, 0.022 in one of
  four, and a little less for a number as large as its widget, whose digits have room of their own beside them. Try the
  longest it can be, in both languages, bare and on the pane: "September 2026", "100%".
