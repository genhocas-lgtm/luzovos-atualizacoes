package pt.galinheiro

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Procura a ultima "release" no repositorio publico e instala o APK. */
class Atualizador(private val act: ComponentActivity) {
    private val repo = "luzovos-atualizacoes"
    private var porInstalar: File? = null
    private var ocupado = false

    private fun aviso(t: String) = act.runOnUiThread { Toast.makeText(act, t, Toast.LENGTH_LONG).show() }

    private fun abrir(u: String): HttpURLConnection {
        val c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 15000
        c.readTimeout = 30000
        c.setRequestProperty("User-Agent", "LuzOvos")
        return c
    }

    private fun versaoActual(): String =
        act.packageManager.getPackageInfo(act.packageName, 0).versionName ?: "0"

    private fun maisRecente(nova: String, atual: String): Boolean {
        val a = nova.split(".").map { it.toIntOrNull() ?: 0 }
        val b = atual.split(".").map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    fun procurar(manual: Boolean) {
        if (BuildConfig.DONO.isEmpty()) {
            if (manual) aviso("Atualizações não configuradas (compilar no GitHub)")
            return
        }
        Thread {
            try {
                val c = abrir("https://api.github.com/repos/${BuildConfig.DONO}/$repo/releases/latest")
                val j = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
                val nova = j.getString("tag_name").trim().removePrefix("v").removePrefix("V")
                val assets = j.getJSONArray("assets")
                var apk = ""
                for (i in 0 until assets.length()) {
                    val o = assets.getJSONObject(i)
                    if (o.getString("name").endsWith(".apk")) apk = o.getString("browser_download_url")
                }
                if (apk.isNotEmpty() && maisRecente(nova, versaoActual())) perguntar(nova, apk)
                else if (manual) aviso("Já tem a versão mais recente (${versaoActual()})")
            } catch (e: Exception) {
                if (manual) aviso("Não foi possível procurar atualizações")
            }
        }.start()
    }

    private fun perguntar(nova: String, apk: String) = act.runOnUiThread {
        if (!act.isFinishing) AlertDialog.Builder(act)
            .setMessage("Há uma versão nova do Luz Ovos ($nova). Atualizar agora?")
            .setPositiveButton("Atualizar") { _, _ -> descarregar(apk) }
            .setNegativeButton("Mais tarde", null)
            .show()
    }

    private fun descarregar(apk: String) {
        if (ocupado) return
        ocupado = true
        aviso("A descarregar a atualização...")
        Thread {
            try {
                val dir = File(act.cacheDir, "upd").apply { mkdirs() }
                val f = File(dir, "LuzOvos.apk")
                abrir(apk).inputStream.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
                act.runOnUiThread { instalar(f) }
            } catch (e: Exception) {
                aviso("Não foi possível descarregar a atualização")
            } finally {
                ocupado = false
            }
        }.start()
    }

    private fun instalar(f: File) {
        try {
            if (!act.packageManager.canRequestPackageInstalls()) {
                porInstalar = f
                aviso("Autorize o Luz Ovos a instalar apps e volte atrás")
                act.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${act.packageName}")))
                return
            }
            val uri = FileProvider.getUriForFile(act, "${act.packageName}.fp", f)
            act.startActivity(Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (e: Exception) {
            aviso("Não foi possível abrir o instalador")
        }
    }

    /** Chamado ao voltar das definicoes, depois de dar a autorizacao. */
    fun retomar() {
        val f = porInstalar ?: return
        if (act.packageManager.canRequestPackageInstalls()) {
            porInstalar = null
            instalar(f)
        }
    }
}
