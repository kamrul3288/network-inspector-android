package io.github.kamrul3288.networkinspector.ui

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.ListView
import android.widget.SearchView
import android.widget.TextView
import android.widget.Toolbar
import io.github.kamrul3288.networkinspector.NetworkInspector
import io.github.kamrul3288.networkinspector.R
import io.github.kamrul3288.networkinspector.data.TransactionSummary

internal class TransactionListActivity : Activity() {

    private val store by lazy { NetworkInspector.store(this) }
    private val adapter = TransactionAdapter()
    private lateinit var toolbar: Toolbar
    private lateinit var empty: TextView

    private var all: List<TransactionSummary> = emptyList()
    private var query = ""
    private var failedOnly = false
    private var reloadPending = false

    private val onStoreChanged: () -> Unit = {
        // Coalesce bursts of writes into one reload.
        Async.main.post {
            if (!reloadPending) {
                reloadPending = true
                Async.main.postDelayed({ reloadPending = false; reload() }, RELOAD_DELAY_MS)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.ni_activity_list)
        findViewById<View>(R.id.ni_root).padForSystemBars()
        toolbar = findViewById(R.id.ni_toolbar)
        setActionBar(toolbar)
        empty = findViewById(R.id.ni_empty)
        failedOnly = savedInstanceState?.getBoolean(STATE_FAILED_ONLY) ?: false

        findViewById<ListView>(R.id.ni_list).apply {
            adapter = this@TransactionListActivity.adapter
            setOnItemClickListener { _, _, _, id -> startActivity(TransactionDetailActivity.intent(context, id)) }
        }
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

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_FAILED_ONLY, failedOnly)
    }

    private fun reload() {
        Async.load({ store.summaries() }) { summaries ->
            if (isFinishing || isDestroyed) return@load
            all = summaries
            render()
        }
    }

    private fun render() {
        val q = query.trim()
        val shown = all.filter { s ->
            (!failedOnly || s.isFailed) && (
                q.isEmpty() || s.path.contains(q, ignoreCase = true) || s.host.contains(q, ignoreCase = true) ||
                    s.method.equals(q, ignoreCase = true) || s.responseCode?.toString() == q ||
                    s.screen?.contains(q, ignoreCase = true) == true
                )
        }
        adapter.submit(shown)
        toolbar.subtitle = resources.getQuantityString(R.plurals.ni_calls_summary, all.size, all.size, all.count { it.isFailed })
        empty.visibility = if (shown.isEmpty()) View.VISIBLE else View.GONE
        empty.setText(if (all.isEmpty()) R.string.ni_empty else R.string.ni_empty_filtered)
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.ni_list, menu)
        menu.findItem(R.id.ni_action_failed_only).isChecked = failedOnly
        (menu.findItem(R.id.ni_action_search).actionView as SearchView).apply {
            queryHint = getString(R.string.ni_search_hint)
            setOnQueryTextListener(object : SearchView.OnQueryTextListener {
                override fun onQueryTextSubmit(text: String): Boolean = true
                override fun onQueryTextChange(text: String): Boolean {
                    this@TransactionListActivity.query = text
                    render()
                    return true
                }
            })
        }
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.ni_action_failed_only -> {
            item.isChecked = !item.isChecked
            failedOnly = item.isChecked
            render()
            true
        }
        R.id.ni_action_clear -> {
            AlertDialog.Builder(this)
                .setMessage(R.string.ni_clear_confirm)
                .setPositiveButton(R.string.ni_clear) { _, _ -> Async.run { store.clear() } }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
            true
        }
        else -> super.onOptionsItemSelected(item)
    }

    private companion object {
        const val STATE_FAILED_ONLY = "failed_only"
        const val RELOAD_DELAY_MS = 250L
    }
}
