package pt.galinheiro

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.webkit.JavascriptInterface
import android.webkit.JsResult
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.webkit.WebViewAssetLoader

class MainActivity : ComponentActivity() {
    private lateinit var web: WebView
    private val atualizador = Atualizador(this)
    private var chooser: ValueCallback<Array<Uri>>? = null

    private val pick = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        chooser?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(r.resultCode, r.data))
        chooser = null
    }
    private val perm = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    inner class Bridge {
        @JavascriptInterface
        fun atualizar() { atualizador.procurar(true) }

        @JavascriptInterface
        fun agendar(json: String) { Agenda.apply(applicationContext, json) }

        @JavascriptInterface
        fun partilharImagens(json: String, texto: String) {
            runOnUiThread {
                try {
                    val arr = org.json.JSONArray(json)
                    val dir = java.io.File(cacheDir, "pdf").apply { mkdirs() }
                    val uris = ArrayList<android.net.Uri>()
                    for (n in 0 until arr.length()) {
                        val o = arr.getJSONObject(n)
                        val f = java.io.File(dir, o.getString("n").replace(Regex("[^A-Za-z0-9._-]"), "_"))
                        f.writeBytes(android.util.Base64.decode(o.getString("b"), android.util.Base64.DEFAULT))
                        uris.add(androidx.core.content.FileProvider.getUriForFile(this@MainActivity, "$packageName.fp", f))
                    }
                    val i = if (uris.isEmpty()) {
                        Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto)
                    } else {
                        Intent(Intent.ACTION_SEND_MULTIPLE).setType("image/jpeg")
                            .putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                            .putExtra(Intent.EXTRA_TEXT, texto)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).also {
                                val cd = android.content.ClipData.newRawUri("fotos", uris[0])
                                for (n in 1 until uris.size) cd.addItem(android.content.ClipData.Item(uris[n]))
                                it.clipData = cd
                            }
                    }
                    startActivity(Intent.createChooser(i, "Partilhar aves para venda"))
                } catch (e: Exception) {
                    android.widget.Toast.makeText(this@MainActivity, "Não foi possível preparar a publicação", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }

        @JavascriptInterface
        fun guardarImagens(json: String) {
            runOnUiThread {
                try {
                    val arr = org.json.JSONArray(json)
                    var n = 0
                    for (k in 0 until arr.length()) {
                        val o = arr.getJSONObject(k)
                        val bytes = android.util.Base64.decode(o.getString("b"), android.util.Base64.DEFAULT)
                        if (Build.VERSION.SDK_INT >= 29) {
                            val v = android.content.ContentValues().apply {
                                put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, o.getString("n"))
                                put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                                put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/LuzOvos")
                            }
                            val uri = contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v)!!
                            contentResolver.openOutputStream(uri)!!.use { it.write(bytes) }
                            n++
                        }
                    }
                    if (n > 0) android.widget.Toast.makeText(this@MainActivity, "$n imagem(ns) guardada(s) na galeria (Pictures/LuzOvos)", android.widget.Toast.LENGTH_LONG).show()
                    else android.widget.Toast.makeText(this@MainActivity, "Neste Android usa o botão Partilhar para guardar as imagens", android.widget.Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    android.widget.Toast.makeText(this@MainActivity, "Não foi possível guardar as imagens", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }

        @JavascriptInterface
        fun tela(cheia: Boolean) {
            runOnUiThread {
                val ctl = WindowInsetsControllerCompat(window, window.decorView)
                if (cheia) {
                    ctl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    ctl.hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    ctl.show(WindowInsetsCompat.Type.systemBars())
                }
            }
        }

        @JavascriptInterface
        fun guardarImagem(b64: String, nome: String) {
            runOnUiThread {
                try {
                    val bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                    if (Build.VERSION.SDK_INT >= 29) {
                        val v = android.content.ContentValues().apply {
                            put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, nome)
                            put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                            put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/LuzOvos")
                        }
                        val uri = contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v)!!
                        contentResolver.openOutputStream(uri)!!.use { it.write(bytes) }
                        android.widget.Toast.makeText(this@MainActivity, "Foto guardada na galeria (Pictures/LuzOvos)", android.widget.Toast.LENGTH_LONG).show()
                    } else {
                        partilharBytes(bytes, nome)
                    }
                } catch (e: Exception) {
                    android.widget.Toast.makeText(this@MainActivity, "Não foi possível guardar a foto", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }

        @JavascriptInterface
        fun partilharImagem(b64: String, nome: String) {
            runOnUiThread {
                try { partilharBytes(android.util.Base64.decode(b64, android.util.Base64.DEFAULT), nome) }
                catch (e: Exception) { android.widget.Toast.makeText(this@MainActivity, "Não foi possível partilhar a foto", android.widget.Toast.LENGTH_LONG).show() }
            }
        }

        @JavascriptInterface
        fun enviarZip(b64: String, nome: String, para: String, assunto: String, corpo: String) {
            runOnUiThread {
                try {
                    val dir = java.io.File(cacheDir, "pdf").apply { mkdirs() }
                    val f = java.io.File(dir, nome.replace(Regex("[^A-Za-z0-9._-]"), "_"))
                    f.writeBytes(android.util.Base64.decode(b64, android.util.Base64.DEFAULT))
                    val uri = androidx.core.content.FileProvider.getUriForFile(this@MainActivity, "$packageName.fp", f)
                    val i = Intent(Intent.ACTION_SEND).setType("application/zip")
                        .putExtra(Intent.EXTRA_EMAIL, arrayOf(para))
                        .putExtra(Intent.EXTRA_SUBJECT, assunto)
                        .putExtra(Intent.EXTRA_TEXT, corpo)
                        .putExtra(Intent.EXTRA_STREAM, uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    startActivity(Intent.createChooser(i, "Enviar arquivo por e-mail"))
                } catch (e: Exception) {
                    android.widget.Toast.makeText(this@MainActivity, "Não foi possível preparar o e-mail", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }

        @JavascriptInterface
        fun partilharPdf(b64: String, nome: String) {
            runOnUiThread {
                try {
                    val dir = java.io.File(cacheDir, "pdf").apply { mkdirs() }
                    val f = java.io.File(dir, nome.replace(Regex("[^A-Za-z0-9._-]"), "_"))
                    f.writeBytes(android.util.Base64.decode(b64, android.util.Base64.DEFAULT))
                    val uri = androidx.core.content.FileProvider.getUriForFile(this@MainActivity, "$packageName.fp", f)
                    val i = Intent(Intent.ACTION_SEND).setType("application/pdf")
                        .putExtra(Intent.EXTRA_STREAM, uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    startActivity(Intent.createChooser(i, "Partilhar lista"))
                } catch (e: Exception) {
                    android.widget.Toast.makeText(this@MainActivity, "Não foi possível criar o PDF", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun partilharBytes(bytes: ByteArray, nome: String) {
        val dir = java.io.File(cacheDir, "pdf").apply { mkdirs() }
        val f = java.io.File(dir, nome.replace(Regex("[^A-Za-z0-9._-]"), "_"))
        f.writeBytes(bytes)
        val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.fp", f)
        val i = Intent(Intent.ACTION_SEND).setType("image/jpeg")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(i, "Partilhar foto"))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) perm.launch(Manifest.permission.POST_NOTIFICATIONS)
        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this)).build()
        web = WebView(this)
        setContentView(web)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                loader.shouldInterceptRequest(request.url)
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val u = request.url
                if (u.host == "appassets.androidplatform.net") return false
                val host = u.host ?: ""
                val pkgs = when {
                    host == "m.me" -> listOf("com.facebook.orca")
                    host.endsWith("facebook.com") || host == "fb.com" || host == "fb.me" -> listOf("com.facebook.katana")
                    else -> emptyList()
                }
                var ok = false
                for (p in pkgs) {
                    try { startActivity(Intent(Intent.ACTION_VIEW, u).setPackage(p)); ok = true; break } catch (e: Exception) { }
                }
                if (!ok) { try { startActivity(Intent(Intent.ACTION_VIEW, u)) } catch (e: Exception) { } }
                return true
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onJsAlert(v: WebView, url: String, message: String, result: JsResult): Boolean {
                android.app.AlertDialog.Builder(this@MainActivity).setMessage(message)
                    .setPositiveButton("OK") { _, _ -> result.confirm() }
                    .setOnCancelListener { result.cancel() }.show()
                return true
            }
            override fun onShowFileChooser(w: WebView, cb: ValueCallback<Array<Uri>>, p: FileChooserParams): Boolean {
                chooser?.onReceiveValue(null)
                chooser = cb
                pick.launch(p.createIntent())
                return true
            }
        }
        web.addJavascriptInterface(Bridge(), "Android")
        onBackPressedDispatcher.addCallback(this, object : androidx.activity.OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (web.canGoBack()) web.goBack() else { isEnabled = false; onBackPressedDispatcher.onBackPressed() }
            }
        })
        web.loadUrl("https://appassets.androidplatform.net/assets/galinheiro.html")
        atualizador.procurar(false)
    }

    override fun onResume() {
        super.onResume()
        atualizador.retomar()
    }
}
