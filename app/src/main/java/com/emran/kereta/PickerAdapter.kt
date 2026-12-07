package com.emran.kereta

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

/** Grid app untuk panel "Tukar app" dan "Semua app". */
class PickerAdapter(private val onPick: (AppEntry) -> Unit) : RecyclerView.Adapter<PickerAdapter.VH>() {

    private var items: List<AppEntry> = emptyList()
    var selected: String? = null
        set(v) { field = v; notifyDataSetChanged() }

    fun submit(list: List<AppEntry>) { items = list; notifyDataSetChanged() }

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val icon: ImageView = v.findViewById(R.id.a_icon)
        val label: TextView = v.findViewById(R.id.a_label)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, position: Int) {
        val app = items[position]
        h.icon.setImageDrawable(app.icon)
        h.label.text = app.label
        h.itemView.isActivated = app.packageName == selected
        h.itemView.contentDescription = app.label
        h.itemView.setOnClickListener { onPick(app) }
    }
}
