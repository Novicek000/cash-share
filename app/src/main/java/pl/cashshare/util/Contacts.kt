package pl.cashshare.util

import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class PickedContact(val name: String, val phone: String?, val avatarPath: String?)

object Contacts {
    /** Reads a contact picked via ACTION_PICK on Phone.CONTENT_URI and copies its photo into app storage. */
    suspend fun read(context: Context, uri: Uri): PickedContact? = withContext(Dispatchers.IO) {
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
        )
        runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
                if (!c.moveToFirst()) return@use null
                val name = c.getString(0) ?: return@use null
                val phone = c.getString(1)
                val photo = c.getString(2)
                val avatar = photo?.let { copyPhoto(context, Uri.parse(it)) }
                PickedContact(name, phone, avatar)
            }
        }.getOrNull()
    }

    private fun copyPhoto(context: Context, uri: Uri): String? = runCatching {
        val dir = File(context.filesDir, "avatars").apply { mkdirs() }
        val file = File(dir, "${UUID.randomUUID()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { input.copyTo(it) }
        } ?: return null
        file.absolutePath
    }.getOrNull()
}
