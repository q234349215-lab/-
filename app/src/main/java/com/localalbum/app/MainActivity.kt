package com.localalbum.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity() {

    private lateinit var recycler: RecyclerView
    private lateinit var emptyView: View
    private lateinit var emptyMessage: TextView
    private lateinit var adapter: PhotoAdapter

    private val photos = mutableListOf<PhotoItem>()
    private val selected = mutableSetOf<Long>()
    private var selectionMode = false

    private val pickImages = registerForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isEmpty()) {
            showEmpty("没有选择图片。可以继续点“选择照片”。")
            return@registerForActivityResult
        }
        val added = uris.mapIndexed { index, uri ->
            PhotoItem(
                id = uri.toString().hashCode().toLong() + index.toLong(),
                uri = uri,
                dateAdded = System.currentTimeMillis() / 1000,
                displayName = uri.lastPathSegment ?: "photo_${index + 1}.jpg"
            )
        }
        photos.clear()
        photos.addAll(added)
        selected.clear()
        selectionMode = false
        render()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_manual_album)

        recycler = findViewById(R.id.recyclerPhotos)
        emptyView = findViewById(R.id.emptyView)
        emptyMessage = findViewById(R.id.tvEmptyMessage)

        recycler.layoutManager = GridLayoutManager(this, 3)
        recycler.setHasFixedSize(true)

        adapter = PhotoAdapter(
            photos,
            selected,
            selectionMode,
            onClick = { item, position -> openViewer(position) },
            onLongClick = { }
        )
        recycler.adapter = adapter

        findViewById<View>(R.id.btnPick).setOnClickListener {
            pickImages.launch("image/*")
        }
        findViewById<View>(R.id.btnSelect).setOnClickListener {
            selectionMode = !selectionMode
            adapter.setSelectionMode(selectionMode)
            updateSelectionUi()
        }
        findViewById<View>(R.id.btnShare).setOnClickListener { shareSelected() }
        findViewById<View>(R.id.btnDelete).setOnClickListener { removeSelected() }

        showEmpty("点“选择照片”，从系统选择器中多选图片。\n\n已验证：系统选择器返回的图片可以正常解码显示。")
    }

    override fun onResume() {
        super.onResume()
        if (photos.isNotEmpty()) render()
    }

    private fun render() {
        emptyView.visibility = if (photos.isEmpty()) View.VISIBLE else View.GONE
        recycler.visibility = if (photos.isEmpty()) View.GONE else View.VISIBLE
        adapter.notifyDataSetChanged()
        updateSelectionUi()
    }

    private fun showEmpty(text: String) {
        emptyMessage.text = text
        emptyView.visibility = View.VISIBLE
        recycler.visibility = View.GONE
    }

    private fun updateSelectionUi() {
        val count = selected.size
        findViewById<View>(R.id.selectionBar).visibility =
            if (selectionMode) View.VISIBLE else View.GONE
        findViewById<View>(R.id.bottomBar).visibility =
            if (selectionMode) View.GONE else View.VISIBLE
        findViewById<TextView>(R.id.btnSelect).text =
            if (selectionMode) "完成" else "选择"
        findViewById<TextView>(R.id.tvTitle).text =
            if (selectionMode && count > 0) "已选择 $count 项" else "照片"
    }

    private fun openViewer(position: Int) {
        val intent = Intent(this, PhotoViewerActivity::class.java)
        intent.putStringArrayListExtra(
            PhotoViewerActivity.EXTRA_URIS,
            ArrayList(photos.map { it.uri.toString() })
        )
        intent.putExtra(PhotoViewerActivity.EXTRA_POSITION, position)
        startActivity(intent)
    }

    private fun shareSelected() {
        val items = photos.filter { selected.contains(it.id) }
        if (items.isEmpty()) return
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "image/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(items.map { it.uri }))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "分享"))
    }

    private fun removeSelected() {
        val count = selected.size
        if (count == 0) return
        photos.removeAll { selected.contains(it.id) }
        selected.clear()
        selectionMode = false
        render()
    }
}
