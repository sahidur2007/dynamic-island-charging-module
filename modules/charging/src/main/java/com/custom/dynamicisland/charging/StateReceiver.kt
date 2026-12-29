package com.custom.dynamicisland.charging

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ajit.dynamicisland.sdk.IslandContract

/** Notified when the user switches this module on or off in Dynamic Island -> Modules. */
class StateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != IslandContract.ACTION_MODULE_STATE) return
        val enabled = intent.getBooleanExtra(IslandContract.EXTRA_ENABLED, true)
        Prefs.setEnabled(context, enabled)
        ChargingModule.instance?.onModuleStateChanged(enabled)
    }
}
