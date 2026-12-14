package com.example.security

import android.view.accessibility.AccessibilityNodeInfo

data class UninstallGuardHit(
    val packageName: String,
    val matchedAction: String
)

/**
 * Pure, surgical Accessibility detector for STUDY LOCK's explicit opt-in Uninstall Guard.
 *
 * Safety & Transparency Guarantees:
 * - ONLY active when the user explicitly turns on Uninstall Restriction.
 * - NEVER blocks general Android Settings (Wi-Fi, Display, Battery, other apps, etc.).
 * - ONLY intercepts Package Installer or Android Settings screens that explicitly reference
 *   "Study Lock" (or its package name) alongside uninstall / force-stop / device-admin removal actions.
 */
object UninstallGuardDetector {

    private val PACKAGE_INSTALLER_PACKAGES = setOf(
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.samsung.android.packageinstaller",
        "com.miui.packageinstaller",
        "com.oplus.packageinstaller",
        "com.vivo.packageinstaller"
    )

    private val SETTINGS_PACKAGES = setOf(
        "com.android.settings",
        "com.miui.securitycenter",
        "com.coloros.safecenter",
        "com.oplus.safecenter",
        "com.samsung.android.lool"
    )

    private val APP_IDENTITY_TOKENS = listOf(
        "study lock",
        "studylock",
        "স্টাডি লক"
    )

    private val UNINSTALL_ACTION_TOKENS = listOf(
        "uninstall",
        "do you want to uninstall",
        "remove this app",
        "আনইনস্টল"
    )

    private val SETTINGS_TAMPER_ACTION_TOKENS = listOf(
        "uninstall",
        "force stop",
        "deactivate this device admin",
        "deactivate",
        "remove active admin",
        "আনইনস্টল",
        "ফোর্স স্টপ",
        "নিষ্ক্রিয়"
    )

    fun inspectRootNode(
        packageName: String,
        ownPackageName: String,
        rootNode: AccessibilityNodeInfo?,
        uninstallRestrictionEnabled: Boolean
    ): UninstallGuardHit? {
        if (!uninstallRestrictionEnabled || rootNode == null) return null
        val pkg = packageName.lowercase()
        if (pkg !in PACKAGE_INSTALLER_PACKAGES && pkg !in SETTINGS_PACKAGES) return null

        val visibleTexts = mutableListOf<String>()
        collectVisibleLabels(rootNode, visibleTexts, depth = 0)
        return detectFromSignals(
            packageName = pkg,
            ownPackageName = ownPackageName,
            visibleTexts = visibleTexts,
            uninstallRestrictionEnabled = uninstallRestrictionEnabled
        )
    }

    /**
     * Pure testable entry point (JVM unit-test friendly).
     */
    fun detectFromSignals(
        packageName: String,
        ownPackageName: String,
        visibleTexts: List<String>,
        uninstallRestrictionEnabled: Boolean
    ): UninstallGuardHit? {
        if (!uninstallRestrictionEnabled) return null
        val pkg = packageName.trim().lowercase()
        val isInstaller = pkg in PACKAGE_INSTALLER_PACKAGES
        val isSettings = pkg in SETTINGS_PACKAGES
        if (!isInstaller && !isSettings) return null

        val normalizedTexts = visibleTexts
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
        if (normalizedTexts.isEmpty()) return null

        val ownPkgLower = ownPackageName.trim().lowercase()
        val referencesStudyLock = normalizedTexts.any { text ->
            (ownPkgLower.isNotEmpty() && text.contains(ownPkgLower)) ||
                APP_IDENTITY_TOKENS.any { token -> text.contains(token) }
        }
        if (!referencesStudyLock) return null

        if (isInstaller) {
            val matched = UNINSTALL_ACTION_TOKENS.firstOrNull { token ->
                normalizedTexts.any { it.contains(token) }
            }
            if (matched != null) {
                return UninstallGuardHit(packageName = pkg, matchedAction = "uninstall_prompt")
            }
            return null
        }

        // Inside Settings: require explicit uninstall / force-stop / device-admin-deactivate action
        // while Study Lock is specifically shown on screen.
        val matchedSettingsAction = SETTINGS_TAMPER_ACTION_TOKENS.firstOrNull { token ->
            normalizedTexts.any { text ->
                text == token ||
                    text.startsWith("$token ") ||
                    text.contains("uninstall") ||
                    text.contains("force stop") ||
                    text.contains("deactivate") ||
                    text.contains("আনইনস্টল") ||
                    text.contains("ফোর্স স্টপ") ||
                    text.contains("নিষ্ক্রিয়")
            }
        }
        return if (matchedSettingsAction != null) {
            UninstallGuardHit(packageName = pkg, matchedAction = matchedSettingsAction)
        } else {
            null
        }
    }

    private fun collectVisibleLabels(
        node: AccessibilityNodeInfo?,
        out: MutableList<String>,
        depth: Int
    ) {
        if (node == null || depth > 6 || out.size >= 45) return
        // Skip password/editable fields strictly for privacy
        if (node.isPassword || node.isEditable) return

        node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() && it.length <= 120 }?.let { out.add(it) }
        node.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() && it.length <= 120 }?.let { out.add(it) }

        val childCount = node.childCount.coerceAtMost(12)
        for (i in 0 until childCount) {
            val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
            collectVisibleLabels(child, out, depth + 1)
        }
    }
}
