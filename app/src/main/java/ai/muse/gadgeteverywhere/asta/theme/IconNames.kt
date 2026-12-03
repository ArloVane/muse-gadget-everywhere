package ai.muse.gadgeteverywhere.asta.theme

/** The N5 icon set (single source of truth; glance.json `icon` is validated against it). */
object IconNames {
    val N5: Set<String> = linkedSetOf(
        "mic", "mic_off", "close", "settings", "expand_more", "expand_less",
        "chevron_left", "chevron_right", "notifications", "schedule", "alarm", "timer",
        "snooze", "bedtime", "wb_sunny", "cloud", "thermostat", "lightbulb", "power",
        "door_front", "ac_unit", "bolt", "play_arrow", "pause", "skip_previous", "skip_next",
        "music_note", "photo_camera", "document_scanner", "edit_note", "home",
        "fitness_center", "wifi_off", "warning", "check_circle", "lock", "visibility_off",
        "battery_charging_full", "device_thermostat",
    )
}
