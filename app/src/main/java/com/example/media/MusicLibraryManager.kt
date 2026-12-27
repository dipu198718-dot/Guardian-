package com.example.media

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class MusicMood(val displayName: String) {
    ALL("All Saved Songs"),
    ROMANTIC("Romantic"),
    SAD("Sad & Soulful"),
    BHAJAN("Bhajan & Devotional"),
    ENERGETIC("Party & Energetic"),
    CHILL("Chill & Lo-Fi")
}

data class LocalSong(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val contentUri: Uri,
    val mimeType: String,
    val mood: MusicMood,
    val isFavorite: Boolean = false
) {
    val formattedDuration: String
        get() {
            val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
            val min = totalSec / 60L
            val sec = totalSec % 60L
            return "%d:%02d".format(min, sec)
        }
}

sealed interface SongSearchOutcome {
    data class ExactOrSingle(val songs: List<LocalSong>, val reason: String) : SongSearchOutcome
    data class MultipleMatches(val query: String, val candidates: List<LocalSong>) : SongSearchOutcome
    data class NotFoundWithSuggestions(val query: String, val suggestions: List<LocalSong>) : SongSearchOutcome
    data object EmptyLibrary : SongSearchOutcome
}

class MusicLibraryManager(private val context: Context) {

    fun hasAudioPermission(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun scanDeviceMusic(favoriteIds: Set<String> = emptySet()): List<LocalSong> =
        withContext(Dispatchers.IO) {
            if (!hasAudioPermission()) return@withContext emptyList()

            val results = mutableListOf<LocalSong>()
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }

            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.MIME_TYPE,
                MediaStore.Audio.Media.IS_MUSIC
            )

            val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 15000"
            val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

            runCatching {
                context.contentResolver.query(collection, projection, selection, null, sortOrder)?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                    val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val title = cursor.getString(titleCol)?.trim().orEmpty().ifEmpty { "Unknown Track" }
                        val artistRaw = cursor.getString(artistCol)?.trim().orEmpty()
                        val artist = if (artistRaw.isEmpty() || artistRaw == "<unknown>") "Unknown Artist" else artistRaw
                        val album = cursor.getString(albumCol)?.trim().orEmpty().ifEmpty { "Local Music" }
                        val duration = cursor.getLong(durCol)
                        val mime = cursor.getString(mimeCol)?.trim().orEmpty().ifEmpty { "audio/*" }
                        val uri = ContentUris.withAppendedId(collection, id)
                        val mood = classifyMood(title, artist, album)

                        results.add(
                            LocalSong(
                                id = id,
                                title = title,
                                artist = artist,
                                album = album,
                                durationMs = duration,
                                contentUri = uri,
                                mimeType = mime,
                                mood = mood,
                                isFavorite = favoriteIds.contains(id.toString()) || favoriteIds.contains(title.lowercase())
                            )
                        )
                    }
                }
            }
            results
        }

    fun searchSongs(library: List<LocalSong>, query: String): SongSearchOutcome {
        if (library.isEmpty()) return SongSearchOutcome.EmptyLibrary
        val q = query.trim().lowercase()
        if (q.isBlank() || q == "all" || q == "music" || q == "gaana") {
            return SongSearchOutcome.ExactOrSingle(library, "Playing saved local songs")
        }

        // Mood / Playlist searches
        when {
            q.contains("romantic") || q.contains("pyaar") || q.contains("love") -> {
                val matches = library.filter { it.mood == MusicMood.ROMANTIC }
                return if (matches.isNotEmpty()) {
                    SongSearchOutcome.ExactOrSingle(matches, "Romantic playlist from your saved songs")
                } else {
                    SongSearchOutcome.NotFoundWithSuggestions("Romantic songs", library.take(3))
                }
            }
            q.contains("sad") || q.contains("udaas") || q.contains("dard") || q.contains("heartbreak") -> {
                val matches = library.filter { it.mood == MusicMood.SAD }
                return if (matches.isNotEmpty()) {
                    SongSearchOutcome.ExactOrSingle(matches, "Sad & soulful local tracks")
                } else {
                    SongSearchOutcome.NotFoundWithSuggestions("Sad songs", library.take(3))
                }
            }
            q.contains("bhajan") || q.contains("aarti") || q.contains("devotional") || q.contains("mantra") -> {
                val matches = library.filter { it.mood == MusicMood.BHAJAN }
                return if (matches.isNotEmpty()) {
                    SongSearchOutcome.ExactOrSingle(matches, "Devotional & Bhajan local tracks")
                } else {
                    SongSearchOutcome.NotFoundWithSuggestions("Bhajan songs", library.take(3))
                }
            }
            q.contains("party") || q.contains("dance") || q.contains("energetic") -> {
                val matches = library.filter { it.mood == MusicMood.ENERGETIC }
                return if (matches.isNotEmpty()) {
                    SongSearchOutcome.ExactOrSingle(matches, "Energetic local tracks")
                } else {
                    SongSearchOutcome.NotFoundWithSuggestions("Party songs", library.take(3))
                }
            }
            q.contains("favourite") || q.contains("favorite") || q.contains("pasandida") -> {
                val favs = library.filter { it.isFavorite }
                return if (favs.isNotEmpty()) {
                    SongSearchOutcome.ExactOrSingle(favs, "Your saved favourite songs")
                } else {
                    SongSearchOutcome.NotFoundWithSuggestions("Favourite songs", library.take(3))
                }
            }
        }

        // Artist / Album / Title matching
        val artistMatches = library.filter { it.artist.lowercase().contains(q) }
        if (artistMatches.isNotEmpty()) {
            return SongSearchOutcome.ExactOrSingle(artistMatches, "Songs by matching artist on your device")
        }

        val albumMatches = library.filter { it.album.lowercase().contains(q) }
        if (albumMatches.isNotEmpty()) {
            return SongSearchOutcome.ExactOrSingle(albumMatches, "Songs from matching album on your device")
        }

        val exactTitle = library.filter { it.title.lowercase() == q }
        if (exactTitle.size == 1) {
            return SongSearchOutcome.ExactOrSingle(exactTitle, "Found exact track")
        }

        val partialTitle = library.filter { it.title.lowercase().contains(q) }
        return when {
            partialTitle.size == 1 -> SongSearchOutcome.ExactOrSingle(partialTitle, "Found saved track")
            partialTitle.size > 1 -> SongSearchOutcome.MultipleMatches(query, partialTitle)
            else -> {
                // Token similarity suggestions
                val tokens = q.split(Regex("\\s+")).filter { it.length >= 2 }
                val similar = library.filter { song ->
                    tokens.any { t ->
                        song.title.lowercase().contains(t) || song.artist.lowercase().contains(t)
                    }
                }.ifEmpty { library.take(3) }
                SongSearchOutcome.NotFoundWithSuggestions(query, similar.take(4))
            }
        }
    }

    private fun classifyMood(title: String, artist: String, album: String): MusicMood {
        val text = "$title $artist $album".lowercase()
        return when {
            listOf("bhajan", "aarti", "chalisa", "mantra", "shiv", "krishna", "ram", "hanuman", "devotional", "kirtan")
                .any { it in text } -> MusicMood.BHAJAN

            listOf("sad", "tanhai", "judai", "dard", "bewafa", "alvida", "khamoshi", "broken", "cry", "channa", "agar tum")
                .any { it in text } -> MusicMood.SAD

            listOf("love", "ishq", "pyaar", "dil", "mohabbat", "tum hi ho", "kesariya", "romantic", "jaan", "sanam", "arijit")
                .any { it in text } -> MusicMood.ROMANTIC

            listOf("party", "dance", "dj", "remix", "bass", "beat", "nach", "swag", "badshah", "honey")
                .any { it in text } -> MusicMood.ENERGETIC

            else -> MusicMood.CHILL
        }
    }
}
