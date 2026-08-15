package io.homeassistant.companion.android.util.icondialog

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.util.TypedValue
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.IconCompat
import com.mikepenz.iconics.IconicsColor
import com.mikepenz.iconics.IconicsDrawable
import com.mikepenz.iconics.IconicsSize
import com.mikepenz.iconics.typeface.IIcon
import com.mikepenz.iconics.utils.backgroundColor
import com.mikepenz.iconics.utils.size
import io.homeassistant.companion.android.R
import io.homeassistant.companion.android.common.R as commonR

private const val ICON_SIZE_DP = 48
private const val ADAPTIVE_ICON_SIZE_DP = 108f

/**
 * Replicates an AdaptiveIcon from this icon by drawing it centered on a themed launcher-colored
 * background, returned as an [IconCompat] flagged as an AdaptiveIcon.
 *
 * Shared by the shortcut types that let the user pick their own icon, so they look alike in the
 * launcher.
 */
internal fun IIcon.toAdaptiveIcon(context: Context): IconCompat {
    val iconDrawable = IconicsDrawable(context, this).apply {
        size = IconicsSize.dp(ICON_SIZE_DP)
        colorFilter = PorterDuffColorFilter(
            ContextCompat.getColor(context, commonR.color.colorAccent),
            PorterDuff.Mode.SRC_IN,
        )
        backgroundColor = IconicsColor.colorInt(Color.TRANSPARENT)
    }

    val adaptiveIconSize = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        ADAPTIVE_ICON_SIZE_DP,
        context.resources.displayMetrics,
    ).toInt()
    val adaptiveBitmap = createBitmap(adaptiveIconSize, adaptiveIconSize)
    val canvas = Canvas(adaptiveBitmap)
    // Use the same color as the foreground of the launcher as background
    canvas.drawColor(ContextCompat.getColor(context, R.color.ic_launcher_foreground))
    val x = (canvas.width - iconDrawable.intrinsicWidth) / 2f
    val y = (canvas.height - iconDrawable.intrinsicHeight) / 2f
    canvas.translate(x, y)
    iconDrawable.draw(canvas)

    return IconCompat.createWithAdaptiveBitmap(adaptiveBitmap)
}
