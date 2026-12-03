package app.rohy

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Delete intent of the sync notification: the user swiped it away. */
class NotificationHiddenReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        SyncService.notificationHidden()
    }
}
