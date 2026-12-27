# The rules of myGlass for R8, after those of Android (proguard-android-optimize.txt). Only the release has R8.

# androidx.media, for the search inside the music apps (search/PlayerLink.kt). What goes from one app to the other inside a
# Parcel has the name of its class written in it, and the other side looks for the class by that name: a song that a music
# app has found comes as android.support.v4.media.MediaBrowserCompat$MediaItem, and the search goes to it with
# MediaBrowserCompat$SearchResultReceiver, which the music app makes again from its own copy of the library. Renamed, neither
# would be found, and nothing would come back. The library brings no rules of its own for this.
-keepnames class android.support.v4.media.** implements android.os.Parcelable
-keepnames class android.support.v4.os.ResultReceiver
-keepnames class * extends android.support.v4.os.ResultReceiver
-keepclassmembers class android.support.v4.media.** implements android.os.Parcelable {
    public static final ** CREATOR;
}
-keepclassmembers class * extends android.support.v4.os.ResultReceiver {
    public static final ** CREATOR;
}

# When a music app dies in the middle of a search, the library writes in the log the words that were looked for
# ("Remote error searching items with query: …", MediaBrowserCompat): myGlass never writes what somebody typed. Only this form
# of Log.i goes, with an error at the end, which myGlass itself never uses (LogTest has its rule, SearchPlayersTest this one).
-assumenosideeffects class android.util.Log {
    public static int i(java.lang.String, java.lang.String, java.lang.Throwable);
}

# Of what went wrong the log of myGlass says the kind, by the name of its class (javaClass.simpleName), and wherever a file of
# the user's is read, the kind alone: the words of such an error have a piece of the file (LogTest). R8 gives those classes
# names of a few letters, and "The copy can't be read: bm1" says nothing to anybody. Whatever can be thrown keeps its name,
# and only that: its members are renamed and taken away as all the others are.
-keepnames class * extends java.lang.Throwable
