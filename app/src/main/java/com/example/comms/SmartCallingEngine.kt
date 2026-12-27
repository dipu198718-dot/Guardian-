package com.example.comms

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ContactMatch(
    val displayName: String,
    val phoneNumber: String
)

sealed interface CallLookupOutcome {
    data class SingleMatch(val contact: ContactMatch) : CallLookupOutcome
    data class MultipleMatches(val query: String, val matches: List<ContactMatch>) : CallLookupOutcome
    data class DirectNumber(val number: String) : CallLookupOutcome
    data class NotFound(val query: String) : CallLookupOutcome
    data object ContactsPermissionMissing : CallLookupOutcome
}

class SmartCallingEngine(private val context: Context) {

    @Volatile
    var lastIncomingCallerName: String? = null
    @Volatile
    var lastIncomingCallerNumber: String? = null

    fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasCallPhonePermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun lookupContactOrNumber(query: String): CallLookupOutcome = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        val lower = trimmed.lowercase()

        if (lower.contains("last caller") || lower.contains("pichhla caller") || lower.contains("aakhiri call")) {
            val lastNum = lastIncomingCallerNumber
            if (!lastNum.isNullOrBlank()) {
                return@withContext CallLookupOutcome.SingleMatch(
                    ContactMatch(lastIncomingCallerName ?: lastNum, lastNum)
                )
            }
            return@withContext CallLookupOutcome.NotFound("Last caller unavailable in current session")
        }

        val digitsOnly = trimmed.filter { it.isDigit() || it == '+' }
        if (digitsOnly.length >= 6 && trimmed.count { it.isLetter() } == 0) {
            return@withContext CallLookupOutcome.DirectNumber(digitsOnly)
        }

        if (!hasContactsPermission()) {
            return@withContext CallLookupOutcome.ContactsPermissionMissing
        }

        val matches = searchContacts(trimmed)
        return@withContext when {
            matches.isEmpty() -> CallLookupOutcome.NotFound(trimmed)
            matches.size == 1 -> CallLookupOutcome.SingleMatch(matches.first())
            else -> {
                val exact = matches.filter { it.displayName.equals(trimmed, ignoreCase = true) }
                if (exact.size == 1) {
                    CallLookupOutcome.SingleMatch(exact.first())
                } else {
                    CallLookupOutcome.MultipleMatches(trimmed, matches.take(5))
                }
            }
        }
    }

    suspend fun searchContacts(query: String): List<ContactMatch> = withContext(Dispatchers.IO) {
        if (!hasContactsPermission()) return@withContext emptyList()
        val list = mutableListOf<ContactMatch>()
        val seen = HashSet<String>()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?"
        val args = arrayOf("%${query.trim()}%")

        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                args,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val nameCol = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numCol = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameCol)?.trim().orEmpty()
                    val rawNumber = cursor.getString(numCol)?.trim().orEmpty()
                    val normalized = rawNumber.replace(Regex("[\\s()-]"), "")
                    if (name.isNotEmpty() && normalized.isNotEmpty() && seen.add("$name|$normalized")) {
                        list.add(ContactMatch(name, rawNumber))
                    }
                }
            }
        }
        list
    }

    fun resolveNameByNumber(phoneNumber: String): String? {
        if (!hasContactsPermission() || phoneNumber.isBlank()) return null
        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(phoneNumber)
        )
        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    fun placeCall(phoneNumber: String): Pair<Boolean, String> {
        val uri = Uri.parse("tel:${Uri.encode(phoneNumber)}")
        val useDirectCall = hasCallPhonePermission()
        val intent = Intent(
            if (useDirectCall) Intent.ACTION_CALL else Intent.ACTION_DIAL,
            uri
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            if (useDirectCall) {
                true to "Call lagaya ja raha hai ($phoneNumber)."
            } else {
                true to "CALL_PHONE permission nahi hai, isliye Official Dialer khol diya hai ($phoneNumber)."
            }
        }.getOrElse {
            false to "Call start nahi ho paya: ${it.localizedMessage}"
        }
    }
}
