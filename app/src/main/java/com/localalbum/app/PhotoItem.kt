package com.localalbum.app

import android.net.Uri

data class PhotoItem(
    val id: Long,
    val uri: Uri,
    val dateAdded: Long,
    val displayName: String,
    var favorite: Boolean = false
)
