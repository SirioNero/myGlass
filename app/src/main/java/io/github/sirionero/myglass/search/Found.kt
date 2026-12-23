package io.github.sirionero.myglass.search

import android.content.pm.ShortcutInfo
import androidx.compose.runtime.Immutable
import io.github.sirionero.myglass.apps.AppEntry

/** One row of the results. */
@Immutable
sealed interface Found {
    /** No other row of its group has the same. */
    val id: String

    /** [said] is what was typed, as it was understood; [copied] what a touch leaves in the clipboard. */
    data class Sum(val said: String, val result: String, val copied: String) : Found {
        override val id get() = "sum"
    }

    data class App(val app: AppEntry) : Found {
        override val id get() = app.key
    }

    /** Something an app offers to do: a chat, a new tab. */
    data class Action(val name: String, val app: AppEntry, val shortcut: ShortcutInfo) : Found {
        override val id get() = "${app.key} ${shortcut.id}"
    }

    data class Page(val page: PhonePage) : Found {
        override val id get() = page.name
    }

    /** A number that was typed. */
    data class Call(val number: String) : Found {
        override val id get() = "call"
    }

    data class Human(val person: Person) : Found {
        override val id get() = "${person.id}"
    }

    data class Document(val file: Filed) : Found {
        override val id get() = "${file.id}"
    }

    /** An app that is not on the phone. */
    data class Download(val app: Listed) : Found {
        override val id get() = app.id
    }

    data class Web(val typed: String) : Found {
        override val id get() = "web"
    }

    data class InStore(val typed: String, val store: Store) : Found {
        override val id get() = store.id
    }
}
