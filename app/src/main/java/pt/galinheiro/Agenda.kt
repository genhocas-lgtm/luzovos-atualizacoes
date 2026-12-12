package pt.galinheiro

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import org.json.JSONArray

object Agenda {
    private fun prefs(c: Context) = c.getSharedPreferences("agenda", Context.MODE_PRIVATE)

    fun apply(c: Context, json: String) {
        val p = prefs(c)
        cancel(c, p.getString("json", "[]") ?: "[]")
        p.edit().putString("json", json).apply()
        schedule(c, json)
    }

    fun reschedule(c: Context) = schedule(c, prefs(c).getString("json", "[]") ?: "[]")

    private fun pi(c: Context, id: Int, t: String, x: String): PendingIntent {
        val i = Intent(c, AlarmReceiver::class.java).putExtra("t", t).putExtra("x", x).putExtra("id", id)
        return PendingIntent.getBroadcast(c, id, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun schedule(c: Context, json: String) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val a = JSONArray(json)
        val now = System.currentTimeMillis()
        for (k in 0 until a.length()) {
            val o = a.getJSONObject(k)
            val ts = o.getLong("ts")
            if (ts > now) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ts, pi(c, o.getInt("id"), o.getString("t"), o.getString("x")))
        }
    }

    private fun cancel(c: Context, json: String) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val a = JSONArray(json)
        for (k in 0 until a.length()) am.cancel(pi(c, a.getJSONObject(k).getInt("id"), "", ""))
    }
}
