package com.gastos.nubank

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.UUID

/** Receives every notification on the phone and keeps only Nubank's. */
class NubankListener : NotificationListenerService() {

    override fun onListenerConnected() {
        // Pick up Nubank notifications that are still in the shade.
        try {
            activeNotifications?.forEach { handle(it) }
        } catch (_: Exception) {
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = handle(sbn)

    private fun handle(sbn: StatusBarNotification) {
        if (sbn.packageName !in NUBANK_PACKAGES) return
        val n = sbn.notification ?: return
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val extras = n.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()

        val parsed = NubankParser.parse(title, text) ?: return
        val time = if (n.`when` > 0) n.`when` else sbn.postTime
        val raw = listOfNotNull(title, text).joinToString("\n")
        // Same notification text at the same time = same entry (Nubank sometimes reposts).
        val id = UUID.nameUUIDFromBytes("$time|$raw".toByteArray()).toString()

        Store.add(
            this,
            Gasto(
                id = id,
                time = time,
                amountCents = parsed.amountCents,
                kind = parsed.kind,
                description = parsed.description,
                raw = raw,
                counted = parsed.kind != NubankParser.Kind.IGNORADO,
            ),
        )
    }

    companion object {
        val NUBANK_PACKAGES = setOf("com.nu.production")
    }
}
