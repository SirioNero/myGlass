# Everything in one file

**Look > More > Everything in one file** writes what you made and chose into one file, where you say, and reads it back:
to keep it, or to take it to another phone. Nothing goes over the network. This page says what is in that file.

It is a zip:

| Entry | What it holds |
| --- | --- |
| `myglass.json` | What the file is. Always the first entry |
| `settings.json` | The Home with its icons, folders and widgets, the themes you added, and every choice in Look: the same file myGlass keeps on the phone |
| `search.json` | What the search looks for, as chosen in its settings. A file without it leaves those as they are |
| `photos/<name>` | The photos those name: wallpapers, and pictures in widgets |

```json
{
    "format": 1,
    "version": 300,
    "name": "0.3.0",
    "made": "2026-12-24T17:30:00Z",
    "profile": "0",
    "photos": ["4f7c2a1e-….webp"]
}
```

`version` and `name` are those of the myGlass that wrote it, `made` is when, and `photos` says which ones there must be.
`profile` is the number that phone has for the user it was made by: every app in `settings.json` is written with the one
of its own, `package/class#0`.

How often each app is opened, which the search counts to put first those opened more, is not in the file: as the page of
the search says, it stays on the phone.

The file is made whole in myGlass's own folder, and only then written where you say. Over a copy of another day, that
one is not touched before; and when the writing itself fails, only a file that was made for it is deleted.

## Reading it back

All of it, or nothing: the whole file is read and checked in a folder of its own before the question "It takes the
place of what is here now", and nothing on the phone changes until the answer is yes.

- A file with something missing, damaged, or not made by myGlass is refused.
- `format` goes up when a version that knows the old one would read the new one wrong: such a file is refused, and
  myGlass says that a newer version made it. So is a file of a newer version with something in `settings.json` or
  `search.json` that this one doesn't know: it would be lost without a word. In the file of an older version, something
  that is no longer used is left out.
- A tile outside the grid, or over another one, goes to the first free place. How a wallpaper lies is brought back to
  what a hand can do with it.
- The apps of the user who made the copy are looked for among those of the user who puts it back, whatever number each of
  them has: another phone, or another user of the same one. So are those of a profile that isn't there. The apps of a
  profile that is there too, such as a work profile, stay in it.
- An app that isn't there leaves no hole on the Home: neither its icon nor its widget is put back. The question says how
  many there are, to install them first, and the answer that they were left out. An app of a profile that is closed keeps
  its place.
- A ready-made widget that nobody has changed, in the copy of a version that had it otherwise, becomes the one that this
  version has as soon as it is on the Home, as it does after an update: its place and its size are those of the copy. One
  that was changed comes back as it was.
- A folder comes back with its name and with those of its apps that are there. With only one of them it is that app, in
  the place of the folder; with none it isn't put back.
- What an app put on the Home, a site, a contact, a conversation, is written there as an app is, with `shortcut:` and
  the id its app gave it where an app has its class: `package/shortcut:id#0`. That id is its app's own, and may say what
  it is for: the address of a site, or who a contact is. Nothing else of it is in the file: its name
  and its picture are Android's, kept on the phone beside `settings.json`. Where Android has it, on the same phone, or
  where its app offers it as one of its own actions, it comes back in its place. Elsewhere nobody can make it again for
  its app: it leaves no hole, the question counts those apart from the apps, and the answer says how many did not come,
  and that they are put back from their apps. Android says which ones it has only to the Home of the phone: when myGlass
  is not that, those it doesn't keep already are left out, and the question and the answer say that they come when it
  is. One that the Home lost with settings that could not be read is still on the phone, kept aside: a file that names it
  puts it back. A version before 0.4.0 that reads such a file takes each for an app: where that app is there its icon
  takes that place, where it isn't nothing is put there, and the rest of the Home is as the file has it.
- A widget of another app has an id that Android gave it on the phone it was on, for one user. Where Android doesn't know
  that id the widget keeps its place, with its size, and a tap puts it back.
- What Android allowed on the other phone is not in the file, nor is anything of the messages and of the events of the
  calendar that the search finds. Where it doesn't allow files, contacts, text messages, the calendar or the notifications,
  the search doesn't look in them even if the file says so: their switches are off, the page of the search says why, and
  Android is asked only when somebody turns them on. A widget that shows what plays or the events comes back in its place,
  and there it says that a tap asks; so does the line under the dots of the icons, on the page Look.
- That the search looked for the things of a house, or inside a music app, is in the file; none of those things is, nor
  which app was allowed to be asked for them, which somebody said with a finger on that phone. So each comes back switched
  off: the page of the search says that it was on in the copy, and no app is asked for anything until somebody turns it on
  there.

A field added to the settings, to the Home or to what the search looks for needs nothing here: it goes with the file.
What must not go with it, or means something else on another phone, does: see `Backup.kt` and its test.
