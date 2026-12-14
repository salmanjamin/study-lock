package com.example.blocker

import android.view.accessibility.AccessibilityNodeInfo
import com.example.data.local.BlockReasonCode
import com.example.data.local.BlockerRuleEntity
import com.example.data.local.BuiltInRuleKeys

data class ShortFormDetectionResult(
    val packageName: String,
    val feedLabel: String,
    val reasonCode: String,
    val matchedRuleKey: String
)

/**
 * Best-effort heuristic detector for supported short-form video screens
 * (Instagram Reels, Facebook Reels, YouTube Shorts) when the user explicitly
 * enables Study Lock's Accessibility Service and the corresponding rule.
 *
 * Transparency note: Third-party apps change view hierarchy IDs across versions,
 * so heuristic detection is best-effort and cannot guarantee 100% coverage on every update.
 */
object ShortFormFeedDetector {

    private const val INSTAGRAM_PKG = "com.instagram.android"
    private const val FACEBOOK_PKG = "com.facebook.katana"
    private const val FACEBOOK_LITE_PKG = "com.facebook.lite"
    private const val YOUTUBE_PKG = "com.google.android.youtube"

    private val INSTAGRAM_REELS_VIEW_ID_TOKENS = listOf(
        "clips_viewer",
        "clips_video",
        "clips_tab_container",
        "reels_viewer",
        "reel_viewer_root"
    )

    private val FACEBOOK_REELS_VIEW_ID_TOKENS = listOf(
        "reels_viewer",
        "fb_shorts",
        "shorts_viewer",
        "reels_player",
        "short_form_video"
    )

    private val YOUTUBE_SHORTS_VIEW_ID_TOKENS = listOf(
        "reel_recycler",
        "reel_player",
        "reel_watch_fragment_root",
        "shorts_player",
        "reel_progress_bar",
        "reel_dyn_remix"
    )

    fun inspectRootNode(
        packageName: String,
        rootNode: AccessibilityNodeInfo?,
        blockerRules: List<BlockerRuleEntity>
    ): ShortFormDetectionResult? {
        if (rootNode == null) return null
        val pkg = packageName.lowercase()
        if (pkg != INSTAGRAM_PKG && pkg != FACEBOOK_PKG && pkg != FACEBOOK_LITE_PKG && pkg != YOUTUBE_PKG) {
            return null
        }

        val viewIds = mutableListOf<String>()
        val descriptions = mutableListOf<String>()
        val selectedLabels = mutableListOf<String>()

        collectNodeSignals(
            node = rootNode,
            viewIds = viewIds,
            descriptions = descriptions,
            selectedLabels = selectedLabels,
            depth = 0,
            maxNodes = 120
        )

        return detectFromSignals(
            packageName = pkg,
            viewIds = viewIds,
            contentDescriptions = descriptions,
            selectedLabels = selectedLabels,
            blockerRules = blockerRules
        )
    }

    fun detectFromSignals(
        packageName: String,
        viewIds: List<String>,
        contentDescriptions: List<String>,
        selectedLabels: List<String>,
        blockerRules: List<BlockerRuleEntity>
    ): ShortFormDetectionResult? {
        val pkg = packageName.lowercase()
        val enabledKeys = blockerRules.filter { it.isEnabled }.map { it.ruleKey }.toSet()

        val lowerIds = viewIds.map { it.lowercase() }
        val lowerDescs = contentDescriptions.map { it.lowercase() }
        val lowerSelected = selectedLabels.map { it.lowercase() }

        return when (pkg) {
            INSTAGRAM_PKG -> {
                if (BuiltInRuleKeys.INSTAGRAM_REELS !in enabledKeys) return null
                val matched = lowerIds.any { id -> INSTAGRAM_REELS_VIEW_ID_TOKENS.any { it in id } } ||
                    lowerSelected.any { it == "reels" || it.contains("reels tab") }
                if (matched) {
                    ShortFormDetectionResult(
                        packageName = pkg,
                        feedLabel = "Instagram Reels",
                        reasonCode = BlockReasonCode.REELS_DETECTED,
                        matchedRuleKey = BuiltInRuleKeys.INSTAGRAM_REELS
                    )
                } else null
            }

            FACEBOOK_PKG, FACEBOOK_LITE_PKG -> {
                if (BuiltInRuleKeys.FACEBOOK_REELS !in enabledKeys) return null
                val matched = lowerIds.any { id -> FACEBOOK_REELS_VIEW_ID_TOKENS.any { it in id } } ||
                    lowerSelected.any { it == "reels" || it.contains("reels") } ||
                    lowerDescs.any { it.contains("reels player") || it.contains("like this reel") }
                if (matched) {
                    ShortFormDetectionResult(
                        packageName = pkg,
                        feedLabel = "Facebook Reels",
                        reasonCode = BlockReasonCode.REELS_DETECTED,
                        matchedRuleKey = BuiltInRuleKeys.FACEBOOK_REELS
                    )
                } else null
            }

            YOUTUBE_PKG -> {
                if (BuiltInRuleKeys.YOUTUBE_SHORTS !in enabledKeys) return null
                val matched = lowerIds.any { id -> YOUTUBE_SHORTS_VIEW_ID_TOKENS.any { it in id } } ||
                    lowerSelected.any { it == "shorts" } ||
                    lowerDescs.any { it.contains("remix this short") || it.contains("subscribe to") && lowerIds.any { id -> "reel" in id } }
                if (matched) {
                    ShortFormDetectionResult(
                        packageName = pkg,
                        feedLabel = "YouTube Shorts",
                        reasonCode = BlockReasonCode.SHORTS_DETECTED,
                        matchedRuleKey = BuiltInRuleKeys.YOUTUBE_SHORTS
                    )
                } else null
            }

            else -> null
        }
    }

    private fun collectNodeSignals(
        node: AccessibilityNodeInfo,
        viewIds: MutableList<String>,
        descriptions: MutableList<String>,
        selectedLabels: MutableList<String>,
        depth: Int,
        maxNodes: Int
    ) {
        if (depth > 12 || viewIds.size + descriptions.size >= maxNodes) return

        node.viewIdResourceName?.let { if (it.isNotBlank()) viewIds.add(it) }
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val text = node.text?.toString()?.trim().orEmpty()
        if (desc.isNotEmpty()) descriptions.add(desc)
        if (node.isSelected) {
            if (desc.isNotEmpty()) selectedLabels.add(desc)
            if (text.isNotEmpty()) selectedLabels.add(text)
        }

        val childCount = node.childCount
        for (i in 0 until childCount) {
            val child = node.getChild(i) ?: continue
            collectNodeSignals(child, viewIds, descriptions, selectedLabels, depth + 1, maxNodes)
        }
    }
}
