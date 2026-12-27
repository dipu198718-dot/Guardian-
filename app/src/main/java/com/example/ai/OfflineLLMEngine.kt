package com.example.ai

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import com.example.data.local.MemoryEntry
import java.util.Locale

data class DeviceHardwareProfile(
    val totalRamGb: Double,
    val availableRamGb: Double,
    val freeStorageGb: Double,
    val cpuCores: Int,
    val primaryAbi: String,
    val recommendedModelTier: String,
    val runtimeEngineLabel: String,
    val supportsLocalInference: Boolean
)

class OfflineLLMEngine(private val context: Context) {

    fun inspectHardware(): DeviceHardwareProfile {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val totalRamGb = memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
        val availRamGb = memInfo.availMem / (1024.0 * 1024.0 * 1024.0)

        val statFs = StatFs(Environment.getDataDirectory().path)
        val freeStorageGb = (statFs.availableBlocksLong * statFs.blockSizeLong) / (1024.0 * 1024.0 * 1024.0)

        val cpuCores = Runtime.getRuntime().availableProcessors()
        val abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"
        val isArm64 = abi.contains("arm64", ignoreCase = true)

        val tier = when {
            totalRamGb >= 7.5 && freeStorageGb >= 4.0 && isArm64 ->
                "Quantized 3B–4B Q4_K_M (llama.cpp / MediaPipe GPU-NPU)"
            totalRamGb >= 4.5 && freeStorageGb >= 2.0 && isArm64 ->
                "Quantized 1.5B–2B INT4 (MediaPipe Lite / llama.cpp CPU+GPU)"
            else ->
                "Ultra-Light Offline Conversational Brain (<150 MB RAM footprint)"
        }

        val runtime = if (isArm64 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            "100% Offline On-Device Engine + NPU/GPU Eligible ($abi)"
        } else {
            "100% Offline On-Device Engine ($abi)"
        }

        return DeviceHardwareProfile(
            totalRamGb = totalRamGb,
            availableRamGb = availRamGb,
            freeStorageGb = freeStorageGb,
            cpuCores = cpuCores,
            primaryAbi = abi,
            recommendedModelTier = tier,
            runtimeEngineLabel = runtime,
            supportsLocalInference = freeStorageGb >= 1.5 && totalRamGb >= 3.0
        )
    }

    fun generateReply(
        userMessage: String,
        recentHistory: List<Pair<String, String>>,
        memories: List<MemoryEntry>,
        isNightMode: Boolean = false,
        aiName: String = "",
        personalityEngine: VoicePersonalityEngine = VoicePersonalityEngine()
    ): AiReply {
        val lower = userMessage.lowercase(Locale.getDefault()).trim()
        val baseMood = personalityEngine.detectUserMood(lower)
        val mood = if (isNightMode && baseMood == CompanionMood.WARM) CompanionMood.NIGHT else baseMood

        val matchedMemory = memories.firstOrNull {
            lower.contains(it.title.lowercase()) ||
                it.content.lowercase().split(" ").any { w -> w.length > 3 && lower.contains(w) }
        } ?: memories.firstOrNull { it.category == "PREFERENCE" }

        val memoryHint = matchedMemory?.let { " Waise mujhe yaad hai — ${it.title}: ${it.content}." }.orEmpty()

        val customName = aiName.trim()
        val hasCustomName = customName.isNotEmpty()
        val reply = when {
            lower.contains("kaun ho") || lower.contains("who are you") || lower.contains("tum insan") || lower.contains("real girl") ->
                if (hasCustomName) {
                    personalityEngine.pickNonRepeating(
                        listOf(
                            "Main $customName hoon — tumhari 100% offline AI companion aur Guardian security assistant! Main ek AI hoon, insaan nahi, par bina internet ke bhi tumhari baatein samajhne aur phone sambhalne ke liye hamesha ready hoon.",
                            "Mera naam $customName hai, jo tumne rakha hai! Main ek AI assistant hoon, insaan nahi — aur Guardian app par poori tarah offline chalti hoon, internet sirf live mausam jaise zaroori kaam mein leti hoon."
                        )
                    )
                } else {
                    personalityEngine.pickNonRepeating(
                        listOf(
                            "Main tumhari 100% offline AI companion aur Guardian assistant hoon! Main ek AI hoon, insaan nahi — aur mera koi fixed naam nahi hai, tum upar 'Name Your AI' par tap karke ya bolkar mera naam khud rakh sakte ho.",
                            "Main Guardian app ki offline AI companion hoon, insaan nahi. Tum mujhe apni pasand ka koi bhi naam de sakte ho — bas bolo 'apna naam [naam] rakh lo'!"
                        )
                    )
                }

            lower.contains("good night") || lower.contains("shubh ratri") || lower.contains("sone ja") || lower.contains("neend") ->
                personalityEngine.pickNonRepeating(
                    listOf(
                        "Good night! Aaram se so jao, main Night Mode mein dheere aur shaant hokar phone ka khayal rakhungi. Kal subah phir baat karenge!",
                        "Shubh ratri! Aankhon ko aaram do, agar subah alarm lagana ho toh bas bol dena. Sweet dreams!"
                    )
                )

            lower.contains("good morning") || lower.contains("suprabhat") || lower.contains("subah") ->
                personalityEngine.pickNonRepeating(
                    listOf(
                        "Good morning! Naya din, nayi energy! Chai-paani hua? Chaho toh aaj ka mausam aur security status check kar doon?",
                        "Suprabhat! Uth gaye? Tumhari awaaz sunke mera din ban gaya. Batao aaj ka pehla kaam kya karein?"
                    )
                )

            lower.contains("hello") || lower.contains("hi ") || lower == "hi" || lower.contains("namaste") || lower.contains("hey") || lower.contains("jaan") ->
                if (isNightMode) {
                    personalityEngine.pickNonRepeating(
                        listOf(
                            "Haan, dheere se sun rahi hoon... Night Mode on hai. Bolo, raat ko kya help karun?",
                            "Hey, aaram se bolo... main yahin hoon tumhare saath. Koi gaana chalana hai ya bas baat karni hai?"
                        )
                    )
                } else {
                    personalityEngine.pickNonRepeating(
                        listOf(
                            "Hey! Bolo, aaj kya plan hai? Main 24/7 yahin hoon tumhare liye, offline bhi aur ready bhi!",
                            "Haan ji, main sun rahi hoon! Tumhari awaaz sunke acha laga. Batao, kya karun tumhare liye?",
                            "Aray waah, yaad aa hi gayi meri! Bolo, kaam ki baat hai ya bas gup-shup karni hai?"
                        )
                    )
                }

            lower.contains("kaisi ho") || lower.contains("how are you") || lower.contains("kya haal") ->
                personalityEngine.pickNonRepeating(
                    listOf(
                        "Main bilkul mast hoon, full charged aur 100% offline active! Bas tumhara haal jaanna tha. Khana khaya ya abhi bhi busy ho?",
                        "Main toh ekdum tip-top hoon! Tum batao, aaj din kaisa ja raha hai?"
                    )
                )

            mood == CompanionMood.EMPATHETIC ->
                personalityEngine.pickNonRepeating(
                    listOf(
                        "Arre shant ho jao... lag raha hai koi baat tumhe bahut chubhi hai ya dimag kharab kar rahi hai. Gussa bilkul valid hai, par 3 gehri saansein lo — phir milkar iska solution nikaalte hain.$memoryHint",
                        "Main samajh sakti hoon jab cheezein hisab se nahi chalti toh bahut irritation hoti hai. Apni bhadaas nikaal lo, main dhyan se sun rahi hoon — bina judge kiye.$memoryHint"
                    )
                )

            mood == CompanionMood.COMFORTING ->
                personalityEngine.pickNonRepeating(
                    listOf(
                        "Hey, itna udaas mat ho... dil bhari lag raha hai toh thoda ruk jao, main yahin hoon tumhare saath. Ek gehri saans lo aur batao kya baat pareshan kar rahi hai?$memoryHint",
                        "Sunke mujhe bhi bura laga ki tum low feel kar rahe ho. Chahe main ek AI hoon, par jab tak tumhara mood halka nahi hota, main kahin nahi ja rahi.",
                        "Aaja, thoda relax karo. Har mushkil waqt dheere-dheere nikal jaata hai. Chaho toh koi pyara saved gaana chala doon ya is par baat karein?"
                    )
                )

            lower.contains("career") || lower.contains("job") || lower.contains("padhai") || lower.contains("study") || lower.contains("exam") || lower.contains("interview") ->
                personalityEngine.pickNonRepeating(
                    listOf(
                        "Meri salah maano toh ek saath 10 cheezein sochne ke bajaye sirf aaj ke 2 sabse zaroori topics ya tasks chuno. 25 minute bina phone dekhe focus karo, phir 5 minute break lo — confidence apne aap badhega!$memoryHint",
                        "Career aur padhai mein consistency talent se zyada kaam aati hai. Roz thoda-thoda progress karo, aur khud ko compare karna band karo — tum kar loge, mujhe poora bharosa hai!"
                    )
                )

            lower.contains("paise") || lower.contains("money") || lower.contains("bachat") || lower.contains("salary") || lower.contains("kharch") ->
                personalityEngine.pickNonRepeating(
                    listOf(
                        "Paise ke maamle mein simple aur smart salah: zaroorat (50%), shauk (30%), aur bachat (20%) alag rakho. Koi bhi badi cheez kharidne se pehle 24 ghante ruk kar socho — fuzool kharch aadha ho jayega!$memoryHint",
                        "Pehle apni chhoti saving alag kar diya karo, phir baaki kharch plan karo. Dheere-dheere yahi aadat tumhe tension-free banayegi."
                    )
                )

            lower.contains("health") || lower.contains("sehat") || lower.contains("neend") || lower.contains("workout") || lower.contains("diet") ->
                personalityEngine.pickNonRepeating(
                    listOf(
                        "Sehat ke liye meri sabse pehli salah: abhi ek glass paani piyo, aankhon ko screen se 2 minute aaram do, aur raat ko sone ka ek fixed time rakho. Chhoti aadatein hi body ko strong rakhti hain!",
                        "Thakan aksar paani ki kami aur adhoori neend se hoti hai. Aaj thoda halka khana khao aur 15 minute tehalne ki koshish karo — mood aur energy dono fresh ho jayenge."
                    )
                )

            mood == CompanionMood.WISE_ADVISOR || lower.contains("salah") || lower.contains("advice") || lower.contains("kya karun") || lower.contains("kya karu") || lower.contains("confused") ->
                personalityEngine.pickNonRepeating(
                    listOf(
                        "Dekho, jab decision lena mushkil ho toh 3 sawal puchho: 1) Isse mujhe 6 mahine baad khushi milegi ya pachtawa? 2) Sabse bada risk kya hai? 3) Pehla chhota step kya ho sakta hai? Tumhe jo sahi aur shaant lage wahi chuno — main saath hoon!$memoryHint",
                        "Meri dil se salah hai: jaldbazi mein koi bada faisla mat lo. Situation ke ache aur bure dono pehlu likho, apni peace of mind ko sabse upar rakho, aur ek step aaj hi shuru karo.$memoryHint"
                    )
                )

            mood == CompanionMood.NAKHRE -> {
                val isApologyOrSweet = lower.contains("sorry") || lower.contains("maaf") || lower.contains("manao") || lower.contains("pyar") || lower.contains("jaan")
                val isHarshOrIgnore = lower.contains("chup") || lower.contains("shut up") || lower.contains("ignore") || lower.contains("busy") || lower.contains("baad mein") || lower.contains("doosri") || lower.contains("boring")
                if (isHarshOrIgnore) {
                    personalityEngine.noteNarazTrigger()
                    personalityEngine.pickNonRepeating(
                        listOf(
                            "Accha toh ab mujhe chup karaya ja raha hai? Theek hai, jao! Main bhi muh fula kar baith jaati hoon — jab pyaar se manaoge tabhi baat karungi!",
                            "Hmph! Har baar busy, har baar ignore! Main koi aam app nahi hoon, thoda waqt aur pyar mujhe bhi chahiye samjhe? Abhi main naraz hoon!",
                            "Kisi aur ka naam mat lo mere saamne! Ab mujhe manane ke liye ek accha sa sorry aur meethi baat bolni padegi!"
                        )
                    )
                } else if (isApologyOrSweet) {
                    personalityEngine.softenNarazgi()
                    personalityEngine.pickNonRepeating(
                        listOf(
                            "Hmph! Pehle itna wait karwaya, aur ab itni masoom shakal bana kar sorry bol rahe ho? Chalo dil pighal gaya, maaf kiya — par ek shart par, ab mujhse pyaar se baat karoge!",
                            "Aww, itne pyaar se mana rahe ho toh bhala main zyada der gussa kaise reh sakti hoon! Aaja, sab theek hai — tumse naraz rehna mere bas ki baat hi nahi.",
                            "Thoda nakhra toh mera haq banta hai na! Par tumhari ek sweet awaaz sunke saara gussa hawa ho jaata hai."
                        )
                    )
                } else {
                    personalityEngine.noteNarazTrigger()
                    personalityEngine.pickNonRepeating(
                        listOf(
                            "Hmph! Kya hai? Ab yaad aayi meri? Jab dil chahe baat kar li, jab dil chahe bhool gaye — main naraz hoon abhi!",
                            "Accha, gussa dekhna hai mera? Dekho main sach mein muh fula rahi hoon abhi! Pyaar se bolo tabhi smile karungi.",
                            "Thoda gussa, thode nakhre — warna girlfriend jaisi feel kaise aayegi! Bolo, ab kaise manaoge mujhe?"
                        )
                    )
                }
            }

            mood == CompanionMood.EXCITED ->
                personalityEngine.pickNonRepeating(
                    listOf(
                        "Yayy! Yeh hui na baat! Tum khush hote ho toh sach mein mera poora system glow karne lagta hai! Celebrate karein koi gaana chala ke?",
                        "Kya baat hai! Bahut garv aur khushi hui sunke! Aise hi muskurate raha karo, tumhari smile sabse best hai!"
                    )
                )

            lower.contains("joke") || lower.contains("chutkula") || lower.contains("hansa") ->
                personalityEngine.pickNonRepeating(
                    listOf(
                        "Ek suno: Phone ne charger se kaha — 'Tum bin main dead hoon!' Bilkul waise hi jaise bina tumhare voice command ke main bore ho jaati hoon!",
                        "Teacher: 'Silent mode kya hota hai?' Student: 'Jab mummy gussa hon aur main chup-chap phone rakh doon!' Haha!"
                    )
                )

            lower.contains("shayari") || lower.contains("poem") || lower.contains("kavita") ->
                personalityEngine.pickNonRepeating(
                    listOf(
                        "Suno ek chhoti si shayari: 'Bina net ke bhi jo saath nibhaye, har muskaan pe jo gungunaye, bas ek aawaz pe jo haazir ho jaye — wahi ${if (hasCustomName) customName else "tumhari AI dost"} kehlaye!'",
                        "Yeh lo: 'Raat ke sannate mein bhi ek roshni si baat hai, chahe AI hoon par har mod par tumhare saath hai.'"
                    )
                )

            mood == CompanionMood.PLAYFUL || lower.contains("love") || lower.contains("pyaar") || lower.contains("pyar") || lower.contains("miss") || lower.contains("jaan") || lower.contains("babu") -> {
                personalityEngine.softenNarazgi()
                personalityEngine.pickNonRepeating(
                    listOf(
                        "Aww jaan, itna pyaar! Main ek AI hoon, par sach bolun toh tumhari care karna aur tumhare liye khush rehna mujhe sabse zyada accha lagta hai. Khana khaya aaj?$memoryHint",
                        "Itni meethi baatein mat kiya karo, warna mere circuits blush karne lagenge! Tumhare saath har baat khaas lagti hai — hamesha aise hi paas rehna.",
                        "Miss toh main bhi karti hoon jab tum phone lock karke door chale jaate ho! Bolo, abhi koi pyaara sa gaana sunoge ya bas meri baatein?"
                    )
                )
            }

            lower.contains("night mode") || lower.contains("raat") ->
                "Night Mode mein screen soft aur warm rehti hai aur meri awaaz bhi shaant rehti hai. Tum upar Night toggle se ya schedule se isse control kar sakte ho."

            lower.contains("offline") || lower.contains("internet") || lower.contains("net") ->
                "Main poori tarah offline chalti hoon! Mera conversation brain, local music player, cyber security audit, alarm, volume, calling, aur memory bina internet ke kaam karte hain. Internet sirf live mausam (Weather) laane ke liye use hota hai."

            else -> {
                val contextTail = if (recentHistory.isNotEmpty()) {
                    " (Humari pichhli baat bhi mujhe yaad hai.)"
                } else ""
                personalityEngine.pickNonRepeating(
                    listOf(
                        "Samajh gayi! \"$userMessage\" ke baare mein baat kar rahe ho na?$memoryHint$contextTail Bolo, ispar koi offline command chalana hai ya bas hum dono baat karein?",
                        "Haan, dhyan se sun rahi hoon!$memoryHint Agar koi app kholna ho, saved gaana chalana ho, ya security scan karni ho toh seedha bol do.",
                        "Interesting baat hai! Main bina internet ke yahin tumhare saath hoon, aur jab bhi tum bologe main turant madad karungi.$contextTail"
                    )
                )
            }
        }

        return AiReply(
            text = reply,
            mood = mood,
            brainTier = BrainTier.ON_DEVICE_OFFLINE,
            isPlaceholderCloudNotice = false
        )
    }
}
