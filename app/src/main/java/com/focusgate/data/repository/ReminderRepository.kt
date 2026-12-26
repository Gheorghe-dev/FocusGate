package com.focusgate.data.repository

import com.focusgate.data.local.db.dao.ReminderMessageDao
import com.focusgate.data.local.db.entity.ReminderMessageEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Manages the mindful reminder messages (built-in and user created). */
@Singleton
class ReminderRepository @Inject constructor(
    private val reminderMessageDao: ReminderMessageDao,
) {

    val messages: Flow<List<ReminderMessageEntity>> = reminderMessageDao.observeAll()

    fun messagesForPackage(packageName: String): Flow<List<ReminderMessageEntity>> =
        reminderMessageDao.observeForPackage(packageName)

    /** All enabled messages that apply to [packageName] (general + app specific). */
    suspend fun enabledMessagesFor(packageName: String?): List<ReminderMessageEntity> =
        reminderMessageDao.getEnabledFor(packageName)

    suspend fun addMessage(text: String, packageName: String? = null, category: String = "CUSTOM") {
        reminderMessageDao.insert(
            ReminderMessageEntity(
                text = text,
                packageName = packageName,
                custom = true,
                category = category,
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun updateMessage(message: ReminderMessageEntity) = reminderMessageDao.update(message)

    suspend fun setEnabled(message: ReminderMessageEntity, enabled: Boolean) =
        reminderMessageDao.update(message.copy(enabled = enabled))

    suspend fun deleteMessage(message: ReminderMessageEntity) = reminderMessageDao.delete(message)

    suspend fun markShown(message: ReminderMessageEntity) =
        reminderMessageDao.markShown(message.id, System.currentTimeMillis())

    /** Inserts the built-in messages the first time the app runs. */
    suspend fun ensureDefaults() {
        if (reminderMessageDao.count() > 0) return
        reminderMessageDao.insertAll(DefaultReminderMessages.BUILT_IN)
    }

    fun observeAll(): Flow<List<ReminderMessageEntity>> = reminderMessageDao.observeAll().map { it }
}

/**
 * The built-in mindful messages.
 *
 * They are inserted into the database on first run so that the user can edit, disable or
 * delete them exactly like their own messages.
 */
object DefaultReminderMessages {

    val BUILT_IN: List<ReminderMessageEntity> = listOf(
        "You opened the app. Was that on purpose?",
        "Take three slow breaths before the next scroll.",
        "What would you rather be doing right now?",
        "Your attention is worth more than one more video.",
        "Stand up, look at something far away for 20 seconds.",
        "A break is not a reward for finishing - it is maintenance.",
        "You are allowed to close this app. Nothing is lost.",
        "Notice what you were looking for. Was it there?",
        "One more swipe is easy. Stopping is harder. Choose the harder one.",
        "Put the phone down and pick up your intention.",
        "How long do you want to remember this moment?",
        "You already decided what matters today. Let this one go.",
        "The feed will still be there in ten minutes.",
        "Do you want to feel something, or just fill the time?",
        "Rest is productive. Your brain is rebuilding right now.",
    ).mapIndexed { index, text ->
        ReminderMessageEntity(
            text = text,
            enabled = true,
            packageName = null,
            custom = false,
            category = "MINDFUL",
            createdAt = 0L,
            lastShownAt = 0L,
            timesShown = 0,
        ).copy(id = (index + 1).toLong())
    }
}
