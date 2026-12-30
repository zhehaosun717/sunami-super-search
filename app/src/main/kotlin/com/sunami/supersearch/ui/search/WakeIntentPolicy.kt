package com.sunami.supersearch.ui.search

import com.sunami.supersearch.model.ExternalWakeQueryBehavior

sealed interface WakeQueryResolution {
    data class Prefill(val text: String) : WakeQueryResolution
    data object Clear : WakeQueryResolution
    data object SelectAll : WakeQueryResolution
    data object Keep : WakeQueryResolution
}

object WakeIntentPolicy {

    /**
     * Determines how `SearchActivity` should update the active query when receiving an `Intent`
     * in `onCreate` or `onNewIntent`.
     *
     * - Configuration changes (`isRecreatingConfigChange = true`) preserve live user typing.
     * - Explicit prefill intents (`WEB_SEARCH`, `SEARCH` with query, `GLOBAL_SEARCH` with query,
     *   `PROCESS_TEXT`, `SEND`, `ACTION_QUERY_PREFILL`, or any intent carrying `EXTRA_QUERY_TEXT`)
     *   always populate the incoming query text regardless of external wake preference.
     * - External wakeups (`ACTION_WIDGET_SEARCH`, `ACTION_TILE_SEARCH`, `ACTION_MAIN`,
     *   `ACTION_ASSIST`, `ACTION_VOICE_COMMAND`, etc.) follow `onExternalWakeQueryBehavior`
     *   (`CLEAR` default, `SELECT_ALL`, or `KEEP`).
     */
    fun resolve(
        action: String?,
        extractedQuery: String?,
        behavior: ExternalWakeQueryBehavior,
        isRecreatingConfigChange: Boolean = false,
    ): WakeQueryResolution {
        if (isRecreatingConfigChange) {
            return WakeQueryResolution.Keep
        }
        if (extractedQuery != null) {
            return WakeQueryResolution.Prefill(extractedQuery)
        }
        return when (behavior) {
            ExternalWakeQueryBehavior.CLEAR -> WakeQueryResolution.Clear
            ExternalWakeQueryBehavior.SELECT_ALL -> WakeQueryResolution.SelectAll
            ExternalWakeQueryBehavior.KEEP -> WakeQueryResolution.Keep
        }
    }
}
