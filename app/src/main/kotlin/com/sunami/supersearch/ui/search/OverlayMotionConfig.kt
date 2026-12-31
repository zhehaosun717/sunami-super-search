package com.sunami.supersearch.ui.search

/**
 * Runtime motion and hierarchy configuration flags for overlay frame-timing and density benchmarks.
 *
 * - [useCrispGraphicsLayerSpring]: Experiment 1 switch comparing zero window transition +
 *   RenderThread `graphicsLayer` critically-damped entrance settle (`90-110 ms`, no bounce)
 *   against standard OS window transition.
 * - [useSegmentedSuggestionContainer]: Experiment 3 switch comparing unified Material 3
 *   expressive segmented containers (`44 dp` row height, `1.5 dp` inner gap) against legacy
 *   standalone cards.
 */
object OverlayMotionConfig {
    @Volatile
    var useCrispGraphicsLayerSpring: Boolean = true

    @Volatile
    var useSegmentedSuggestionContainer: Boolean = true

    const val ENTRANCE_SPRING_STIFFNESS: Float = 1650f
    const val ITEM_PLACEMENT_STIFFNESS: Float = 1500f
    const val SNAPBACK_SPRING_STIFFNESS: Float = 1500f
    const val ENTRANCE_SETTLE_OFFSET_DP: Float = 8f
    const val PREDICTIVE_BACK_MIN_SCALE: Float = 0.92f

    const val EXTRA_BENCH_CRISP_SPRING: String = "extra_bench_crisp_spring"
    const val EXTRA_BENCH_SEGMENTED_LIST: String = "extra_bench_segmented_list"
}
