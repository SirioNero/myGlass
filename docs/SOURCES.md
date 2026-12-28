# Sources: how an app gives results to the search of myGlass

Version 1. myGlass has its side of it. Rooms, bars and people came later, in the same version (see "Versions"): myGlass has
their side from 0.7.0. Notes came after them, in the same version too: myGlass has its side from 0.9.0, and Plancia from
0.1.65. Until both sides are published this page may still change without a new number.

myGlass is a Home screen. A *source* is another app on the phone that has things with names — the lights and the blinds of a
house, say — and lets the search of myGlass find them, show how they are, and run one action on each. A source may also have
lists, and write in one of them a line that the person typed, when they touch the row that names that list (see "Notes").

Plancia (`it.plancia.ha`), which talks to Home Assistant, is the first source. This page is all another app needs.

## The rules that shape it

- **What is typed stays in myGlass, but for a note.** A source gives its whole list. myGlass keeps it in memory and looks through
  it by its own rules. A source never receives a query. The one way out for what is typed is a note (see "Notes"): only the text
  of the row that the person touches, only on that touch, and only to the list that the row names, in the source that has it.
- **myGlass doesn't reach the house.** The source talks to whatever it talks to. myGlass uses the network only for web results
  asked with a touch, never for the house, and no address, token or password crosses this door: there is no field for them.
- **A row cannot make myGlass do anything outside the source.** A row is opened by an activity of the source, an action is
  run by the source. There is no way to hand myGlass an Intent, a URL or a command. The one way out is the arrow of a person:
  myGlass makes it of two numbers, and opens with it the map of the phone, on a touch (see "People").
- **Each side checks who the other is**, by package name and signing certificate, in its code. The two apps may be signed with
  different keys, so no manifest permission can do it.
- **An action is safe to run with one touch, asks for a second touch, or is not offered.** The source decides, and myGlass
  decides again.
- **An action never comes from a file, nor does a note.** A theme, a widget file or a backup may not carry the id of a thing and
  a verb, nor a text for a list. What runs an action or writes a note is made on the phone, by the person.

## Declaring a source

One exported `ContentProvider`, with an intent filter that names it. The authority is yours.

```xml
<provider
    android:name=".Door"
    android:authorities="${applicationId}.myglass"
    android:exported="true">
    <intent-filter>
        <action android:name="io.github.sirionero.myglass.SOURCE" />
    </intent-filter>
</provider>
```

One source for each app. No permission on the provider: who may call is checked in the code (below). To be allowed to look at
the package of myGlass before myGlass has ever called, add `<queries><package android:name="io.github.sirionero.myglass" /></queries>`.

myGlass finds sources with `PackageManager.queryIntentContentProviders` for that action, and keeps those it trusts.

## Who may call whom

**myGlass asks a source only if** its package

- is signed with the same certificate as myGlass itself (this does not hold in the `.dev` builds of myGlass, whose key is
  public), or
- is in the list of known sources inside myGlass, with the SHA-256 of its signing certificate.

| Package | SHA-256 of the signing certificate | What it has |
|---|---|---|
| `it.plancia.ha` | `18ef3fc3c712aaed5748015693adad3c273af4b333c31bd511ae57e31cb2c836` | `home` |

That list is code. It is never read from a settings file, a theme or a backup. A source that is neither is never asked, never
shown, and never offered to the person. A new source of another signer is a line in that list, and a version of myGlass. After
it has taken the client of an authority, myGlass checks again that the authority belongs to the package it trusts.

**A source answers only myGlass.** In every call, before anything else:

```kotlin
private fun onlyMyGlass() {
    val caller = callingPackage   // verified by Android against the calling uid; null from inside your own process
    val known = caller == "io.github.sirionero.myglass" &&
        context!!.packageManager.hasSigningCertificate(caller, MYGLASS, PackageManager.CERT_INPUT_SHA256)
    if (!known) throw SecurityException()
}
```

`MYGLASS` is the 32 bytes of `e477a4794b984927360e9ae4a31e87cb08a26c54e0e27e4334116d1c7cdccc31`.

- Anyone else gets a `SecurityException` and nothing more: no data, no state, no hint of whether the source is set up.
- Do not list `io.github.sirionero.myglass.dev`: its key is public.
- **No shortcut in debug builds.** No `BuildConfig.DEBUG` branch may widen this check: debug builds end up on phones.
- `hasSigningCertificate` needs Android 9. On an older phone a source answers nobody.
- A myGlass built and signed by somebody else is not known to a source, until the source adds a line for it.

## What myGlass asks

All of it through an unstable `ContentProviderClient`, on threads kept for that source, never on the main thread, and each call
with a time limit. `hello`, the list, `refresh` and `lists` go one at a time; one `act`, `lights`, `note` or `unnote` at a time;
an `act` or a `note` may run while a `refresh` is running. A source must never need the network to answer `hello` or the list.

myGlass asks nothing when the search merely opens. It says `hello` and reads the list when something is typed and it holds no
list younger than ten minutes.

### `call("hello")`

In `extras`: `version` (Int), the highest version myGlass speaks.

Out:

| Key | Type | |
|---|---|---|
| `version` | Int | the highest version the source speaks that is not above the caller's |
| `state` | String | `ready`; `off`: the person has not allowed myGlass in the source yet; `not_set_up`: the source itself is not ready, whatever the reason |
| `what` | String | what the things are. Version 1 knows `home`: the things of a house |
| `count` | Int | how many things the source has in all. It may be more than the rows it gives. To a myGlass older than 0.7.0 the people are not counted, as they are not given (see "Versions") |
| `stamp` | Long | a number that changes whenever the list changes. myGlass reads the list again only when it differs from the one it has |
| `where` | Int | 1 when the rows say where the people are (see "People"), and 0 or nothing when a person's row has only the name |
| `notes` | String | `on` when the person has let myGlass write in the lists of the source (see "Notes"); `off` when the source could and they have not. Missing when the source writes no notes |

On `off` and `not_set_up` myGlass says so in its settings, forgets the list it had, and offers to open the source: its launcher
activity. That is where the person allows it. A source is off until the person turns it on there.

### The list: `query(content://<authority>/things)`

All the things the source has, from memory or from disk, as they were when it last knew. Projection, selection and sort order
are null: ignore them. While the source is not `ready`, an empty cursor.

| Column | Type | Limit | |
|---|---|---|---|
| `id` | TEXT | 200 | of the source, unique, the same from one day to the next. myGlass does not read into it. A longer one is not cut: its row is left out |
| `title` | TEXT | 100 | the name people call it by. Shown, and searched |
| `place` | TEXT, may be null | 60 | where it is, or what it belongs to: a room, a device. Shown, and searched |
| `words` | TEXT, may be null | 200 | other words to find it by. Not shown |
| `kind` | TEXT | 20 | what it is, from the table below. Chooses the mark that myGlass draws, and whether it may have a button |
| `state` | TEXT, may be null | 20 | how it is, as a code from the table below |
| `number` | REAL, may be null | | how it is, when that is a number: `21.5`. myGlass writes it the way the phone writes numbers |
| `unit` | TEXT, may be null | 12 | the unit of `number`: `°C` |
| `value` | TEXT, may be null | 24 | how it is, in words of the source, shown as they are. For what neither a code nor a number says, also next to one: a row that has a state, a number and a value shows all of them, in this order |
| `verb` | TEXT, may be null | 10 | the action a touch would run now, from the table below. Null: none |
| `opens` | INTEGER | 0 or 1 | whether the source has something to show for it (see "Opening") |
| `at` | INTEGER | | when the state was read, in milliseconds since 1970 |
| `room` | TEXT, may be null | 60 | the room it is in, as people call it: "Kitchen". Shown, and searched: a room is found by its name, with what is in it |
| `room_id` | TEXT, may be null | 200 | of the source, the same from one day to the next, for that room: rows with the same `room_id` are in one room. With `room`, or neither: a row that has only one of the two is in no room. A longer one is not cut: the row is in no room |
| `room_opens` | INTEGER | 0 or 1 | whether the source has something to show for the room of this row (see "Opening"). A room opens when one of its rows says so |
| `level` | INTEGER, may be null | 0 to 100 | how far a `light` or a `media` player is turned up: the brightness of a light that dims, 0 while it is off; the volume of a player. Only for one that myGlass may set to a level now (see "Which rows get a bar"). myGlass reads it of no other kind |
| `detail` | TEXT, may be null | 100 | what a `media` player has on: "Title · Artist". Shown, not searched |
| `since` | INTEGER, may be null | | since when it is how `state` says, in milliseconds since 1970. myGlass reads it for a `person` |
| `lat`, `lon` | REAL, may be null | | where a `person` is, in degrees: both or neither, and only as "People" says |
| `updated` | INTEGER, may be null | | when the source last heard where that `person` is, in milliseconds since 1970: only with `lat` and `lon` |

Columns that myGlass does not know are ignored; a missing optional column is null. At most 2000 rows are read; when `count`
says there are more, myGlass says so. Text longer than its limit is cut. The order of the rows is the order among rows that
are found equally well.

Kinds of `home`: `light`, `switch`, `fan`, `blind`, `door`, `gate`, `garage`, `lock`, `alarm`, `climate`, `sensor`, `media`,
`vacuum`, `scene`, `script`, `button`, `person`, `other`. A kind myGlass does not know is `other`.

States: `on`, `off`, `open`, `closed`, `opening`, `closing`, `locked`, `unlocked`, `locking`, `unlocking`, `jammed`, `playing`,
`paused`, `idle`, `home`, `away`, `cleaning`, `docked`, `returning`, `disarmed`, `arming`, `armed`, `armed_home`, `armed_away`,
`armed_night`, `pending`, `disarming`, `triggered`, `error`, `unavailable`. myGlass writes them in the language of the phone,
with words of its own for each pair of kind and state, so that they agree with the thing: a player and a vacuum can both be
`paused`. One it does not know is not shown.

- A lock is `locked`, `unlocked`, on its way to one of them (`locking`, `unlocking`), or `jammed`. One that opens the door as
  well can also be `open`, or `opening`.
- An alarm is `disarmed`; `arming`, on its way to be armed; `armed_home`, `armed_away` or `armed_night`, or only `armed` when
  none of these says it; `pending`, about to go off unless somebody stops it; `triggered`, going off; or `disarming`.
- `error` is a thing that has stopped and waits for somebody: a vacuum that is stuck, or whose tank is full.
- How a thing is goes in `state` whenever there is a code for it, never in `value` in the language of the source.

Verbs: `on`, `off`, `open`, `close`, `stop`, `start`, `dock`, `play`, `pause`, `press`, `run`, `level`. myGlass writes them
on the button ("Turn on"), but for `level`, which is a bar. One it does not know gives no button.

**Which rows get a button.** Only these, whatever the source says:

| Kind | Verbs | Touches |
|---|---|---|
| `light`, `fan` | `on`, `off` | one |
| `blind` | `open`, `close`, `stop` | one |
| `media` | `play`, `pause` | one |
| `vacuum` | `start`, `dock` | one |
| `switch`, `climate` | `on`, `off` | two |
| `scene`, `script` | `run` | two |
| `button` | `press` | two |

`door`, `gate`, `garage`, `lock`, `alarm`, `sensor`, `person`, `other`: never.

- **Two touches**: the first turns the button into "Confirm"; only a second touch on it, within three seconds, runs the verb.
  Nobody can tell what a switch, a scene, a script or a button does. A source should offer no verb for these kinds until the
  person has asked for it, in the source.
- Say what a thing really is: a garage door is `garage` also when it is wired as a switch. A source has its own closed table
  too, and offers no verb for what could let somebody into the house or hurt somebody.
- myGlass ignores a touch on a button whose word changed less than half a second before. While rows of a source are on the
  screen it brings them up to date where they are, and does not move them.
- The Go key of the keyboard never runs a verb.

**A verb says where the thing goes**, not "the other way". myGlass never asks to toggle: it sends the verb that was written on
the button when the finger came down.

**Which rows get a bar.** A `light` or a `media` player with a `level`, and no other kind, whatever the source says. A bar goes
from 0 to 100 and runs the verb `level` with the value that it is left at, with one touch, as `on` and `off` do: for a light it
is how bright, and 0 is off; for a player, how loud. The source gives `level` only for what myGlass may set now: a light that
dims, a player whose volume can be set, and only when the person allows the buttons of that kind. A light that is on keeps its
`verb`, `off`, beside the bar.

- The value goes when the finger is lifted, and only that one: nothing while the finger moves.
- The bar goes as far as the finger goes, from where it was: a finger that comes down does not move it there. Brought to the
  start it is 0; a little way from there, 1.
- A finger that goes more up or down than sideways scrolls the list, and leaves the bar as it was.
- A bar that came, or whose value changed, less than half a second before does not take the finger.
- Who has the screen read hears how far it is turned up, and turns it up or down by 5; the value goes when they have stopped
  for a moment, and only that one.
- While a value is on its way the bar shows that one; then the one that the source says.

### Rooms

A room has a name, `room`, as the person calls it, and an id, `room_id`: for Plancia an area of Home Assistant, the one that
the thing is in, or else that of the device it belongs to. It is not the device: what a thing belongs to stays in `place` or
`words`, as it was. Rows with the same `room_id` are in one room, and its name is the one that most of them write; a row
without one is in none, and so is a person.

When what is typed is the name of a room, myGlass shows that room: what is in it, and how. Each of its things keeps its button
or its bar, by the rules above. Its lights have one bar more, for all of them: it runs `lights` (below), one action for the
whole room, and only for the lights that myGlass may command one by one.

### People

A `person` is somebody who lives in the house, as the source knows them. myGlass finds them by their name among the people,
never among the things of the house. A person never has a `verb`, a `level` or a `room`, and myGlass would ignore them. A
person may have `opens`, as any row. Their rows go only to a myGlass that knows people, from 0.7.0 (see "Versions").

Where they are, a source says only when the person who uses the phone has allowed it there, with a switch of its own that is
off until they turn it on and that says what it gives: where each person of the house is, to myGlass, on this phone. With the
switch off `where` is 0 in `hello`, and the row of a person has only its name: `id`, `title` and `kind`, with `opens` and `at`,
and every other column null. myGlass then says that the source does not tell where they are, and draws no arrow.

With the switch on `where` is 1, and the row says more. `state` is `home` or `away`, or `unavailable` when the source does not
know; when they are away in a place that the source has a name for, the name is in `value`. `since` is when they came or went.
`lat` and `lon` say where they are, and `updated` when the source last heard it: a person without them is somebody whose place
the source does not know now, as before it has read it again. When `where` changes, so does `stamp`.

On a person with `lat` and `lon` myGlass draws an arrow. A touch on it opens the map of the phone, with an intent that myGlass
makes of the two numbers and the `title`: `geo:` with them, or the way there, where the app that opens `geo:` takes that. No
other column goes into it, and nothing else can be handed to myGlass to open.

### `call("refresh")`

Brings the list up to date, from wherever the source gets it, and returns when that is done or cannot be done. No more than 6
seconds.

myGlass asks for it only when rows of the source are on the screen with a state older than 30 seconds, and never more often
than every 30 seconds. After a failure it waits 30 seconds, then 5 minutes, then an hour. Afterwards it says `hello` and, if
`stamp` has changed, reads the list again. A source may keep a shortest time of its own between two refreshes, and answer the
last result without doing anything.

There is one case in which it asks for it with nothing on the screen: a source that says `ready` with a `count` of 0. One that
the person has allowed a moment ago has no list yet, and may not get one by itself in a `hello`. Then myGlass asks for a
`refresh` once, says `hello` again, and reads what there is; if that failed, again after the same waits, when somebody types.

Out: `result` (String): `ok`, or one of the failures below.

### `call("act", arg = id, extras = { "verb": …, "level": … })`

Runs the verb on that thing, and returns when the source has seen it change, or cannot. No more than 10 seconds. `level`
(Int, from 0 to 100) goes only with the verb `level`, and says where the thing is to go.

Before sending anything the source

1. checks that the id is in its own list;
2. reads the thing again, from where it lives, and checks that it is still what the list said: the same name and the same
   kind. If not, `changed`, and nothing is sent;
3. checks, on what it has just read, that the verb is in its closed table for that kind and that the person allows it. **Any
   verb of the table for that kind is accepted, not only the one offered now.** For `level`, also that the thing can be set to
   a level now, and that the value is there and between 0 and 100. If not, `not_allowed`, and nothing is sent;
4. if the thing is already where the verb would bring it, answers `done` with its state, and sends nothing. A light is where a
   `level` brings it when it is off for 0, or on at that brightness, give or take one; a player when it has that volume, give or
   take one.

A verb that the source does not know is `not_allowed` too: so a source made before the bars answers `level`.

One action at a time, with `lights` too: a second one while the first is running is `busy`. myGlass keeps up to three touches
waiting for their turn, and refuses the fourth.

Out: `result` (String), and how the thing is now, to draw the row again without another list: `state`, `number`, `unit`,
`value`, `verb`, `level`, `detail`, `at`. A key that is missing is empty, as a column would be. When `at` is missing the source
does not know how the thing is, and the row stays as it was.

| `result` | | What myGlass says |
|---|---|---|
| `done` | the source saw the thing change, or found it already there | the new state |
| `sent` | the command was taken, and no change was seen in time | "Sent, not confirmed" |
| `unavailable` | the thing cannot be reached now | "Not available" |
| `not_allowed` | not a verb of the table for that thing, or not one the person allows. Nothing was sent | "Not from here" |
| `changed` | the thing is no longer what the list said. Nothing was sent | "It has changed: try again", and reads the list again |
| `busy` | another action is still running, or too many in a minute | "One moment" |
| `no_network` | the phone has no network the source may use | "No network for the house" |
| `no_answer` | what the source talks to did not answer | "Home does not answer" |
| `refused` | what the source talks to refused the source's own credentials. The source does not try them again there for a while | "<source> has to connect again", and a touch on the row opens the source |
| `not_set_up`, `off` | as in `hello` | as in `hello`; the list myGlass had is forgotten |

Never `done` for what was not seen.

### `call("lights", arg = room_id, extras = { "verb": …, "level": … })`

Runs the verb on all the lights of that room at once, as one action: `on`, `off`, or `level` with `level` (Int, from 0 to 100).
For `level` a light that dims goes to that brightness, and 0 is off; one that does not dim is turned on for anything above 0,
and off for 0. It returns when the source has seen all of them get there, or cannot. No more than 10 seconds.

The lights are the rows of kind `light` with that `room_id` that the source would let myGlass command one by one, with `act`:
those that have a `verb` or a `level` now. The others, and anything that is not a light, are left as they are. Before sending
anything the source reads them again, as for `act`; if there is none left, `changed` when the room has none, and `not_allowed`
when the person allows none of them, or the verb is not one of these three. Those that are already there are left alone; when
all of them are, `done`, and nothing is sent.

Out: `result`, as for `act`, and `at`. myGlass then draws those lights as the verb has left them, and reads the list again.
A source made before rooms gives no `room_id`, and is never asked.

### Opening

For a row with `opens` = 1, a touch on the row starts

```
Intent("io.github.sirionero.myglass.source.OPEN").setPackage(<the package of the source>).putExtra("id", id)
```

For a room that opens, a touch on the room starts the same, with `putExtra("room", room_id)` instead of `id`.

It can only reach an activity of the source, which declares it:

```xml
<activity android:name=".Shown" android:exported="true">
    <intent-filter>
        <action android:name="io.github.sirionero.myglass.source.OPEN" />
        <category android:name="android.intent.category.DEFAULT" />
    </intent-filter>
</activity>
```

Any app can start an exported activity: it shows, and does nothing else, whatever `id` or `room` it is given. A source with
nothing to show leaves `opens` and `room_opens` at 0 and declares no such activity: its rows are read, and used by their
button.

The Go key opens a row that opens, or a room that opens, and nothing else of a source: never a person, nor the map.

### Notes

A source may have lists — of things to do, to buy, to remember — and write in one of them a line that the person typed in the
search. For Plancia they are the to-do lists of Home Assistant, which every phone and computer of the house sees.

myGlass offers it only on a row that names the list, and sends it only when the person touches that row: the text that is in
the field at that moment, to that list, and to nothing else. Nothing goes while they type, nor for the Go key, nor later by
itself.

The person allows it in the source, with a switch of its own that is off until they turn it on, and that says what it gives:
what they type, to the list whose row they touch, from myGlass on this phone. `notes` in `hello` says how that switch is. A
source that gives no `notes` is never asked for its lists, and never sent a note.

#### `call("lists")`

The lists in which a line can be written, as the source finds them where they live: it returns when it has them, or cannot. No
more than 6 seconds. myGlass asks when the person chooses where notes go, and after a note has come back `changed`; never while
they type.

Out: `result` (String): `ok`; `not_allowed` while the switch for notes is off; or a failure, as for `act`. With `ok` there are
three arrays, as long as each other, with a place for each list, in the order in which to show them, and how long a line may
be. At most 100 lists.

| Key | Type | |
|---|---|---|
| `ids` | String array | of the source, unique, the same from one day to the next. myGlass does not read into it. A list whose id is longer than 200 is left out |
| `titles` | String array | the name of the list, as the person calls it. At most 100 characters |
| `keeps` | Int array | what else the list keeps of a line, added together: 1, a description; 2, the day by which it is to be done; 4, a day and a time |
| `longest` | Int | how many characters a `text` may have, in any of these lists: at least 1; 200 in Plancia. The row says it before the touch, when what is typed is longer |

A list that does not take new lines is not among them. One that cannot be reached at the moment is, and a note for it is
`unavailable`.

#### `call("note", arg = list id, extras = { "title": …, "text": …, … })`

Writes one line in that list, and returns when the source has seen it there, or cannot. No more than 10 seconds.

| Key | Type | |
|---|---|---|
| `title` | String | the `titles` entry of that list, exactly as `lists` gave it: never the name as shortened for the screen, which comes back `changed` |
| `text` | String | the line: what was typed, from 1 to `longest` characters, counted as Kotlin's `length` once the spaces at its ends are taken away (`trim()`). The source puts it on one line, with a space where there were spaces or line breaks |
| `description` | String, may be missing | more of it, up to 1000 characters counted in the same way, for a list that keeps a description |
| `day` | String, may be missing | the day by which it is to be done, as `2026-12-28`, for a list that keeps a day |
| `due` | Long, may be missing | when it is to be done, in milliseconds since 1970, for a list that keeps a day and a time. Never with `day` |

Before sending anything the source

1. checks that the person allows notes, and that the text and what comes with it are as above. If not, `not_allowed`;
2. if it sent the same line to the same list less than a minute before, and the answer was `done` or `sent`, answers `busy`:
   two touches, or a touch after a late answer, never write it twice. After an `unnote` that is `done` it may go again;
3. reads the list again, from where it lives. When it is not there any more, or has another name than `title`, `changed`; when
   it no longer takes new lines, or what comes with this one, `not_allowed`; when it cannot be reached now, or the source cannot
   tell what is in it, `unavailable`.

Nothing is sent in any of these cases. Then the source sends the line once, and watches the list until the line is there. It
never sends it again by itself: not to another address, not after a failure, not after a wait.

Out: `result`, and `undo` (String) when that line can be taken back (see `unnote`).

| `result` | | What myGlass says |
|---|---|---|
| `done` | the source saw the line in the list | "Written in <list>", and "Undo" when there is an `undo` |
| `sent` | the line went, and the source did not see it in the list in time, lost the way to it, or the list answered with an error after it went: it may be there or not | "Maybe written in <list>" and "Check the list in Home Assistant", without "Undo"; a touch does nothing |
| `changed` | the list is not there any more, or not with that name. Nothing was sent | "The list is gone", and asks for the lists again; a touch opens "Write notes in" on the Search page |
| `unavailable` | the list cannot be reached now. Nothing was sent | "The list isn't answering" |
| `not_allowed` | as above. Nothing was sent | "<source> doesn't allow it yet", and a touch opens the source |
| `busy` | another action or note is still running, too many in a minute, or the same line a moment ago. Nothing was sent | "Try again shortly" |
| `no_answer` | what the source talks to did not answer, or the way to it closed, before the line went. Nothing was written | "The list isn't answering" |
| `no_network` | as for `act`. Nothing was written | "No network" |
| `refused` | as for `act`. Nothing was written | "<source> has to connect again", and a touch opens the source |
| `not_set_up`, `off` | as for `act`. Nothing was written | "<source> doesn't allow it yet", and a touch opens the source |

Where nothing was written the row keeps its title, "Write “…” in <list>", and says why under it. A wait that runs out, a null
answer, a source that dies, an exception other than `SecurityException` and a `result` that myGlass does not know are as
`sent`: the line may have gone. A `SecurityException` is "<source> does not accept this myGlass", as in the settings.

Never `done` for what was not seen. Unless the answer is `done`, the text stays in the field as it was typed, and nothing is
tried again by itself: after `sent`, or a wait without an answer, the person looks in the list and decides.

#### `call("unnote", arg = undo)`

Takes back the line that came with that `undo`, and returns when the source has seen it go, or cannot. No more than 10
seconds. myGlass asks only when the person touches "Undo".

A source gives an `undo` only where it can take back that line and no other: in Plancia, when the list lets lines be removed
and it saw exactly one new line with that text. It keeps what it needs for a minute, in memory, and then forgets it. Before
removing anything it reads the list again: if the line is not there as it was written — changed, done, or gone — `changed`.
It asks for that line once: after `done`, `sent` or `changed` the `undo` is spent, and asked again it is `late`. After an
answer in which nothing was sent, "Undo" may be touched again while the minute lasts.

| `result` | | What myGlass says |
|---|---|---|
| `done` | the line is no longer in the list | "Taken out of the list", under "Write “…” in <list>" again: a touch writes it again |
| `sent` | the source asked for it to go, and did not see it go in time, or lost the way to it | "Maybe taken out of <list>" and "Check the list in Home Assistant" |
| `changed` | the line is not as it was written. Nothing was removed | "Changed in the list: not taken out" |
| `late` | the source no longer knows that line: a minute has gone, or the source was closed. Nothing was removed | "Too late: remove it in Home Assistant" |
| `unavailable`, `not_allowed`, `busy`, `no_network`, `no_answer`, `refused`, `not_set_up`, `off` | as for `note`. Nothing was removed | as for `note`, under "Written in <list>"; "Undo" stays |

"Undo" goes away after `done`, `sent`, `changed` and `late`, and nothing comes in its place. As for `note`, a wait that runs
out and a `result` that myGlass does not know are as `sent`.

## Times

| Call | The source answers within | myGlass |
|---|---|---|
| `hello`, the list | 1 s | does not wait for them to show the rest. A list that comes late is used when it comes, and its rows go under what is on the screen. After 5 s without an answer the settings say the source is not answering |
| `refresh`, `lists` | 6 s | waits 8 s |
| `act`, `lights`, `note`, `unnote` | 10 s | waits 12 s |

After its wait myGlass stops listening: the rows it had stay, with the time they were true at. A call cannot be taken back, so
no other call of that kind is made to that source until the late one has returned. An action or a note touched in the meantime,
also after the source has been turned off and on again, is never sent, not even when the late one returns: its row says what it
says for `busy`, "One moment" or, for a note, "Try again shortly", and the text of a note stays in the field. A touch is for the
moment in which it was made. A note whose wait ran out is one that may have been written: myGlass says so, as for `sent`.

## Errors

| What happens | What myGlass does |
|---|---|
| `SecurityException` | the source does not know this myGlass: nothing of it among the results and the offers; the settings of the search say that the source does not accept this myGlass |
| any other exception, a null answer, a process that dies, no answer in time | "not answering"; asked again after 30 seconds, then 5 minutes, then an hour |
| a `result` it does not know | a failure with no words of its own |
| a row without `id`, `title` or `kind` | left out |

myGlass never falls because of a source. It logs the class of an exception, never an id, a name, a state or a text. A source
logs no more than that of what it is asked: never a name, a room, an id, an address, or a word of a note.

## Versions

A number, agreed in `hello`. New columns, keys, kinds, states, verbs and results do not change it: each side ignores what it
does not know, as said above. A change in what something means is a new version. If a source answers a version myGlass does
not speak, it is not used, and the settings of the search say which of the two apps to update.

So rooms, bars and people are still version 1, and each of the two apps can be older than the other. A myGlass that does not
know them reads none of their columns. Rooms and bars need nothing more: their columns are new, `place` is still the name of the
room, and such a myGlass shows the rows as it always has. A person instead would be a row of a kind it does not know, something
of the house without a button: myGlass 0.6.0 writes "In casa" ("In the house") under the name, which reads as "at home", even
with the switch for where they are off and nobody knowing. So a source gives the rows of `person`, and counts them in `count`,
only to a myGlass whose `versionCode` is 700 or more, 0.7.0 being the first that knows people (X.Y.Z is X × 10000 + Y × 100 +
Z). It asks Android for it, for the package that calls: `PackageManager.getPackageInfo(callingPackage, 0).longVersionCode`,
which needs Android 9, as `hasSigningCertificate` does. Where Android does not say it, no people. A source that does not know
them gives none of them, and myGlass shows no rooms, bars or people, and never calls `lights`; a `level` that reached it would
be `not_allowed`.

Notes are version 1 too, and either app can again be older than the other. `lists`, `note` and `unnote` are calls of their own,
`notes` a key of `hello` of its own, `undo` a key of an answer, and `late` a result: nothing that was there before changes what it
means. A source that does not know them gives no `notes`, so myGlass never asks it for lists and never sends it a text; were it
asked, it would answer an empty `Bundle`, a failure with no words of its own. A myGlass that does not know them never calls them.

## What stays where

- myGlass keeps a list in memory, for up to ten minutes after the last search that used it. It writes none of it to disk, to a
  backup or to the log. So also where the people are: the map that the arrow opens is the only app it hands that to, on a
  touch. Of the lists for notes it writes to disk only the id and the name of the one the person chose, and how long a line
  may be, with what the person has allowed (below): in no backup and no copy.
- What the person has allowed in myGlass is not carried by a backup or by a copy of the settings: on another phone the person
  turns the source on again, also where a copy says that it was on. It is remembered with the certificate of the source, and
  forgotten if the source goes away or comes back signed by somebody else.
- A source keeps its own copy where it likes; a cache is the right place. It deletes the copy when the person turns the source
  off, or changes what it talks to. Its own switch should not travel in a backup either.
- Where the people are is not in that copy. Of a person it may keep only whether they are at home or away; their zone and since
  when, and `lat`, `lon` and `updated`, only in memory, and it gives none of them until it has read them again. It forgets the
  position when the person turns their switch off, and from then on gives of a person only the name.
- A note is in myGlass only in the field where it is typed, and in the source only while the call lasts, to write it. Neither
  side writes it, or what comes with it, to disk, to a copy, to a backup or to the log, nor puts it in the text of an error, and
  neither hands it to another app: it goes only to the list. What a source keeps to take a line back, and to know the same line
  again, is in memory, for a minute, and not the text: the id of the line in the list, and a SHA-256 of what was written. It
  forgets it when the person turns the switch for notes or the source off, or changes what it talks to; and once Android has
  closed the source, it knows none of it: no `undo` works, and the same line could go again. myGlass too keeps, in memory and
  for a minute, the list and a SHA-256 of a line that may have gone, and no touch sends that line to that list again meanwhile.
- Where the list lives may keep more of a line than the list does. Home Assistant, as with every action, also notes it in its
  history, which it usually keeps for 10 days: "Undo" takes it out of the list, not out of the history. A source says so beside
  its switch for notes; myGlass says "out of the list", and promises nothing more.

## Trying a source

`tools/friend` in this repository is an app that only the emulators of the Preview have, and `House.kt` in it a whole source in
one file: a lamp, a blind, a sensor, a plug that wants two touches, a lamp that says `sent`; a kitchen with a lamp that dims,
one that does not, a speaker that plays and a thermometer; two people, one away at the gym with where she is and one at home;
and a gate, a garage and a lock for which it offers a verb all the same, as myGlass must not have a button for them. It has that door once it was opened to be like
an app with a house, and it writes in the log who asks it, and for what:

```
adb shell am start -n io.github.sirionero.myglass.friend/.FriendActivity --es like house
adb logcat -s Friend
```

With `house` the person still has to let myGlass in there, and with `house-open` somebody already has. With `house-silent`,
`house-throws`, `house-dies`, `house-many` and `house-long` it never answers, throws, dies in the middle of an action, has three
thousand things, or texts of a million letters. With `house-lived` its lamps are the other way round after each `refresh`, as if
somebody there had used the switches.

The Preview does that by itself with `variant: release` and `only: house house-trust house-seen`: it installs the friend,
signed with the key of the myGlass it is tried with, lets myGlass in, finds its things and runs their actions, finds what is in
the kitchen and what its speaker plays, and does not find the people among the things. And it installs
the same app signed with another key, once with a name of its own and once with that of a known source: both must stay unseen.
The Plancia that is published stands beside them, as it is, and must let in neither the myGlass of an emulator nor `adb shell
content call`.

A myGlass that you build yourself knows your source when both are signed with the same key of yours, and it is a release build:
the `.dev` builds look only at the list above. A source that answers it has to know that key too.

## A source in a hundred lines

```kotlin
class Door : ContentProvider() {
    private var on = false
    private var stamp = 1L

    // Its one list, "Notes", only in memory: what is written there stays, as in any list. And what of it can be taken back,
    // for a minute.
    private class Line(val text: String, val at: Long)
    private val notes = mutableListOf<Line>()
    private val undos = HashMap<String, Line>()

    // Its switch for notes, that its own settings turn on and off: off until the person turns it on. Off, no undo works.
    @Volatile var writes = false
        set(value) = synchronized(this) { field = value; if (!value) undos.clear() }

    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        onlyMyGlass()
        return when (method) {
            "hello" -> Bundle().apply {
                putInt("version", 1); putString("state", "ready"); putString("what", "home")
                putInt("count", 1); putLong("stamp", stamp); putString("notes", if (writes) "on" else "off")
            }
            "refresh" -> Bundle().apply { putString("result", "ok") }
            "act" -> act(arg, extras?.getString("verb"))
            "lists" -> if (!writes) Bundle().apply { putString("result", "not_allowed") } else Bundle().apply {
                putString("result", "ok")
                putStringArray("ids", arrayOf("notes")); putStringArray("titles", arrayOf("Notes")); putIntArray("keeps", intArrayOf(0))
                putInt("longest", 200)
            }
            "note" -> note(arg, extras)
            "unnote" -> unnote(arg)
            else -> Bundle()
        }
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor {
        onlyMyGlass()
        val rows = MatrixCursor(arrayOf("id", "title", "place", "kind", "state", "verb", "opens", "at"))
        rows.addRow(arrayOf<Any?>("light.kitchen", "Kitchen light", "Kitchen", "light", state(), offered(), 0, System.currentTimeMillis()))
        return rows
    }

    private fun state() = if (on) "on" else "off"
    private fun offered() = if (on) "off" else "on"   // what a touch would run now

    private fun act(id: String?, verb: String?): Bundle {
        // Any verb of the table for a light, not only the one offered now: "on" for a light that is on is done already.
        val known = id == "light.kitchen" && (verb == "on" || verb == "off")
        if (known && on != (verb == "on")) { on = verb == "on"; stamp++ }
        return Bundle().apply {
            putString("result", if (known) "done" else "not_allowed")
            putString("state", state())
            putString("verb", offered())
            putLong("at", System.currentTimeMillis())
        }
    }

    // Only the text of that touch, and only to the list that the row named: never in the log, nor anywhere but in the list.
    @Synchronized
    private fun note(list: String?, extras: Bundle?): Bundle {
        val text = extras?.getString("text")?.trim().orEmpty()
        val now = SystemClock.elapsedRealtime()
        forget(now)
        val result = when {
            !writes -> "not_allowed"
            text.isEmpty() || text.length > 200 || listOf("description", "day", "due").any { extras?.containsKey(it) == true } -> "not_allowed"
            list == "notes" && notes.any { it.text == text && now - it.at < 60_000 } -> "busy"   // a second touch, not a second line
            list != "notes" || extras?.getString("title") != "Notes" -> "changed"
            else -> "done"
        }
        return Bundle().apply {
            putString("result", result)
            if (result == "done") {
                val line = Line(text, now).also { notes += it }
                putString("undo", UUID.randomUUID().toString().also { undos[it] = line })
            }
        }
    }

    // That line and no other, while it is known; after that it is too late.
    @Synchronized
    private fun unnote(undo: String?): Bundle {
        forget(SystemClock.elapsedRealtime())
        val result = when {
            !writes -> "not_allowed"
            undo?.let(undos::remove)?.let { notes.remove(it) } == true -> "done"
            else -> "late"
        }
        return Bundle().apply { putString("result", result) }
    }

    // What can be taken back is kept for a minute, and then forgotten.
    private fun forget(now: Long) = undos.values.removeAll { now - it.at >= 60_000 }

    private fun onlyMyGlass() { /* as above */ }

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0
}
```

## A door for songs and films: the pact with myCar

myCar (`io.github.sirionero.mycar`) is not a source: it has no things, it has the music and video services that its user signed
in to there, and it can look for songs and films in them. Its door is a second, smaller pact, version 1, which myGlass has from
0.9.0. Another app with services could have the same door; for now myGlass only trusts myCar, by its package and by the
certificate it is signed with, which must be that of myGlass.

**Declaring it.** An exported `ContentProvider` with the action `io.github.sirionero.myglass.MEDIA` (not that of a source: a myGlass
of before would take it for a house). It answers only `io.github.sirionero.myglass` signed with the release certificate of
myGlass, as a source does ("Who may call whom"), and it never sends anything over the network unless `search` asks it to, or,
once it is `ready`, myGlass asks for the icon of a service that myCar doesn't have yet: then myCar fetches it from the site of that
service, and has it a few seconds later. The rows of myGlass's search ask for it again after 3 and then 10 seconds while they are on
the screen, and the next search asks for it too, until myCar has had the time to fetch it: once myCar still has none at least 10
seconds after the first time it had none, myGlass doesn't ask for it again for an hour, as each ask sends myCar to that site, and after
the hour it begins again the same way. After a yes to myGlass, on its card or with myGlass's own switch for myCar, they are asked anew.

**`call("hello", extras = { "version": 1 })`**, answered at once: `version` (1), `state` (`ask` until its user says yes to myGlass,
`ready`, `off` where they turned myGlass off in myCar), `name`, and while it is not `off`, `services`, a list of Bundles: `id`
(`spotify`, `youtube-music`, `apple-music`, `amazon-music`, `deezer`, `tidal`, `soundcloud`, `qobuz`, or `cinema:<host>` for a
site of films), `name`, `kind` (`music` or `video`), `icon` (a `content://` address at the door, optional), `signed_in` (1 or 0),
`answers` (1: it gives songs or films for words; 0: it only gives the page of the results) and `app`, the package of the app of
that service, where there is one. myGlass keeps of each service only `id`, `name`, `kind`, `answers` and `app`, in a file that
goes in no copy; it asks hello again at the first letter of a search where what it kept is older than ten minutes, never
because a search opens and never for each letter, and always from the page of its search.

**`call("allow", extras = { "on": true|false })`**: the yes, or taking it back; it answers with the `state` it keeps.

**`call("search", extras = { "service", "words", "limit" })`**, only after a touch on the row of that service: `words` are at most
100 letters, `limit` at most 10. It may take up to 12 s; a newer search stops the one before, which answers `error: stopped`.
It answers `results`, a list of Bundles with `title`, `by`, `duration` (ms), `art` (a `content://<authority>/art/<key>` at the
door: a JPEG of 192 points a side at most), `open` (the `https` address of that song or film) and `kind`; and `page`, the `https`
address of all the results. Or `error`: `sign_in`, `offline`, `no_answer`, `driving` (it does not search while it drives), `off`,
`unknown` (no such service), `stopped`. With `sign_in`, `offline`, `no_answer` and `driving` the row says why, and still offers the
page; after `off` and `unknown` myGlass asks hello again; `stopped` says nothing.

**`call("stop")`**: the search that is at the door is stopped. myGlass sends it only when one is there, when the words change or
the search goes.

**What myGlass believes.** Text is one line, as of any app (160 signs at most), ten results at most, each once. An address opens
only with `https` and at a host of its service, as `CAR_HOSTS` in `search/PlayerPages.kt` has them (`open.spotify.com`,
`music.youtube.com`, `music.apple.com`, `music.amazon.<country>`, `www.deezer.com`, `listen.tidal.com` and `tidal.com`,
`soundcloud.com`, `play.qobuz.com` and `open.qobuz.com`; for `cinema:<host>` that host and `www.<host>`): any other is as if it
were not there. A song opens in the app of its service, by package, where it is on the phone, or else as the phone opens that
address. A cover is read only at the door, and in 5.5 s at most. Of all this nothing is written in the log or on disk: of an
error only its kind.
