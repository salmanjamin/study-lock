package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

object SecurityEventType {
    const val ACCESSIBILITY_DISABLED = "ACCESSIBILITY_DISABLED"
    const val USAGE_ACCESS_REVOKED = "USAGE_ACCESS_REVOKED"
    const val VPN_STOPPED = "VPN_STOPPED"
    const val VPN_STARTED = "VPN_STARTED"
    const val BOOT_RESTORED = "BOOT_RESTORED"
    const val STRICT_MODE_CHANGED = "STRICT_MODE_CHANGED"
    const val PIN_CHANGED = "PIN_CHANGED"
    const val EMERGENCY_RECOVERY_USED = "EMERGENCY_RECOVERY_USED"
    const val RESTRICTION_CHANGED = "RESTRICTION_CHANGED"
    const val UNINSTALL_ATTEMPT = "UNINSTALL_ATTEMPT"
    const val UNINSTALL_RESTRICTION_CHANGED = "UNINSTALL_RESTRICTION_CHANGED"
}

object SecurityEventSeverity {
    const val INFO = "INFO"
    const val WARNING = "WARNING"
    const val CRITICAL = "CRITICAL"
}

@Entity(tableName = "security_events")
data class SecurityEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventType: String,
    val title: String,
    val details: String,
    val severity: String = SecurityEventSeverity.INFO,
    val timestampMillis: Long = System.currentTimeMillis()
)
