package io.github.kamrul3288.networkinspector.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import android.widget.Toolbar
import io.github.kamrul3288.networkinspector.NetworkInspector
import io.github.kamrul3288.networkinspector.R
import io.github.kamrul3288.networkinspector.data.HttpTransaction
import io.github.kamrul3288.networkinspector.format.CurlBuilder
import io.github.kamrul3288.networkinspector.format.Redactor
import io.github.kamrul3288.networkinspector.format.TransactionText
import io.github.kamrul3288.networkinspector.format.ViewerPayload

internal class TransactionDetailActivity : Activity() {

    private val store by lazy { NetworkInspector.store(this) }
    private val template: String by lazy { assets.open(TEMPLATE).bufferedReader().use { it.readText() } }
    private lateinit var toolbar: Toolbar
    private lateinit var web: WebView

    private var transactionId = -1L
    private var shown: HttpTransaction? = null
    private var pageReady = false

    private val onStoreChanged: () -> Unit = { Async.main.post { reload() } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.ni_activity_detail)
        findViewById<View>(R.id.ni_root).padForSystemBars()
        toolbar = findViewById(R.id.ni_toolbar)
        setActionBar(toolbar)
        actionBar?.setDisplayHomeAsUpEnabled(true)
        web = findViewById(R.id.ni_web)
        setUpWebView(web)
        transactionId = intent.getLongExtra(EXTRA_ID, -1L)
    }

    override fun onStart() {
        super.onStart()
        store.addListener(onStoreChanged)
        reload()
    }

    override fun onStop() {
        store.removeListener(onStoreChanged)
        super.onStop()
    }

    override fun onDestroy() {
        web.destroy()
        super.onDestroy()
    }

    private fun reload() {
        Async.load({ store.get(transactionId) }) { transaction ->
            if (isFinishing || isDestroyed || transaction == shown) return@load
            show(transaction)
        }
    }

    private fun show(transaction: HttpTransaction?) {
        val previous = shown
        shown = transaction
        if (transaction == null) {
            toolbar.title = getString(R.string.ni_title)
            toolbar.subtitle = null
            pageReady = false
            val message = getString(R.string.ni_missing)
            web.loadDataWithBaseURL(null, "<p style='font-family:sans-serif;color:#66727F;padding:16px'>$message</p>", "text/html", "utf-8", null)
            return
        }
        toolbar.title = "${transaction.method} ${transaction.path}"
        toolbar.subtitle = TransactionText.status(transaction)
        if (previous != null && pageReady) {
            // Same call, new state: re-render in place, keeping the open tab and scroll position.
            web.evaluateJavascript(ViewerPayload.update(transaction), null)
        } else {
            pageReady = false
            web.loadDataWithBaseURL(null, ViewerPayload.html(template, transaction, "overview"), "text/html", "utf-8", null)
        }
    }

    // A local page: JavaScript renders the tree; no network, no file access, no JS bridge, no navigation.
    @SuppressLint("SetJavaScriptEnabled")
    private fun setUpWebView(webView: WebView) {
        webView.settings.apply {
            javaScriptEnabled = true
            blockNetworkLoads = true
            allowFileAccess = false
            allowContentAccess = false
            builtInZoomControls = true
            displayZoomControls = false
        }
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true
            override fun onPageFinished(view: WebView, url: String?) {
                pageReady = shown != null
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.ni_detail, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        val transaction = shown ?: return super.onOptionsItemSelected(item)
        val redactor = Redactor.from(NetworkInspector.config)
        return when (item.itemId) {
            R.id.ni_action_copy_curl -> copy(CurlBuilder.build(transaction))
            R.id.ni_action_copy_curl_redacted -> copy(CurlBuilder.build(transaction, redactor))
            R.id.ni_action_copy_response -> copy(transaction.responseBody ?: transaction.responseBodyNote.orEmpty())
            R.id.ni_action_share -> share(transaction, redactor)
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun copy(text: String): Boolean {
        val clipboard = getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.ni_title), text))
        // Android 13+ confirms copies itself.
        if (Build.VERSION.SDK_INT < 33) Toast.makeText(this, R.string.ni_copied, Toast.LENGTH_SHORT).show()
        return true
    }

    private fun share(transaction: HttpTransaction, redactor: Redactor): Boolean {
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "${transaction.method} ${transaction.path} — ${TransactionText.status(transaction)}")
            .putExtra(Intent.EXTRA_TEXT, TransactionText.shareReport(transaction, redactor))
        startActivity(Intent.createChooser(send, getString(R.string.ni_share)))
        return true
    }

    companion object {
        private const val EXTRA_ID = "transaction_id"
        private const val TEMPLATE = "network_inspector/viewer.html"

        fun intent(context: Context, id: Long): Intent =
            Intent(context, TransactionDetailActivity::class.java).putExtra(EXTRA_ID, id)
    }
}
