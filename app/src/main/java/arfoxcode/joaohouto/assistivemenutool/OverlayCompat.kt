package arfoxcode.joaohouto.assistivemenutool

import android.os.Build
import android.view.WindowManager

/**
 * Tipe window overlay. TYPE_APPLICATION_OVERLAY baru ada di Android 8 (API 26);
 * di Android 7 memakainya membuat addView() melempar BadTokenException.
 */
@Suppress("DEPRECATION")
internal fun overlayWindowType(): Int =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    } else {
        WindowManager.LayoutParams.TYPE_PHONE
    }
