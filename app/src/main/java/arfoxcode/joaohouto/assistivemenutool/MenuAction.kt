package arfoxcode.joaohouto.assistivemenutool

enum class MenuAction {
    HOME, BACK, RECENTS, LOCK,
    VOLUME_UP, VOLUME_DOWN,
    SCREENSHOT, NOTIFICATIONS, QUICK_SETTINGS,
    OPEN_APP, FAVORITES,
    HIDE_BUTTON, FLASHLIGHT,
    WIFI, CELLULAR, BLUETOOTH,
    SILENT_MODE, VIBRATE_MODE,
    VOLUME_PANEL, SYSTEM_PANEL, SYSTEM_MONITOR,
    AIRPLANE_MODE,
    BRIGHTNESS, SCREEN_TIMEOUT;

    fun iconRes(): Int = when (this) {
        HOME           -> R.drawable.ic_home
        BACK           -> R.drawable.ic_back
        RECENTS        -> R.drawable.ic_recents
        LOCK           -> R.drawable.ic_lock
        VOLUME_UP      -> R.drawable.ic_volume_up
        VOLUME_DOWN    -> R.drawable.ic_volume_down
        SCREENSHOT     -> R.drawable.ic_screenshot
        NOTIFICATIONS  -> R.drawable.ic_notifications
        QUICK_SETTINGS -> R.drawable.ic_quick_settings
        OPEN_APP       -> R.drawable.ic_open_app
        FAVORITES      -> R.drawable.ic_favorites
        HIDE_BUTTON    -> R.drawable.ic_hide
        FLASHLIGHT     -> R.drawable.ic_flashlight
        WIFI           -> R.drawable.ic_wifi
        CELLULAR       -> R.drawable.ic_cellular
        BLUETOOTH      -> R.drawable.ic_bluetooth
        SILENT_MODE    -> R.drawable.ic_silent
        VIBRATE_MODE   -> R.drawable.ic_vibrate
        VOLUME_PANEL   -> R.drawable.ic_volume_panel
        SYSTEM_PANEL   -> R.drawable.ic_system_panel
        SYSTEM_MONITOR -> R.drawable.ic_mon_ram_classic
        AIRPLANE_MODE  -> R.drawable.ic_airplane
        BRIGHTNESS     -> R.drawable.ic_brightness
        SCREEN_TIMEOUT -> R.drawable.ic_timeout
    }

    fun labelRes(): Int = when (this) {
        HOME           -> R.string.action_home
        BACK           -> R.string.action_back
        RECENTS        -> R.string.action_recents
        LOCK           -> R.string.action_lock
        VOLUME_UP      -> R.string.action_volume_up
        VOLUME_DOWN    -> R.string.action_volume_down
        SCREENSHOT     -> R.string.action_screenshot
        NOTIFICATIONS  -> R.string.action_notifications
        QUICK_SETTINGS -> R.string.action_quick_settings
        OPEN_APP       -> R.string.action_open_app
        FAVORITES      -> R.string.action_favorites
        HIDE_BUTTON    -> R.string.action_hide_button
        FLASHLIGHT     -> R.string.action_flashlight
        WIFI           -> R.string.action_wifi
        CELLULAR       -> R.string.action_cellular
        BLUETOOTH      -> R.string.action_bluetooth
        SILENT_MODE    -> R.string.action_silent_mode
        VIBRATE_MODE   -> R.string.action_vibrate_mode
        VOLUME_PANEL   -> R.string.action_volume_panel
        SYSTEM_PANEL   -> R.string.action_system_panel
        SYSTEM_MONITOR -> R.string.action_system_monitor
        AIRPLANE_MODE  -> R.string.action_airplane_mode
        BRIGHTNESS     -> R.string.action_brightness
        SCREEN_TIMEOUT -> R.string.action_screen_timeout
    }
}

/**
 * Kategori di pemilih aksi. Aksi baru WAJIB dimasukkan di sini, kalau tidak
 * pengguna tidak bisa memasangnya (dijaga oleh MenuActionTest).
 */
internal val actionCategories: List<Pair<String, List<MenuAction>>> = listOf(
    "Navigation" to listOf(MenuAction.HOME, MenuAction.BACK, MenuAction.RECENTS, MenuAction.LOCK, MenuAction.SCREENSHOT),
    "Volume" to listOf(MenuAction.VOLUME_UP, MenuAction.VOLUME_DOWN, MenuAction.VOLUME_PANEL),
    "Sound & Mode" to listOf(MenuAction.SILENT_MODE, MenuAction.VIBRATE_MODE),
    "Connectivity" to listOf(MenuAction.WIFI, MenuAction.CELLULAR, MenuAction.BLUETOOTH, MenuAction.AIRPLANE_MODE),
    "Display" to listOf(MenuAction.BRIGHTNESS, MenuAction.SCREEN_TIMEOUT),
    "Tools" to listOf(
        MenuAction.FLASHLIGHT, MenuAction.NOTIFICATIONS, MenuAction.QUICK_SETTINGS,
        MenuAction.SYSTEM_PANEL, MenuAction.SYSTEM_MONITOR
    ),
    "App" to listOf(MenuAction.FAVORITES, MenuAction.OPEN_APP, MenuAction.HIDE_BUTTON)
)
