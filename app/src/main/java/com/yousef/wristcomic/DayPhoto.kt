package com.yousef.wristcomic

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

/** One picture per day, saved as photos/<date>.jpg inside the app. */
fun photoFile(c: Context, date: LocalDate) = File(File(c.filesDir, "photos"), "$date.jpg")

private const val MAX_SIDE = 1280

/** Copies the picked picture, shrunk and upright. The old one survives if this fails. */
private fun savePhoto(c: Context, uri: Uri, date: LocalDate) {
    val bmp: Bitmap = if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(c.contentResolver, uri)) { d, info, _ ->
            val w = info.size.width
            val h = info.size.height
            val s = minOf(1f, MAX_SIDE.toFloat() / maxOf(w, h))
            d.setTargetSize(maxOf(1, (w * s).toInt()), maxOf(1, (h * s).toInt()))
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } else {
        fun open() = c.contentResolver.openInputStream(uri)!!
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open().use { BitmapFactory.decodeStream(it, null, size) }
        var sample = 1
        while (maxOf(size.outWidth, size.outHeight) / sample > MAX_SIDE) sample *= 2
        val raw = open().use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })!! }
        val turn = open().use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }
        Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(turn) }, true)
    }
    val target = photoFile(c, date)
    target.parentFile!!.mkdirs()
    val temp = File(target.path + ".tmp")
    temp.outputStream().use { check(bmp.compress(Bitmap.CompressFormat.JPEG, 85, it)) }
    check(temp.renameTo(target))
}

@Composable
fun DayPhoto(date: LocalDate, editable: Boolean = true) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var version by remember { mutableStateOf(0) }
    var target by rememberSaveable { mutableStateOf(date.toString()) }

    val image by key(date) {
        produceState<Bitmap?>(null, version) {
            value = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(photoFile(ctx, date).path) }
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { savePhoto(ctx, uri, LocalDate.parse(target)) }.isSuccess }
            if (ok) version++ else Toast.makeText(ctx, "Could not add that picture", Toast.LENGTH_LONG).show()
        }
    }

    image?.let {
        Image(it.asImageBitmap(), "Picture for $date", Modifier.fillMaxWidth().border(3.dp, C.Line), contentScale = ContentScale.FillWidth)
    }
    if (editable) {
        ComicButton(if (image == null) "+ ADD PICTURE" else "CHANGE PICTURE", C.Purple) {
            target = date.toString()
            pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        if (image != null) ComicButton("REMOVE PICTURE") { photoFile(ctx, date).delete(); version++ }
    }
}
