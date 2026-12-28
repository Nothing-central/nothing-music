# Music control API

`Music` (`com.nothingmusic`) accepts requests from apps signed with the same key.

Add this to the caller's manifest:

```xml
<uses-permission android:name="com.nothingmusic.permission.CONTROL" />
```

The permission is signature-level, so only apps signed with our key can hold it.

## Functions

Requests are broadcasts to `ExternalControlReceiver`.

| Action | Extra | Result |
| --- | --- | --- |
| `com.nothingmusic.ACTION_PLAY` | `name` (String, optional) | No `name`: resumes the current song. With `name`: plays the first song whose title contains it. |
| `com.nothingmusic.ACTION_PAUSE` | none | Pauses playback. |
| `com.nothingmusic.ACTION_NEXT` | none | Plays the next song in the queue. |
| `com.nothingmusic.ACTION_SEARCH` | `name` (String, required) | Ordered broadcast. Extras: `count` (Int), `results` (String[], "Title - Artist", up to 20), `ids` (long[]). |

Search and play-by-name scan the library first if it is empty. Title matching ignores case.

## Examples

```kotlin
// 1. Resume
sendBroadcast(Intent("com.nothingmusic.ACTION_PLAY").setPackage("com.nothingmusic"))

// 2. Pause
sendBroadcast(Intent("com.nothingmusic.ACTION_PAUSE").setPackage("com.nothingmusic"))

// 3. Next
sendBroadcast(Intent("com.nothingmusic.ACTION_NEXT").setPackage("com.nothingmusic"))

// 4. Search for "Sheng" (ordered broadcast)
val search = Intent("com.nothingmusic.ACTION_SEARCH")
    .setPackage("com.nothingmusic")
    .putExtra("name", "Sheng")
sendOrderedBroadcast(search, null, receiver, null, Activity.RESULT_CANCELED, null, null)
// In receiver: resultExtras.getInt("count"), getStringArray("results")

// 5. Play the first match for "Sheng"
val play = Intent("com.nothingmusic.ACTION_PLAY")
    .setPackage("com.nothingmusic")
    .putExtra("name", "Sheng")
sendOrderedBroadcast(play, null, receiver, null, Activity.RESULT_CANCELED, null, null)
```
