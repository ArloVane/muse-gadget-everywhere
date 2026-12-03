package ai.muse.gadgeteverywhere.asta.session

import ai.muse.gadgeteverywhere.asta.layout.AstaScreen

/** Overlay shown above the home screens. Task 15 renders these. */
enum class OverlayKind { LISTENING, THINKING, SPEAKING, CARD, ERROR }

/** UI state owned by the app-lifetime session so it survives Activity recreation (rotation). */
data class HomeUiState(
    val screen: AstaScreen = AstaScreen.HOME,
    val overlay: OverlayKind? = null,
    val scrollIndex: Map<AstaScreen, Int> = emptyMap(),
    val captionIndex: Int = 0,
    val settingsSection: String? = null,
    val editBuffer: Map<String, String> = emptyMap(),
)
