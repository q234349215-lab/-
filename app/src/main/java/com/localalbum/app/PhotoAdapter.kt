package com.localalbum.app

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import coil.load

class PhotoAdapter(
    private val items: List<PhotoItem>,
    private val selected: MutableSet<Long>,
    private var selectionMode: Boolean,
    private val onClick: (PhotoItem, Int) -> Unit,
    private val onLongClick: (PhotoItem) -> Unit
) : RecyclerView.Adapter<PhotoAdapter.PhotoViewHolder>() {

    class PhotoViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val image: ImageView = view.findViewById(R.id.imgPhoto)
        val overlay: View = view.findViewById(R.id.selectOverlay)
        val check: ImageView = view.findViewById(R.id.imgCheck)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PhotoViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_photo, parent, false)
        return PhotoViewHolder(view)
    }

    override fun onBindViewHolder(holder: PhotoViewHolder, position: Int) {
        val item = items[position]
        holder.image.load(item.uri) {
            crossfade(true)
            placeholder(R.drawable.ic_photos)
            error(R.drawable.ic_photos)
            allowRgb565(true)
        }

        val isSelected = selected.contains(item.id)
        holder.overlay.visibility = if (selectionMode && isSelected) View.VISIBLE else View.GONE
        holder.check.visibility = if (selectionMode) View.VISIBLE else View.GONE
        holder.check.setImageResource(
            if (isSelected) R.drawable.ic_check_circle else R.drawable.ic_circle
        )

        holder.itemView.setOnClickListener {
            if (selectionMode) {
                toggle(item.id)
                notifyItemChanged(position)
                onSelectionChanged()
            } else {
                onClick(item, position)
            }
        }
        holder.itemView.setOnLongClickListener {
            if (!selectionMode) {
                selectionMode = true
                selected.add(item.id)
                notifyDataSetChanged()
                onSelectionChanged()
            }
            onLongClick(item)
            true
        }
    }

    override fun getItemCount(): Int = items.size

    fun toggle(id: Long) {
        if (!selected.add(id)) selected.remove(id)
    }

    fun setSelectionMode(enabled: Boolean) {
        selectionMode = enabled
        if (!enabled) selected.clear()
        notifyDataSetChanged()
        onSelectionChanged()
    }

    var onSelectionChanged: () -> Unit = {}
}
