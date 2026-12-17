package com.localalbum.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var recycler: RecyclerView
    private lateinit var emptyView: View
    private lateinit var emptyMessage: TextView
    private lateinit var btnRetry: TextView
    private lateinit var topTitle: TextView
    private lateinit var btnSelect: TextView
    private lateinit var bottomBar: View
    private lateinit var selectionBar: View
    private lateinit var btnShare: TextView
    private lateinit var btnFavorite: TextView
    private lateinit var btnDelete: TextView

    private val photos = mutableListOf<PhotoItem>()
    private val selected = mutableSetOf<Long>()
    private var selectionMode = false
    private var adapter: PhotoAdapter? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result.values.any { it }
        if (granted) loadPhotos() else showPermissionDialog()
    }

    private val folderLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            PhotoRepository.saveFolder(this, uri)
            loadPhotos()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        recycler = findViewById(R.id.recyclerPhotos)
        emptyView = findViewById(R.id.emptyView)
        emptyMessage = findViewById(R.id.tvEmptyMessage)
        btnRetry = findViewById(R.id.btnRetry)
        topTitle = findViewById(R.id.tvTitle)
        btnSelect = findViewById(R.id.btnSelect)
        bottomBar = findViewById(R.id.bottomBar)
        selectionBar = findViewById(R.id.selectionBar)
        btnShare = findViewById(R.id.btnShare)
        btnFavorite = findViewById(R.id.btnFavorite)
        btnDelete = findViewById(R.id.btnDelete)

        recycler.layoutManager = GridLayoutManager(this, 3)
        recycler.setHasFixedSize(true)

        btnSelect.setOnClickListener {
            selectionMode = !selectionMode
            adapter?.setSelectionMode(selectionMode)
            updateSelectionUi()
        }

        btnShare.setOnClickListener { shareSelected() }
        btnFavorite.setOnClickListener { toggleFavoriteSelected() }
        btnDelete.setOnClickListener { confirmDeleteSelected() }

        findViewById<View>(R.id.tabAlbums).setOnClickListener {
            showPlaceholder("相簿功能正在完善")
        }
        findViewById<View>(R.id.tabSearch).setOnClickListener {
            showPlaceholder("搜索功能正在完善")
        }

        btnRetry.setOnClickListener {
            if (hasImagePermission()) loadPhotos() else requestPermission()
        }
        findViewById<View>(R.id.btnChooseFolder).setOnClickListener {
            folderLauncher.launch(null)
        }

        showDiagnostic("正在启动：${packageName}\nSDK=${Build.VERSION.SDK_INT}\n权限=${permissionStatus()}")
        if (hasImagePermission()) loadPhotos() else requestPermission()
    }

    override fun onResume() {
        super.onResume()
        if (hasImagePermission()) loadPhotos()
    }

    private fun hasImagePermission(): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun requestPermission() {
        val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        permissionLauncher.launch(permissions)
    }

    private fun showPermissionDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.permission_required)
            .setMessage("请在系统设置中允许相册访问权限，否则无法读取照片。")
            .setPositiveButton(R.string.grant_permission) { _, _ -> requestPermission() }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun loadPhotos() {
        val loaded = PhotoRepository.loadImages(this)
        photos.clear()
        photos.addAll(loaded.photos)
        emptyView.visibility = if (photos.isEmpty()) View.VISIBLE else View.GONE
        emptyMessage.text = if (photos.isEmpty()) {
            "系统媒体库没有返回照片。\n${loaded.debug}\n\n权限状态：${permissionStatus()}\n\n最快的办法：点下方“选择照片文件夹”，直接授权相册读取你存放图片的目录。也可以在系统设置中允许照片权限后重新加载。"
        } else {
            ""
        }

        adapter = PhotoAdapter(
            photos,
            selected,
            selectionMode,
            onClick = { item, position -> openViewer(position) },
            onLongClick = { }
        ).also {
            it.onSelectionChanged = { updateSelectionUi() }
        }
        recycler.adapter = adapter
        updateSelectionUi()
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

    private fun updateSelectionUi() {
        val count = selected.size
        selectionBar.visibility = if (selectionMode) View.VISIBLE else View.GONE
        bottomBar.visibility = if (selectionMode) View.GONE else View.VISIBLE
        btnSelect.text = if (selectionMode) getString(R.string.done) else getString(R.string.select)
        topTitle.text = if (selectionMode && count > 0) {
            getString(R.string.selected_count, count)
        } else {
            getString(R.string.photos)
        }
        btnShare.isEnabled = count > 0
        btnFavorite.isEnabled = count > 0
        btnDelete.isEnabled = count > 0
        btnShare.alpha = if (count > 0) 1f else 0.45f
        btnFavorite.alpha = if (count > 0) 1f else 0.45f
        btnDelete.alpha = if (count > 0) 1f else 0.45f
    }

    private fun selectedItems(): List<PhotoItem> =
        photos.filter { selected.contains(it.id) }

    private fun shareSelected() {
        val items = selectedItems()
        if (items.isEmpty()) return
        val uris = ArrayList(items.map { it.uri })
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "image/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, getString(R.string.share)))
    }

    private fun toggleFavoriteSelected() {
        val items = selectedItems()
        if (items.isEmpty()) return
        val allFavorited = items.all { it.favorite }
        items.forEach { it.favorite = !allFavorited }
        btnFavorite.text = if (allFavorited) getString(R.string.favorite) else getString(R.string.unfavorite)
    }

    private fun confirmDeleteSelected() {
        val items = selectedItems()
        if (items.isEmpty()) return
        AlertDialog.Builder(this)
            .setMessage(R.string.delete_confirm)
            .setPositiveButton(R.string.delete) { _, _ -> deleteItems(items) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun deleteItems(items: List<PhotoItem>) {
        val uris = items.map { it.uri }
        var deleted = 0
        uris.forEach { uri ->
            try {
                deleted += contentResolver.delete(uri, null, null)
            } catch (_: Exception) {
            }
        }
        selected.clear()
        selectionMode = false
        loadPhotos()
        if (deleted > 0) {
            android.widget.Toast.makeText(this, R.string.deleted, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun showPlaceholder(message: String) {
        android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_SHORT).show()
    }

    private fun permissionStatus(): String {
        val image = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        val imageGranted = ContextCompat.checkSelfPermission(this, image) == PackageManager.PERMISSION_GRANTED
        val legacyGranted = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        } else true
        return "READ_MEDIA_IMAGES=$imageGranted, READ_EXTERNAL_STORAGE=$legacyGranted"
    }

    private fun showDiagnostic(text: String) {
        emptyView.visibility = View.VISIBLE
        emptyMessage.text = text
    }
}
