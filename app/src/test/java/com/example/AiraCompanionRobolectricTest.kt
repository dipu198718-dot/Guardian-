package com.example

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.BrainTier
import com.example.ai.CompanionMood
import com.example.ai.ConversationAIEngine
import com.example.ai.OfflineFirstAiRepository
import com.example.ai.OfflineLLMEngine
import com.example.ai.VoicePersonalityEngine
import com.example.comms.MessageAnalysisEngine
import com.example.comms.SmartCallingEngine
import com.example.comms.SmartMessagingEngine
import com.example.control.DeviceControlEngine
import com.example.control.VoiceCommandRouter
import com.example.data.local.AppDatabase
import com.example.data.local.MemoryCategory
import com.example.data.local.SmartMemoryManager
import com.example.data.local.VoiceProfileEntity
import com.example.media.LocalMusicPlayerEngine
import com.example.media.LocalSong
import com.example.media.MusicLibraryManager
import com.example.media.MusicMood
import com.example.media.SongSearchOutcome
import com.example.security.CyberSecurityEngine
import com.example.voice.OwnerVoiceProfileManager
import com.example.weather.WeatherRepository
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.PI
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = AiraApplication::class)
class AiraCompanionRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `personality discloses AI identity and adapts to mood and night mode offline`() {
        val personality = VoicePersonalityEngine()
        val offline = OfflineLLMEngine(context)

        val identityBlankName = offline.generateReply(
            userMessage = "Tum kaun ho? Kya tum insan ho?",
            recentHistory = emptyList(),
            memories = emptyList(),
            isNightMode = false,
            aiName = "",
            personalityEngine = personality
        )
        assertTrue(identityBlankName.text.contains("AI", ignoreCase = true))
        assertFalse(identityBlankName.text.contains("Aira", ignoreCase = true))

        val identityCustomName = offline.generateReply(
            userMessage = "Tum kaun ho? Kya tum insan ho?",
            recentHistory = emptyList(),
            memories = emptyList(),
            isNightMode = false,
            aiName = "Maya",
            personalityEngine = personality
        )
        assertTrue(identityCustomName.text.contains("Maya"))
        assertTrue(identityCustomName.text.contains("insaan nahi", ignoreCase = true))

        val sadReply = offline.generateReply(
            userMessage = "Aaj main bahut udaas aur akela feel kar raha hoon",
            recentHistory = emptyList(),
            memories = emptyList(),
            isNightMode = false,
            personalityEngine = personality
        )
        assertEquals(CompanionMood.COMFORTING, sadReply.mood)
        assertEquals(BrainTier.ON_DEVICE_OFFLINE, sadReply.brainTier)

        val nightGreeting = offline.generateReply(
            userMessage = "Hello Aira",
            recentHistory = emptyList(),
            memories = emptyList(),
            isNightMode = true,
            personalityEngine = personality
        )
        assertEquals(CompanionMood.NIGHT, nightGreeting.mood)
        assertFalse(nightGreeting.isPlaceholderCloudNotice)
    }

    @Test
    fun `offline first repository responds without internet or cloud placeholder notice`() = runTest {
        val personality = VoicePersonalityEngine()
        val offline = OfflineLLMEngine(context)
        val repo = OfflineFirstAiRepository(offline, personality)

        assertFalse(repo.isCloudGeminiConnected)
        val reply = repo.generateCompanionReply(
            userMessage = "Good night Aira",
            recentHistory = emptyList(),
            memories = emptyList(),
            isNightMode = true
        )
        assertFalse(reply.isPlaceholderCloudNotice)
        assertEquals(BrainTier.ON_DEVICE_OFFLINE, reply.brainTier)
    }

    @Test
    fun `voice command router toggles night mode by voice command`() = runTest {
        val memoryManager = SmartMemoryManager(db.memoryDao(), db.automationRuleDao())
        val offline = OfflineLLMEngine(context)
        val personality = VoicePersonalityEngine()
        val repo = OfflineFirstAiRepository(offline, personality)
        val conversationEngine = ConversationAIEngine(repo, db.chatMessageDao(), memoryManager)
        val securityEngine = CyberSecurityEngine(context, db.securityReportDao())
        val weatherRepo = WeatherRepository(context, db.weatherCacheDao())
        val callingEngine = SmartCallingEngine(context)
        val analysisEngine = MessageAnalysisEngine(db.authorizedConversationDao())
        val messagingEngine = SmartMessagingEngine(context, callingEngine, analysisEngine, repo)
        val musicLibraryManager = MusicLibraryManager(context)
        val musicPlayerEngine = LocalMusicPlayerEngine(context, musicLibraryManager, memoryManager)
        val deviceControl = DeviceControlEngine(context)

        val router = VoiceCommandRouter(
            deviceControl = deviceControl,
            musicEngine = musicPlayerEngine,
            securityEngine = securityEngine,
            weatherRepository = weatherRepo,
            callingEngine = callingEngine,
            messagingEngine = messagingEngine,
            conversationEngine = conversationEngine
        )

        var toggledNightState: Boolean? = null
        val report = router.processInput(
            rawInput = "Night mode on karo",
            pending = null,
            isNightMode = false,
            onToggleNightMode = { toggledNightState = it }
        )
        assertEquals(true, toggledNightState)
        assertEquals(CompanionMood.NIGHT, report.mood)
        assertTrue(report.executedSteps.contains("Night Mode ON"))

        var renamedTo: String? = null
        val renameReport = router.processInput(
            rawInput = "Apna naam Maya rakh lo",
            pending = null,
            isNightMode = false,
            onUpdateAiName = { renamedTo = it }
        )
        assertEquals("Maya", renamedTo)
        assertTrue(renameReport.spokenReply.contains("Maya"))

        val empatheticReply = offline.generateReply(
            userMessage = "Bahut dimag kharab hai, frustrated hoon",
            recentHistory = emptyList(),
            memories = emptyList(),
            isNightMode = false,
            personalityEngine = personality
        )
        assertEquals(CompanionMood.EMPATHETIC, empatheticReply.mood)

        val adviceReply = offline.generateReply(
            userMessage = "Career ke liye koi salah do",
            recentHistory = emptyList(),
            memories = emptyList(),
            isNightMode = false,
            personalityEngine = personality
        )
        assertEquals(CompanionMood.WISE_ADVISOR, adviceReply.mood)
        assertTrue(adviceReply.text.isNotBlank())

        val mixedReport = router.processInput(
            rawInput = "Main bahut tired aur stressed hoon aur battery status batao",
            pending = null,
            isNightMode = false
        )
        assertEquals(CompanionMood.COMFORTING, mixedReport.mood)
        assertTrue(mixedReport.spokenReply.contains("battery", ignoreCase = true) || mixedReport.executedSteps.any { it.contains("Battery", ignoreCase = true) })
        assertTrue(mixedReport.spokenReply.length > 60)

        val gussaReply = offline.generateReply(
            userMessage = "Chup raho, baad mein baat karunga",
            recentHistory = emptyList(),
            memories = emptyList(),
            isNightMode = false,
            personalityEngine = personality
        )
        assertEquals(CompanionMood.NAKHRE, gussaReply.mood)

        val pyarReply = offline.generateReply(
            userMessage = "I love you jaan, miss you",
            recentHistory = emptyList(),
            memories = emptyList(),
            isNightMode = false,
            personalityEngine = personality
        )
        assertEquals(CompanionMood.PLAYFUL, pyarReply.mood)

        var scheduledMorningHour: Int? = null
        val weatherScheduleReport = router.processInput(
            rawInput = "Subah 7 baje weather batana",
            pending = null,
            isNightMode = false,
            onUpdateWeatherSchedule = { _, m, _ -> scheduledMorningHour = m }
        )
        assertEquals(7, scheduledMorningHour)
        assertTrue(weatherScheduleReport.spokenReply.contains("7"))
    }

    @Test
    fun `owner voice profile recognizes matching acoustic frequency`() {
        val manager = OwnerVoiceProfileManager(context, db.voiceProfileDao())
        val sampleRate = 16000
        val targetHz = 180.0
        val samples = List(4096) { i ->
            (sin(2.0 * PI * targetHz * i / sampleRate) * 6000.0).toInt().toShort()
        }
        val stored = VoiceProfileEntity(
            id = 1,
            ownerName = "Aarav",
            avgPitchHz = 180f,
            rmsEnergy = 4242f,
            zeroCrossingRate = (2.0 * targetHz / sampleRate).toFloat()
        )
        val match = manager.matchRawSamplesAgainstStored(samples, sampleRate, stored)
        assertTrue(match.isMatch)
        assertTrue(match.similarityPercent >= 62)
        assertTrue(match.detail.contains("Aarav"))
    }

    @Test
    fun `local music search handles romantic mood, disambiguation, and missing songs offline`() {
        val manager = MusicLibraryManager(context)
        val sampleSongs = listOf(
            LocalSong(1L, "Tum Hi Ho", "Arijit Singh", "Aashiqui 2", 260000L, Uri.EMPTY, "audio/mpeg", MusicMood.ROMANTIC),
            LocalSong(2L, "Tum Hi Ho Remix", "Arijit Singh", "Club", 210000L, Uri.EMPTY, "audio/mpeg", MusicMood.ENERGETIC),
            LocalSong(3L, "Hanuman Chalisa", "Hariharan", "Devotional", 420000L, Uri.EMPTY, "audio/mpeg", MusicMood.BHAJAN)
        )

        val romantic = manager.searchSongs(sampleSongs, "romantic")
        assertTrue(romantic is SongSearchOutcome.ExactOrSingle)

        val exact = manager.searchSongs(sampleSongs, "Tum Hi Ho")
        assertTrue(exact is SongSearchOutcome.ExactOrSingle)

        val multi = manager.searchSongs(sampleSongs, "Tum")
        assertTrue(multi is SongSearchOutcome.MultipleMatches)

        val missing = manager.searchSongs(sampleSongs, "Shape of You")
        assertTrue(missing is SongSearchOutcome.NotFoundWithSuggestions)
    }

    @Test
    fun `smart memory and authorized chat analysis persist locally in room`() = runTest {
        val memoryManager = SmartMemoryManager(db.memoryDao(), db.automationRuleDao())
        val id = memoryManager.rememberFact(MemoryCategory.PREFERENCE, "Tea", "Adrak Chai")
        assertTrue(id > 0)
        assertEquals(1, memoryManager.getAllMemoriesOnce().size)

        val analysisEngine = MessageAnalysisEngine(db.authorizedConversationDao())
        val analyzed = analysisEngine.analyzeAndSaveAuthorizedChat(
            contactName = "Rahul",
            appName = "WhatsApp",
            rawConversationText = "Rahul: Kal office meeting kab hai?\nMe: Subah 10 baje milte hain."
        )
        assertTrue(analyzed.unansweredQuestion.contains("?"))
        assertTrue(analyzed.commitments.contains("milte", ignoreCase = true))
    }

    @Test
    fun `cyber security engine runs audit and records report`() = runTest {
        val engine = CyberSecurityEngine(context, db.securityReportDao())
        val report = engine.runFullDeviceAudit()
        assertTrue(report.overallRiskScore in 0..100)
        assertTrue(report.osLimitationsNote.contains("sandbox", ignoreCase = true))
    }
}
