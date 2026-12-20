package io.github.kamrul3288.networkinspector.ui

import android.annotation.SuppressLint
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.TextView
import io.github.kamrul3288.networkinspector.R
import io.github.kamrul3288.networkinspector.capture.Formatting
import io.github.kamrul3288.networkinspector.data.TransactionSummary
import io.github.kamrul3288.networkinspector.format.TransactionText

internal class TransactionAdapter : BaseAdapter() {

    private var items: List<TransactionSummary> = emptyList()

    fun submit(newItems: List<TransactionSummary>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun getCount(): Int = items.size
    override fun getItem(position: Int): TransactionSummary = items[position]
    override fun getItemId(position: Int): Long = items[position].id
    override fun hasStableIds(): Boolean = true

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView ?: LayoutInflater.from(parent.context).inflate(R.layout.ni_item_transaction, parent, false)
        val holder = view.tag as? Holder ?: Holder(view).also { view.tag = it }
        holder.bind(getItem(position))
        return view
    }

    private class Holder(view: View) {
        private val status: TextView = view.findViewById(R.id.ni_status)
        private val title: TextView = view.findViewById(R.id.ni_title_line)
        private val meta: TextView = view.findViewById(R.id.ni_meta)
        private val screen: TextView = view.findViewById(R.id.ni_screen)
        private val badge = GradientDrawable().apply {
            cornerRadius = 4 * view.resources.displayMetrics.density
        }

        init {
            status.background = badge
        }

        @SuppressLint("SetTextI18n") // method, path, sizes: technical text, not translatable
        fun bind(item: TransactionSummary) {
            status.text = StatusStyle.label(item.responseCode, item.error)
            badge.setColor(status.context.getColor(StatusStyle.color(item.responseCode, item.error)))
            title.text = "${item.method} ${item.path}"
            val retried = item.priorResponseCode?.let { " · after $it" }.orEmpty()
            meta.text = listOfNotNull(
                TransactionText.time(item.requestTime),
                Formatting.duration(item.durationMs),
                item.responseBodySize?.let { Formatting.bytes(it) },
                item.host,
            ).joinToString(" · ") + retried
            screen.text = item.screen.orEmpty()
            screen.visibility = if (item.screen == null) View.GONE else View.VISIBLE
        }
    }
}
