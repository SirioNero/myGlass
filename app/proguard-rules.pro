# The rules of myGlass for R8, after those of Android (proguard-android-optimize.txt). Only the release has R8.

# Of what went wrong the log of myGlass says the kind, by the name of its class (javaClass.simpleName), and wherever a file of
# the user's is read, the kind alone: the words of such an error have a piece of the file (LogTest). R8 gives those classes
# names of a few letters, and "The copy can't be read: bm1" says nothing to anybody. Whatever can be thrown keeps its name,
# and only that: its members are renamed and taken away as all the others are.
-keepnames class * extends java.lang.Throwable
