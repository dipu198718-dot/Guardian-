package com.example.media

import android.content.Context
import com.example.data.local.MemoryCategory
import com.example.data.local.SmartMemoryManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class LocalMusicPlayerEngine(
    private val context: Context,
    private val libraryManager: MusicLibraryManager,
    private val memoryManager: SmartMemoryManager
) {
    private val _library = MutableStateFlow<List<LocalSong>>(emptyList())
    val library: StateFlow<List<LocalSong>> = _library.asStateFlow()

    val playbackState: StateFlow<MusicPlaybackState> = MusicPlaybackBus.state

    suspend fun refreshLibrary(): List<LocalSong> {
        val favs = memoryManager.getFavoriteSongs()
            .flatMap { listOf(it.title.lowercase(), it.content.lowercase()) }
            .toSet()
        val scanned = libraryManager.scanDeviceMusic(favs)
        _library.value = scanned
        return scanned
    }

    fun playSong(song: LocalSong, fromList: List<LocalSong> = _library.value) {
        val list = if (fromList.isEmpty()) listOf(song) else fromList
        val idx = list.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        MusicPlaybackService.playQueue(context, list, idx)
    }

    suspend fun playByVoiceQuery(query: String): Pair<String, List<LocalSong>> {
        if (!libraryManager.hasAudioPermission()) {
            return "Local songs dekhne aur chalane ke liye Audio permission chahiye. Online streaming ya YouTube se gaane nahi chalaungi — sirf phone mein saved gaane." to emptyList()
        }
        val songs = _library.value.ifEmpty { refreshLibrary() }
        return when (val outcome = libraryManager.searchSongs(songs, query)) {
            is SongSearchOutcome.EmptyLibrary ->
                "Tumhare phone ke internal storage ya SD card mein abhi koi saved music file nahi mili. Main sirf phone mein saved songs hi chalati hoon." to emptyList()

            is SongSearchOutcome.ExactOrSingle -> {
                playSong(outcome.songs.first(), outcome.songs)
                val first = outcome.songs.first()
                "Chalo, tumhare phone mein saved \"${first.title}\" (${first.artist}) chala diya! (${outcome.songs.size} tracks ready)" to outcome.songs
            }

            is SongSearchOutcome.MultipleMatches -> {
                val names = outcome.candidates.take(4).joinToString(", ") { "${it.title} (${it.artist})" }
                "\"${outcome.query}\" naam se ${outcome.candidates.size} gaane saved hain: $names. Kaunsa wala chalana hai?" to outcome.candidates
            }

            is SongSearchOutcome.NotFoundWithSuggestions -> {
                val sug = outcome.suggestions.joinToString(", ") { it.title }
                val suffix = if (sug.isNotBlank()) " Chaho toh phone mein saved yeh gaane try kar sakte ho: $sug." else ""
                "\"${outcome.query}\" tumhare phone mein saved nahi mila (main online streaming nahi karti).$suffix" to outcome.suggestions
            }
        }
    }

    fun togglePlayPause() {
        MusicPlaybackService.sendAction(context, MusicPlaybackService.ACTION_TOGGLE)
    }

    fun pause() {
        MusicPlaybackService.sendAction(context, MusicPlaybackService.ACTION_PAUSE)
    }

    fun resume() {
        MusicPlaybackService.sendAction(context, MusicPlaybackService.ACTION_RESUME)
    }

    fun next(): String {
        if (MusicPlaybackBus.queueSongs.isEmpty()) return "Abhi koi local song queue mein nahi hai."
        MusicPlaybackService.sendAction(context, MusicPlaybackService.ACTION_NEXT)
        return "Accha baba, agla gaana laga diya."
    }

    fun previous(): String {
        if (MusicPlaybackBus.queueSongs.isEmpty()) return "Abhi koi pichhla gaana queue mein nahi hai."
        MusicPlaybackService.sendAction(context, MusicPlaybackService.ACTION_PREV)
        return "Pichhla gaana wapas laga diya."
    }

    fun stop(): String {
        MusicPlaybackService.sendAction(context, MusicPlaybackService.ACTION_STOP)
        return "Theek hai, music band kar diya."
    }

    suspend fun toggleFavorite(song: LocalSong) {
        val existing = memoryManager.getFavoriteSongs().firstOrNull {
            it.content == song.id.toString() || it.title.equals(song.title, ignoreCase = true)
        }
        if (existing != null) {
            memoryManager.deleteMemory(existing.id)
        } else {
            memoryManager.rememberFact(
                category = MemoryCategory.FAVORITE_SONG,
                title = song.title,
                content = song.id.toString()
            )
        }
        refreshLibrary()
    }
}
