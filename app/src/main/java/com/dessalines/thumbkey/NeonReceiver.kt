package com.dessalines.thumbkey

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.dessalines.thumbkey.db.AppDB
import com.dessalines.thumbkey.utils.Neon

// the neon board from the mac, live: the db write goes through Room, so the keyboard redraws as it lands.
//   adb shell am broadcast -a com.bekh.thevoid.keys.NEON -p <package> --es set "reach=70 glow=.6"
//   --es set houseviolet   (a palette)        --ez reset true   (back to DEFAULT_NEON)
//   with no extra it just answers; the result's data is always the neon as it stands now.
// guarded by DUMP in the manifest, which the shell holds and apps don't.
class NeonReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val pending = goAsync()
        Thread {
            try {
                val dao = AppDB.getDatabase(context).appSettingsDao()
                val now = Neon.decode(dao.getSettingsSync()?.neon)
                val next =
                    when {
                        intent.getBooleanExtra("reset", false) -> Neon.DEFAULT
                        intent.hasExtra("set") -> now.with(intent.getStringExtra("set") ?: "")
                        else -> now
                    }
                val text = next.encode()
                if (next != now || intent.getBooleanExtra("reset", false)) dao.updateNeon(text)
                Log.d("neon", text)
                pending.resultData = text
            } catch (e: Exception) {
                Log.e("neon", "neon: $e")
                pending.resultData = "error: $e"
            } finally {
                pending.finish()
            }
        }.start()
    }
}
