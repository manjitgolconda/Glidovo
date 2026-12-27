package com.glidovo.remote.core.share

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.glidovo.remote.core.settings.AppInfo
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.FileOutputStream

enum class ShareApkOutcome {
    SHARED_APK,
    FALLBACK_TO_LINK
}

/**
 * Native sharing helpers for Glidovo:
 * - Android Sharesheet (`ACTION_SEND`)
 * - One-tap clipboard copy of the official APK download URL
 * - Local ZXing QR code generation, save (scoped MediaStore, zero storage perms), and share
 * - Secure `FileProvider` APK sharing with clean fallback for split APKs
 */
object GlidovoShareHelper {

    private fun authority(context: Context): String = "${context.packageName}.fileprovider"

    /** Builds the native Sharesheet chooser intent with the official Glidovo message. */
    fun buildShareLinkIntent(): Intent {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, AppInfo.APP_NAME)
            putExtra(Intent.EXTRA_TEXT, AppInfo.buildShareText())
        }
        return Intent.createChooser(send, "Share ${AppInfo.APP_NAME}")
    }

    fun shareWithFriends(context: Context): Boolean = try {
        context.startActivity(buildShareLinkIntent())
        true
    } catch (_: Exception) {
        false
    }

    /** Copies the official APK download URL to the clipboard and returns a confirmation message. */
    fun copyDownloadLink(context: Context): String {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return "Clipboard unavailable"
        cm.setPrimaryClip(ClipData.newPlainText("${AppInfo.APP_NAME} Download", AppInfo.DIRECT_APK_DOWNLOAD_URL))
        return "Download link copied!"
    }

    /** Generates a crisp QR code bitmap locally with zero network requests. */
    fun generateQrBitmap(
        content: String = AppInfo.DIRECT_APK_DOWNLOAD_URL,
        sizePx: Int = 512
    ): Bitmap {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 2,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }

    /** Saves the QR code PNG without requesting legacy storage permissions. */
    fun saveQrCode(context: Context, bitmap: Bitmap): Result<String> = runCatching {
        val fileName = "Glidovo-QR.png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Glidovo")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create MediaStore entry")
            resolver.openOutputStream(uri)?.use { out ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) { "PNG compression failed" }
            } ?: error("Could not open output stream")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Saved to Pictures/Glidovo/$fileName"
        } else {
            val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "Glidovo").apply { mkdirs() }
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use { out ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) { "PNG compression failed" }
            }
            "Saved to ${outFile.absolutePath}"
        }
    }

    /** Shares the QR code PNG securely via `FileProvider`. */
    fun shareQrCode(context: Context, bitmap: Bitmap): Boolean = try {
        val dir = File(context.cacheDir, "shared_qr").apply { mkdirs() }
        val file = File(dir, "glidovo-qr.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, authority(context), file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, AppInfo.buildShareText())
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Share ${AppInfo.APP_NAME} QR Code"))
        true
    } catch (_: Exception) {
        false
    }

    /**
     * Shares the installed base APK via `FileProvider`.
     * If the app is installed as split APKs (or reading the APK fails), gracefully falls back
     * to sharing the official GitHub APK download link.
     */
    fun shareInstalledApk(context: Context): ShareApkOutcome {
        val info = context.applicationInfo
        val splits = info.splitSourceDirs
        if (!splits.isNullOrEmpty()) {
            shareWithFriends(context)
            return ShareApkOutcome.FALLBACK_TO_LINK
        }
        return try {
            val source = File(info.sourceDir)
            if (!source.canRead()) {
                shareWithFriends(context)
                return ShareApkOutcome.FALLBACK_TO_LINK
            }
            val dir = File(context.cacheDir, "shared_apks").apply { mkdirs() }
            val dest = File(dir, AppInfo.APK_ASSET_NAME)
            source.inputStream().use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            }
            val uri = FileProvider.getUriForFile(context, authority(context), dest)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.android.package-archive"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, AppInfo.APK_ASSET_NAME)
                putExtra(Intent.EXTRA_TEXT, AppInfo.buildShareText())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, "Share ${AppInfo.APP_NAME} APK"))
            ShareApkOutcome.SHARED_APK
        } catch (_: Exception) {
            shareWithFriends(context)
            ShareApkOutcome.FALLBACK_TO_LINK
        }
    }
}
