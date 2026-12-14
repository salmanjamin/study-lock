package com.example.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.BlockReasonCode
import com.example.data.local.BlockerRuleEntity
import com.example.data.local.BuiltInRuleKeys
import com.example.data.local.CustomRestrictionEntity
import com.example.data.local.EducationalWebsiteEntity
import com.example.data.local.SecurityEventSeverity
import com.example.data.local.SecurityEventType
import com.example.data.local.StudyLockDatabase
import com.example.data.preferences.ContentProtectionSettings
import com.example.data.preferences.SettingsDataStore
import com.example.data.repository.StudyLockRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "StudyLockVpnService"
private const val VPN_CHANNEL_ID = "study_lock_vpn_status"
private const val VPN_NOTIFICATION_ID = 4101
private const val VIRTUAL_TUN_ADDRESS = "10.10.0.1"
private const val VIRTUAL_DNS_ADDRESS = "10.10.0.2"
private const val UPSTREAM_DNS_STANDARD = "1.1.1.1"
private const val UPSTREAM_DNS_MALWARE = "1.1.1.2"
private const val UPSTREAM_DNS_FAMILY = "1.1.1.3"
private const val DOMAIN_LOG_DEBOUNCE_MS = 10_000L

/**
 * Privacy-friendly, 100% local on-device VPN DNS Filter.
 *
 * Only routes DNS queries destined to 10.10.0.2/32 through the local TUN interface.
 * Regular internet traffic bypasses the VPN so battery and browsing speed stay unaffected.
 * Enforces:
 * - Educational Website Whitelist (always allowed)
 * - Custom Website Blacklist & AI Website Restrictions
 * - Adult Website Protection
 */
class StudyLockVpnService : VpnService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tunInterface: ParcelFileDescriptor? = null
    private var packetLoopJob: Job? = null
    private var policyObserverJob: Job? = null

    private lateinit var repository: StudyLockRepository

    @Volatile
    private var cachedRules: List<BlockerRuleEntity> = emptyList()

    @Volatile
    private var cachedRestrictions: List<CustomRestrictionEntity> = emptyList()

    @Volatile
    private var cachedEduWebsites: List<EducationalWebsiteEntity> = emptyList()

    @Volatile
    private var cachedContentSettings: ContentProtectionSettings = ContentProtectionSettings()

    private val lastLoggedDomainMillis = ConcurrentHashMap<String, Long>()

    override fun onCreate() {
        super.onCreate()
        val db = StudyLockDatabase.getInstance(applicationContext)
        repository = StudyLockRepository(
            blockerRuleDao = db.blockerRuleDao(),
            focusSessionDao = db.focusSessionDao(),
            scheduleDao = db.scheduleDao(),
            customRestrictionDao = db.customRestrictionDao(),
            educationalAppDao = db.educationalAppDao(),
            blockedAttemptDao = db.blockedAttemptDao(),
            educationalWebsiteDao = db.educationalWebsiteDao(),
            securityEventDao = db.securityEventDao(),
            settingsDataStore = SettingsDataStore(applicationContext)
        )
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopVpnTunnel(userInitiated = true)
                return START_NOT_STICKY
            }
            else -> {
                startVpnTunnel()
                return START_STICKY
            }
        }
    }

    private fun startVpnTunnel() {
        if (tunInterface != null && packetLoopJob?.isActive == true) {
            _isRunning.value = true
            return
        }

        val notification = buildForegroundNotification()
        val fgStarted = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    VPN_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(VPN_NOTIFICATION_ID, notification)
            }
            true
        }.getOrElse { e ->
            Log.w(TAG, "Unable to enter foreground for Local VPN (background restriction): ${e.message}")
            false
        }

        if (!fgStarted) {
            _isRunning.value = false
            stopSelf()
            return
        }

        val builder = Builder()
            .setSession("Study Lock Local DNS Filter")
            .setMtu(1500)
            .addAddress(VIRTUAL_TUN_ADDRESS, 32)
            .addDnsServer(VIRTUAL_DNS_ADDRESS)
            // Route ONLY our virtual DNS endpoint so regular app traffic is never slowed or proxied
            .addRoute(VIRTUAL_DNS_ADDRESS, 32)

        runCatching { builder.addDisallowedApplication(packageName) }

        val pfd = runCatching { builder.establish() }.getOrNull()
        if (pfd == null) {
            Log.e(TAG, "Failed to establish local VPN TUN interface (consent missing or revoked).")
            _isRunning.value = false
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        tunInterface = pfd
        _isRunning.value = true

        serviceScope.launch {
            runCatching { repository.ensureBuiltInRulesSeeded() }
            repository.setVpnDesiredActive(true)
            repository.recordSecurityEvent(
                eventType = SecurityEventType.VPN_STARTED,
                title = "Local DNS Filter Active",
                details = "On-device website & adult domain filtering started locally.",
                severity = SecurityEventSeverity.INFO
            )
        }

        observePolicies()
        startPacketLoop(pfd)
    }

    private fun observePolicies() {
        policyObserverJob?.cancel()
        policyObserverJob = serviceScope.launch {
            combine(
                repository.blockerRules,
                repository.customRestrictions,
                repository.educationalWebsites,
                repository.userPreferences
            ) { rules, restrictions, eduSites, prefs ->
                VpnPolicySnapshot(rules, restrictions, eduSites, prefs.contentProtection)
            }.collect { snap ->
                cachedRules = snap.rules
                cachedRestrictions = snap.restrictions
                cachedEduWebsites = snap.eduSites
                cachedContentSettings = snap.contentSettings
            }
        }
    }

    private fun startPacketLoop(pfd: ParcelFileDescriptor) {
        packetLoopJob?.cancel()
        packetLoopJob = serviceScope.launch {
            val input = FileInputStream(pfd.fileDescriptor)
            val output = FileOutputStream(pfd.fileDescriptor)
            val buffer = ByteArray(32767)

            try {
                while (isActive && tunInterface != null) {
                    val bytesRead = input.read(buffer)
                    if (bytesRead <= 0) continue

                    val request = DnsPacketParser.parseIpv4UdpDnsRequest(buffer, bytesRead) ?: continue
                    val settings = cachedContentSettings
                    val decision = DnsFilterEngine.evaluateDomain(
                        rawDomain = request.domain,
                        blockerRules = cachedRules,
                        customRestrictions = cachedRestrictions,
                        educationalWebsites = cachedEduWebsites,
                        safeBrowsingEnabled = settings.safeBrowsingEnabled,
                        educationalExceptionsEnabled = settings.educationalExceptionsEnabled
                    )

                    val dnsReplyPayload: ByteArray? = when (decision) {
                        is DnsFilterDecision.Blocked -> {
                            logBlockedDomain(decision)
                            DnsPacketParser.buildNxDomainDnsPayload(request.dnsPayload)
                        }
                        DnsFilterDecision.Allowed -> {
                            // Privacy guarantee: allowed domains are NEVER logged or stored
                            forwardDnsQueryUpstream(request.dnsPayload)
                        }
                    }

                    if (dnsReplyPayload != null) {
                        val replyPacket = DnsPacketParser.buildIpv4UdpResponsePacket(
                            request = request,
                            dnsResponsePayload = dnsReplyPayload
                        )
                        synchronized(output) {
                            output.write(replyPacket)
                        }
                    }
                }
            } catch (e: Exception) {
                if (isActive) {
                    Log.w(TAG, "Local DNS packet loop exited: ${e.message}")
                }
            }
        }
    }

    private fun forwardDnsQueryUpstream(dnsQuery: ByteArray): ByteArray? {
        val adultFilterActive = cachedRules.any {
            it.ruleKey == BuiltInRuleKeys.ADULT_PROTECTION && it.isEnabled
        }
        val safeBrowsingActive = cachedContentSettings.safeBrowsingEnabled
        val upstreamIp = when {
            adultFilterActive -> UPSTREAM_DNS_FAMILY
            safeBrowsingActive -> UPSTREAM_DNS_MALWARE
            else -> UPSTREAM_DNS_STANDARD
        }

        return runCatching {
            DatagramSocket().use { socket ->
                protect(socket)
                socket.soTimeout = 3_000
                val address = InetAddress.getByName(upstreamIp)
                val outPacket = DatagramPacket(dnsQuery, dnsQuery.size, address, 53)
                socket.send(outPacket)

                val recvBuf = ByteArray(2048)
                val inPacket = DatagramPacket(recvBuf, recvBuf.size)
                socket.receive(inPacket)
                recvBuf.copyOf(inPacket.length)
            }
        }.getOrNull()
    }

    private fun logBlockedDomain(blocked: DnsFilterDecision.Blocked) {
        val now = System.currentTimeMillis()
        val debounceKey = "${blocked.reasonCode}:${blocked.ruleTitle}"
        val prev = lastLoggedDomainMillis[debounceKey] ?: 0L
        if (now - prev < DOMAIN_LOG_DEBOUNCE_MS) return
        lastLoggedDomainMillis[debounceKey] = now

        // Privacy-friendly label: never store user browsing history or raw visited URLs
        val privacySafeLabel = when (blocked.reasonCode) {
            BlockReasonCode.ADULT_SITE_BLOCKED -> "Adult Content Filter"
            BlockReasonCode.SAFE_BROWSING_BLOCKED -> "Safe Browsing Filter"
            else -> blocked.ruleTitle.ifBlank { "Blacklisted Website" }
        }

        serviceScope.launch {
            runCatching {
                repository.recordBlockedAttempt(
                    packageName = "dns:filter",
                    appLabel = privacySafeLabel,
                    blockReason = blocked.reasonCode,
                    ruleTitle = blocked.ruleTitle,
                    matchedRuleKey = blocked.matchedRuleKey
                )
            }
        }
    }

    private data class VpnPolicySnapshot(
        val rules: List<BlockerRuleEntity>,
        val restrictions: List<CustomRestrictionEntity>,
        val eduSites: List<EducationalWebsiteEntity>,
        val contentSettings: ContentProtectionSettings
    )

    private fun stopVpnTunnel(userInitiated: Boolean) {
        packetLoopJob?.cancel()
        policyObserverJob?.cancel()
        runCatching { tunInterface?.close() }
        tunInterface = null
        _isRunning.value = false

        serviceScope.launch {
            if (userInitiated) {
                repository.setVpnDesiredActive(false)
            }
            repository.recordSecurityEvent(
                eventType = SecurityEventType.VPN_STOPPED,
                title = "Local DNS Filter Stopped",
                details = if (userInitiated) {
                    "Local website filtering VPN was turned off."
                } else {
                    "Local website filtering VPN was revoked or disconnected by the system."
                },
                severity = if (userInitiated) SecurityEventSeverity.INFO else SecurityEventSeverity.WARNING
            )
        }

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onRevoke() {
        super.onRevoke()
        stopVpnTunnel(userInitiated = false)
    }

    override fun onDestroy() {
        packetLoopJob?.cancel()
        policyObserverJob?.cancel()
        runCatching { tunInterface?.close() }
        tunInterface = null
        _isRunning.value = false
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                VPN_CHANNEL_ID,
                "Study Lock Local DNS Protection",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Persistent indicator while local on-device website filtering is active."
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildForegroundNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingOpen = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, VPN_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_shield)
            .setContentTitle("Study Lock DNS Filter Active")
            .setContentText("Privacy-friendly local website & adult filtering running on-device.")
            .setOngoing(true)
            .setContentIntent(pendingOpen)
            .build()
    }

    companion object {
        const val ACTION_START = "com.example.vpn.ACTION_START_LOCAL_DNS"
        const val ACTION_STOP = "com.example.vpn.ACTION_STOP_LOCAL_DNS"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context): Boolean = runCatching {
            val intent = Intent(context, StudyLockVpnService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
            true
        }.getOrElse { e ->
            Log.w(TAG, "Could not start StudyLockVpnService: ${e.message}")
            false
        }

        fun stop(context: Context) {
            if (!_isRunning.value) return
            runCatching {
                val intent = Intent(context, StudyLockVpnService::class.java).apply {
                    action = ACTION_STOP
                }
                context.startService(intent)
            }.onFailure { e ->
                Log.w(TAG, "Could not send stop intent to StudyLockVpnService: ${e.message}")
                _isRunning.value = false
            }
        }
    }
}
