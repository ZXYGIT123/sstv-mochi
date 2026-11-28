package om.sstvsuite.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint

/**
 * 把一段文字渲染成一张适合 SSTV 发送的图像。
 *
 * SSTV 是模拟调制：有效分辨率很低（Robot36 320×240、PD120 640×496），
 * 色度带宽只有几百 Hz，细线条和高频细节在解调后会明显发糊。
 * 所以这里只做黑底 + 粗体白字 + 按可用高度自适应字号，不加渐变、阴影、
 * 彩色底纹 —— 那些在解调端会变成振铃和色斑，反而看不清。
 */
object TextCardRenderer {

    /**
     * @param text 正文，自动按宽度换行
     * @param width 目标宽，取自 SstvMode.width
     * @param height 目标高，取自 SstvMode.height
     * @param title 顶部标题行，一般填呼号；留空则不画
     * @param footer 底部一行，一般填 QTH / 时间；留空则不画
     * @param inverted true 为白底黑字
     */
    fun render(
        text: String,
        width: Int,
        height: Int,
        title: String = "",
        footer: String = "",
        inverted: Boolean = false,
    ): Bitmap {
        val body = text.trim()
        val fg = if (inverted) Color.BLACK else Color.WHITE
        val bg = if (inverted) Color.WHITE else Color.BLACK

        val bmp = Bitmap.createBitmap(
            width.coerceAtLeast(16),
            height.coerceAtLeast(16),
            Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(bmp)
        canvas.drawColor(bg)

        val w = bmp.width
        val h = bmp.height
        val marginX = (w * 0.07f).toInt().coerceAtLeast(3)
        val contentW = (w - marginX * 2).coerceAtLeast(8)
        val padY = (h * 0.05f).toInt().coerceAtLeast(2)

        val titleText = title.trim()
        val footerText = footer.trim()
        val hasTitle = titleText.isNotEmpty()
        val hasFooter = footerText.isNotEmpty()
        val titleSize = (h * 0.075f).coerceAtLeast(9f)
        val footerSize = (h * 0.060f).coerceAtLeast(8f)
        val titleH = if (hasTitle) (titleSize * 1.8f).toInt() else 0
        val footerH = if (hasFooter) (footerSize * 1.9f).toInt() else 0

        // 正文可用高度：整幅减去上下留白、标题与页脚
        val bodyAvail = (h - padY * 2 - titleH - footerH).coerceAtLeast(8)
        val bodyLayout = fitBody(body, contentW, bodyAvail, fg)

        var top = padY
        if (hasTitle) {
            drawCentered(canvas, titleText, w / 2f, top + titleSize * 1.1f, titleSize, fg, true)
            val lineY = top + titleH * 0.9f
            val divider = Paint().apply {
                color = fg
                strokeWidth = (h * 0.004f).coerceAtLeast(1f)
            }
            canvas.drawLine(marginX.toFloat(), lineY, (w - marginX).toFloat(), lineY, divider)
            top += titleH
        }

        val bodyTop = top + ((bodyAvail - bodyLayout.height) / 2).coerceAtLeast(0)
        canvas.save()
        canvas.translate(marginX.toFloat(), bodyTop.toFloat())
        bodyLayout.draw(canvas)
        canvas.restore()

        if (hasFooter) {
            drawCentered(canvas, footerText, w / 2f, h - padY - footerSize * 0.25f, footerSize, fg, false)
        }
        return bmp
    }

    /** 从大往小收缩字号，直到整段文字能装进 [maxHeight] */
    private fun fitBody(text: String, contentW: Int, maxHeight: Int, color: Int): StaticLayout {
        val safe = if (text.isEmpty()) " " else text
        var size = (maxHeight * 0.34f).coerceAtLeast(9f)
        var best: StaticLayout? = null
        while (size >= 7f) {
            val paint = TextPaint().apply {
                isAntiAlias = true
                this.color = color
                textSize = size
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val layout = StaticLayout.Builder
                .obtain(safe, 0, safe.length, paint, contentW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(0f, 1.08f)
                .setIncludePad(false)
                .build()
            best = layout
            if (layout.height <= maxHeight) break
            size *= 0.9f
        }
        return best!!
    }

    private fun drawCentered(
        canvas: Canvas,
        text: String,
        cx: Float,
        baseline: Float,
        size: Float,
        color: Int,
        bold: Boolean,
    ) {
        val paint = Paint().apply {
            isAntiAlias = true
            this.color = color
            textSize = size
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        canvas.drawText(text, cx, baseline, paint)
    }
}
