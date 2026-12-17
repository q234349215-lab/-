package com.localalbum.app

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var status: TextView
    private lateinit var image: ImageView
    private lateinit var pick: Button

    private val pickImage = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) {
            setStatus("没有返回图片 URI。")
            return@registerForActivityResult
        }

        setStatus("已收到 URI：$uri\n开始用 BitmapFactory 解码……")
        try {
            val resolver = contentResolver
            val input = resolver.openInputStream(uri)
            if (input == null) {
                setStatus("URI 无法打开：openInputStream 返回 null")
                return@registerForActivityResult
            }

            val bitmap = BitmapFactory.decodeStream(input)
            input.close()

            if (bitmap == null) {
                setStatus("解码失败：BitmapFactory 返回 null。\nURI=$uri")
                return@registerForActivityResult
            }

            image.setImageBitmap(bitmap)
            image.visibility = View.VISIBLE
            setStatus(
                "成功显示图片。\n" +
                    "URI=$uri\n" +
                    "尺寸=${bitmap.width} × ${bitmap.height}\n" +
                    "配置=${bitmap.config}\n" +
                    "SDK=${Build.VERSION.SDK_INT}"
            )
        } catch (t: Throwable) {
            setStatus("解码异常：${t.javaClass.simpleName}: ${t.message}\nURI=$uri")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_direct_pick)

        status = findViewById(R.id.tvStatus)
        image = findViewById(R.id.ivPicked)
        pick = findViewById(R.id.btnPick)

        pick.setOnClickListener {
            setStatus("正在打开系统图片选择器……")
            pickImage.launch("image/*")
        }

        setStatus(
            "直接选图验证版\n" +
                "包名=$packageName\n" +
                "SDK=${Build.VERSION.SDK_INT}\n" +
                "请点击下方按钮，选择任意一张照片。"
        )
    }

    private fun setStatus(text: String) {
        status.text = text
    }
}
