package com.example.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.ai.ChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ChatExportColors(
    val background: Int,
    val surface: Int,
    val surfaceVariant: Int,
    val primary: Int,
    val primaryContainer: Int,
    val onPrimaryContainer: Int,
    val onBackground: Int,
    val onSurface: Int,
    val onSurfaceVariant: Int,
    val outline: Int
)

object ChatExporter {

    private const val EXPORT_PREFIX = "siraj_chat_export_"
    private const val IMAGE_WIDTH_PX = 1080
    private const val HORIZONTAL_MARGIN_PX = 44f
    private const val BUBBLE_MAX_WIDTH_PX = 820
    private const val BUBBLE_PADDING_H_PX = 30f
    private const val BUBBLE_PADDING_V_PX = 24f
    private const val BUBBLE_SPACING_PX = 24f
    private const val MAX_BITMAP_HEIGHT_PX = 12_000

    private data class MeasuredBubble(
        val message: ChatMessage,
        val senderLabel: String,
        val textLayout: StaticLayout?,
        val attachedBitmap: Bitmap?,
        val attachmentScaledHeight: Float,
        val bubbleWidth: Float,
        val bubbleHeight: Float
    )

    suspend fun exportChatAsTextFile(
        context: Context,
        messages: List<ChatMessage>
    ): Uri = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        cleanupOldExports(appContext)

        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val fileStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(appContext.cacheDir, "${EXPORT_PREFIX}${fileStamp}.txt")

        val appTitle = appContext.getString(R.string.app_name)
        val userLabel = appContext.getString(R.string.export_sender_user)
        val assistantLabel = appContext.getString(R.string.export_sender_assistant)
        val photoPlaceholder = appContext.getString(R.string.export_attached_photo_label)

        val content = buildString {
            append('\uFEFF') // UTF-8 BOM for consistent Arabic rendering in external viewers
            appendLine(appTitle)
            appendLine("${appContext.getString(R.string.export_date_prefix)} ${dateFormat.format(Date())}")
            appendLine("────────────────────────────────────────")
            appendLine()

            messages.forEach { msg ->
                val sender = if (msg.isUser) {
                    userLabel
                } else if (!msg.modelLabel.isNullOrBlank()) {
                    "$assistantLabel (${msg.modelLabel})"
                } else {
                    assistantLabel
                }
                appendLine("[$sender]")
                if (msg.imageUri != null) {
                    appendLine(photoPlaceholder)
                }
                val cleanBody = cleanMarkdownForPlainExport(msg.text)
                if (cleanBody.isNotBlank()) {
                    appendLine(cleanBody)
                }
                appendLine()
            }
        }

        file.writeText(content, Charsets.UTF_8)
        FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
    }

    suspend fun exportChatAsImageFile(
        context: Context,
        messages: List<ChatMessage>,
        colors: ChatExportColors
    ): Uri = withContext(Dispatchers.Default) {
        val appContext = context.applicationContext
        cleanupOldExports(appContext)

        val baseTypeface = ResourcesCompat.getFont(appContext, R.font.cairo) ?: Typeface.DEFAULT
        val boldTypeface = Typeface.create(baseTypeface, Typeface.BOLD)

        val headerTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.onSurface
            textSize = 40f
            typeface = boldTypeface
            textAlign = Paint.Align.RIGHT
        }
        val headerSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.onSurfaceVariant
            textSize = 26f
            typeface = baseTypeface
            textAlign = Paint.Align.RIGHT
        }
        val senderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 25f
            typeface = boldTypeface
        }
        val userBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.onPrimaryContainer
            textSize = 32f
            typeface = baseTypeface
        }
        val modelBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.onSurface
            textSize = 32f
            typeface = baseTypeface
        }
        val noticePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.primary
            textSize = 25f
            typeface = boldTypeface
            textAlign = Paint.Align.CENTER
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.onSurfaceVariant
            textSize = 23f
            typeface = baseTypeface
            textAlign = Paint.Align.CENTER
        }

        val userLabel = appContext.getString(R.string.export_sender_user)
        val assistantLabel = appContext.getString(R.string.export_sender_assistant)
        val photoPlaceholder = appContext.getString(R.string.export_attached_photo_label)

        val maxTextWidth = (BUBBLE_MAX_WIDTH_PX - (BUBBLE_PADDING_H_PX * 2)).toInt()
        val maxImageWidth = maxTextWidth.toFloat()

        val measuredAll = messages.map { msg ->
            val sender = if (msg.isUser) {
                userLabel
            } else if (!msg.modelLabel.isNullOrBlank()) {
                "$assistantLabel • ${msg.modelLabel}"
            } else {
                assistantLabel
            }

            val decodedThumb = msg.imageUri?.let { loadThumbnailBitmap(appContext, it, maxImageWidth.toInt()) }
            val attachmentScaledHeight = if (decodedThumb != null && decodedThumb.width > 0) {
                val scale = minOf(1f, maxImageWidth / decodedThumb.width.toFloat())
                (decodedThumb.height * scale).coerceAtMost(360f)
            } else {
                0f
            }

            val rawBody = cleanMarkdownForPlainExport(msg.text)
            val effectiveText = when {
                rawBody.isNotBlank() -> rawBody
                msg.imageUri != null && decodedThumb == null -> photoPlaceholder
                else -> ""
            }

            val bodyPaint = if (msg.isUser) userBodyPaint else modelBodyPaint
            val textLayout = if (effectiveText.isNotBlank()) {
                StaticLayout.Builder
                    .obtain(effectiveText, 0, effectiveText.length, bodyPaint, maxTextWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL)
                    .setLineSpacing(6f, 1.0f)
                    .setIncludePad(false)
                    .build()
            } else {
                null
            }

            val senderWidth = senderPaint.measureText(sender)
            val maxLineWidth = if (textLayout != null) {
                var widest = 0f
                for (i in 0 until textLayout.lineCount) {
                    widest = maxOf(widest, textLayout.getLineWidth(i))
                }
                widest
            } else {
                0f
            }
            val thumbRenderedWidth = if (decodedThumb != null && attachmentScaledHeight > 0f && decodedThumb.height > 0) {
                val ratio = decodedThumb.width.toFloat() / decodedThumb.height.toFloat()
                (attachmentScaledHeight * ratio).coerceAtMost(maxImageWidth)
            } else {
                0f
            }

            val contentWidth = maxOf(senderWidth, maxLineWidth, thumbRenderedWidth)
                .coerceIn(180f, maxTextWidth.toFloat())
            val finalLayout = if (textLayout != null && contentWidth.toInt() < maxTextWidth) {
                StaticLayout.Builder
                    .obtain(effectiveText, 0, effectiveText.length, bodyPaint, contentWidth.toInt())
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setTextDirection(TextDirectionHeuristics.FIRSTSTRONG_RTL)
                    .setLineSpacing(6f, 1.0f)
                    .setIncludePad(false)
                    .build()
            } else {
                textLayout
            }
            val bubbleWidth = contentWidth + BUBBLE_PADDING_H_PX * 2

            val senderLineHeight = 36f
            val imageBlockHeight = if (attachmentScaledHeight > 0f) attachmentScaledHeight + 16f else 0f
            val textBlockHeight = finalLayout?.height?.toFloat() ?: 0f
            val bubbleHeight = BUBBLE_PADDING_V_PX * 2 +
                senderLineHeight +
                imageBlockHeight +
                textBlockHeight

            MeasuredBubble(
                message = msg,
                senderLabel = sender,
                textLayout = finalLayout,
                attachedBitmap = decodedThumb,
                attachmentScaledHeight = attachmentScaledHeight,
                bubbleWidth = bubbleWidth,
                bubbleHeight = bubbleHeight
            )
        }

        val headerTop = 36f
        val headerHeight = 148f
        val footerHeight = 84f
        val topAreaAfterHeader = headerTop + headerHeight + 28f
        val availableMessageHeight = MAX_BITMAP_HEIGHT_PX - topAreaAfterHeader - footerHeight - 64f

        // Keep as many recent messages as fit cleanly inside MAX_BITMAP_HEIGHT_PX
        val includedReversed = mutableListOf<MeasuredBubble>()
        var accumulatedHeight = 0f
        for (item in measuredAll.asReversed()) {
            val added = item.bubbleHeight + BUBBLE_SPACING_PX
            if (includedReversed.isEmpty() || accumulatedHeight + added <= availableMessageHeight) {
                includedReversed.add(item)
                accumulatedHeight += added
            } else {
                item.attachedBitmap?.recycle()
            }
        }
        val included = includedReversed.asReversed()
        val wasTruncated = included.size < measuredAll.size
        val noticeHeight = if (wasTruncated) 54f else 0f

        val totalHeight = (topAreaAfterHeader + noticeHeight + accumulatedHeight + footerHeight)
            .toInt()
            .coerceIn(520, MAX_BITMAP_HEIGHT_PX)

        val bitmap = Bitmap.createBitmap(IMAGE_WIDTH_PX, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(colors.background)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = colors.outline
        }

        // Draw top summary card
        val headerRect = RectF(
            HORIZONTAL_MARGIN_PX,
            headerTop,
            IMAGE_WIDTH_PX - HORIZONTAL_MARGIN_PX,
            headerTop + headerHeight
        )
        fillPaint.color = colors.surface
        canvas.drawRoundRect(headerRect, 30f, 30f, fillPaint)
        canvas.drawRoundRect(headerRect, 30f, 30f, strokePaint)

        // Accent bar on the right side (RTL start)
        fillPaint.color = colors.primary
        val accentRect = RectF(
            headerRect.right - 22f,
            headerRect.top + 28f,
            headerRect.right - 12f,
            headerRect.bottom - 28f
        )
        canvas.drawRoundRect(accentRect, 6f, 6f, fillPaint)

        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val appTitle = appContext.getString(R.string.app_name)
        val subtitleText = "${appContext.getString(R.string.export_chat_subtitle_prefix)} • ${dateFormat.format(Date())} • ${messages.size}"
        canvas.drawText(appTitle, headerRect.right - 44f, headerRect.top + 66f, headerTitlePaint)
        canvas.drawText(subtitleText, headerRect.right - 44f, headerRect.top + 112f, headerSubPaint)

        var cursorY = topAreaAfterHeader

        if (wasTruncated) {
            val noticeText = appContext.getString(R.string.export_truncated_notice, included.size)
            canvas.drawText(noticeText, IMAGE_WIDTH_PX / 2f, cursorY + 26f, noticePaint)
            cursorY += noticeHeight
        }

        included.forEach { item ->
            val isUser = item.message.isUser
            // RTL layout: user messages align on the right (start), assistant on the left (end)
            val left = if (isUser) {
                IMAGE_WIDTH_PX - HORIZONTAL_MARGIN_PX - item.bubbleWidth
            } else {
                HORIZONTAL_MARGIN_PX
            }
            val right = left + item.bubbleWidth
            val bubbleRect = RectF(left, cursorY, right, cursorY + item.bubbleHeight)

            fillPaint.color = if (isUser) colors.primaryContainer else colors.surface
            canvas.drawRoundRect(bubbleRect, 28f, 28f, fillPaint)
            if (!isUser) {
                canvas.drawRoundRect(bubbleRect, 28f, 28f, strokePaint)
            }

            senderPaint.color = if (isUser) {
                colors.onPrimaryContainer
            } else {
                colors.primary
            }
            senderPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(
                item.senderLabel,
                bubbleRect.right - BUBBLE_PADDING_H_PX,
                bubbleRect.top + BUBBLE_PADDING_V_PX + 24f,
                senderPaint
            )

            var innerY = bubbleRect.top + BUBBLE_PADDING_V_PX + 36f

            val thumb = item.attachedBitmap
            if (thumb != null && item.attachmentScaledHeight > 0f && thumb.height > 0) {
                val aspect = thumb.width.toFloat() / thumb.height.toFloat()
                val drawW = (item.attachmentScaledHeight * aspect)
                    .coerceAtMost(item.bubbleWidth - BUBBLE_PADDING_H_PX * 2)
                val destRect = RectF(
                    bubbleRect.right - BUBBLE_PADDING_H_PX - drawW,
                    innerY,
                    bubbleRect.right - BUBBLE_PADDING_H_PX,
                    innerY + item.attachmentScaledHeight
                )
                canvas.drawBitmap(thumb, null, destRect, null)
                thumb.recycle()
                innerY += item.attachmentScaledHeight + 16f
            }

            if (item.textLayout != null) {
                canvas.save()
                val textLeft = bubbleRect.right - BUBBLE_PADDING_H_PX - item.textLayout.width
                canvas.translate(textLeft, innerY)
                item.textLayout.draw(canvas)
                canvas.restore()
            }

            cursorY += item.bubbleHeight + BUBBLE_SPACING_PX
        }

        val footerText = appContext.getString(R.string.developer_credit)
        canvas.drawText(footerText, IMAGE_WIDTH_PX / 2f, totalHeight - 30f, footerPaint)

        withContext(Dispatchers.IO) {
            val fileStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val file = File(appContext.cacheDir, "${EXPORT_PREFIX}${fileStamp}.png")
            try {
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                }
            } finally {
                bitmap.recycle()
            }
            FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
        }
    }

    fun launchFileShareChooser(
        context: Context,
        uri: Uri,
        mimeType: String,
        chooserTitle: String,
        subject: String
    ) {
        try {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                clipData = ClipData.newRawUri(subject, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
        } catch (_: Exception) {
            Toast.makeText(
                context,
                context.getString(R.string.share_chat_error),
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun cleanMarkdownForPlainExport(raw: String): String {
        return raw.trim()
            .replace("**", "")
            .replace("```", "")
            .replace("`", "")
    }

    private fun loadThumbnailBitmap(context: Context, uri: Uri, maxWidthPx: Int): Bitmap? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

            var sampleSize = 1
            while (boundsOpts.outWidth / sampleSize > maxWidthPx) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun cleanupOldExports(appContext: Context) {
        try {
            val cutoffMs = System.currentTimeMillis() - 10 * 60 * 1000L
            appContext.cacheDir.listFiles { _, name ->
                name.startsWith(EXPORT_PREFIX)
            }?.forEach { file ->
                if (file.lastModified() < cutoffMs) {
                    file.delete()
                }
            }
        } catch (_: Exception) {
            // Non-critical cache cleanup
        }
    }
}
