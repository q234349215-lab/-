package com.localalbum.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.viewpager2.widget.ViewPager2
import coil.load

class PhotoViewerActivity : AppCompatActivity() {

    private lateinit var viewPager: ViewPager2
    private lateinit var tvIndex: TextView
    private lateinit var btnFavorite: TextView
    private val uris = mutableListOf<Uri>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_viewer)

        val raw = intent.getStringArrayListExtra(EXTRA_URIS).orEmpty()
        uris.addAll(raw.mapNotNull { runCatching { Uri.parse(it) }.getOrNull() })
        val start = intent.getIntExtra(EXTRA_POSITION, 0).coerceIn(0, (uris.size - 1).coerceAtLeast(0))

        viewPager = findViewById(R.id.viewPager)
        tvIndex = findViewById(R.id.tvIndex)
        btnFavorite = findViewById(R.id.btnFavorite)

        viewPager.adapter = ViewerAdapter(uris)
        viewPager.setCurrentItem(start, false)
        updateIndex(start)

        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) = updateIndex(position)
        })

        findViewById<TextView>(R.id.btnClose).setOnClickListener { finish() }
        findViewById<TextView>(R.id.btnShare).setOnClickListener { shareCurrent() }
        btnFavorite.setOnClickListener {
            btnFavorite.text = if (btnFavorite.text == getString(R.string.favorite)) {
                getString(R.string.unfavorite)
            } else {
                getString(R.string.favorite)
            }
        }
        findViewById<TextView>(R.id.btnDelete).setOnClickListener { deleteCurrent() }
    }

    private fun updateIndex(position: Int) {
        tvIndex.text = if (uris.size > 1) "${position + 1} / ${uris.size}" else ""
    }

    private fun shareCurrent() {
        if (uris.isEmpty()) return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/*"
            putExtra(Intent.EXTRA_STREAM, uris[viewPager.currentItem])
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, getString(R.string.share)))
    }

    private fun deleteCurrent() {
        if (uris.isEmpty()) return
        val uri = uris[viewPager.currentItem]
        try {
            contentResolver.delete(uri, null, null)
        } catch (_: Exception) {
        }
        finish()
    }

    private class ViewerAdapter(private val items: List<Uri>) :
        androidx.recyclerview.widget.RecyclerView.Adapter<ViewerAdapter.VH>() {

        class VH(val image: ImageView) : androidx.recyclerview.widget.RecyclerView.ViewHolder(image)

        override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): VH {
            val image = ImageView(parent.context).apply {
                layoutParams = android.view.ViewGroup.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT
                )
                scaleType = ImageView.ScaleType.FIT_CENTER
                setBackgroundColor(android.graphics.Color.BLACK)
            }
            return VH(image)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            holder.image.load(items[position]) {
                crossfade(true)
            }
        }

        override fun getItemCount(): Int = items.size
    }

    companion object {
        const val EXTRA_URIS = "uris"
        const val EXTRA_POSITION = "position"
    }
}
