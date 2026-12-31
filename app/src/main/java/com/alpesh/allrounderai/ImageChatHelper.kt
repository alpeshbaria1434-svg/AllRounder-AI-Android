package com.alpesh.allrounderai

import android.app.Dialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.util.Base64
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import java.io.ByteArrayOutputStream

object ImageChatHelper {

    fun decodeSampledBitmap(context: Context, uri: Uri, maxDim: Int = 1024): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            var scale = 1
            while (opts.outWidth / scale > maxDim || opts.outHeight / scale > maxDim) scale *= 2
            val finalOpts = BitmapFactory.Options().apply { inSampleSize = scale }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, finalOpts) }
        } catch (_: Exception) { null }
    }

    fun uriToBase64(context: Context, uri: Uri): String? {
        val bmp = decodeSampledBitmap(context, uri, 1024) ?: return null
        val baos = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 82, baos)
        return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
    }

    fun createChatImageView(context: Context, uri: Uri): ImageView {
        val density = context.resources.displayMetrics.density
        val maxW = (240 * density).toInt()
        val maxH = (320 * density).toInt()
        return ImageView(context).apply {
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            maxWidth = maxW
            maxHeight = maxH
            layoutParams = ViewGroup.MarginLayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = (8 * density).toInt()
            }
            val bmp = decodeSampledBitmap(context, uri, 600)
            if (bmp != null) setImageBitmap(bmp) else setImageURI(uri)
            setOnClickListener { showFullScreen(context, uri) }
        }
    }

    fun showFullScreen(context: Context, uri: Uri) {
        try {
            val dialog = Dialog(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
            val root = FrameLayout(context).apply { setBackgroundColor(Color.BLACK) }

            val iv = ImageView(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                scaleType = ImageView.ScaleType.FIT_CENTER
                val bmp = decodeSampledBitmap(context, uri, 1600)
                if (bmp != null) setImageBitmap(bmp) else setImageURI(uri)
                setOnClickListener { dialog.dismiss() }
            }

            val closeBtn = TextView(context).apply {
                text = "✕"
                setTextColor(Color.WHITE)
                textSize = 22f
                setPadding(36, 24, 36, 24)
                setBackgroundColor(Color.parseColor("#66000000"))
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                ).apply { topMargin = 40; rightMargin = 24 }
                setOnClickListener { dialog.dismiss() }
            }

            root.addView(iv)
            root.addView(closeBtn)
            dialog.setContentView(root)
            dialog.show()
        } catch (_: Exception) {}
    }
}