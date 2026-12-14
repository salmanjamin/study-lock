package com.example

import com.example.ai.ConflictSeverity
import com.example.ai.KnownAppCatalog
import com.example.ai.RestrictionConflictDetector
import com.example.ai.RestrictionDraft
import com.example.ai.RestrictionValidator
import com.example.blocker.AppBlockingEvaluator
import com.example.blocker.BlockDecision
import com.example.blocker.ShortFormFeedDetector
import com.example.content.ContentLimitEvaluation
import com.example.content.ContentProtectionEngine
import com.example.content.ContentWarningType
import com.example.content.ContinuousWatchTracker
import com.example.data.local.BlockReasonCode
import com.example.data.local.BlockedAttemptEntity
import com.example.data.local.BlockerRuleEntity
import com.example.data.local.BlockerRuleType
import com.example.data.local.BuiltInRuleKeys
import com.example.data.local.CustomRestrictionEntity
import com.example.data.local.CustomRestrictionType
import com.example.data.local.EducationalWebsiteEntity
import com.example.data.local.ScheduleEntity
import com.example.data.preferences.ActiveAppRegainPass
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.ContentProtectionSettings
import com.example.data.preferences.PersistedFocusSession
import com.example.data.preferences.PinAttemptGuard
import com.example.data.preferences.PinSecurityHelper
import com.example.data.preferences.TimeRegainCalculator
import com.example.data.repository.StudyLockRepository
import com.example.security.UninstallGuardDetector
import com.example.system.ScheduleEvaluator
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.BengaliStrings
import com.example.ui.i18n.EnglishStrings
import com.example.vpn.DnsFilterDecision
import com.example.vpn.DnsFilterEngine
import com.example.vpn.DnsPacketParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ExampleUnitTest {

    @Test
    fun pinSecurityHelper_verifiesSaltedHashesAccurately() {
        val salt = PinSecurityHelper.generateSalt()
        val hash = PinSecurityHelper.hashSecret("4829", salt)
        assertTrue(PinSecurityHelper.verifySecret("4829", hash, salt))
        assertFalse(PinSecurityHelper.verifySecret("1234", hash, salt))
        assertFalse(PinSecurityHelper.verifySecret("4829", null, salt))
    }

    @Test
    fun domainNormalizer_cleansAndValidatesHostnames() {
        assertEquals("reddit.com", StudyLockRepository.normalizeDomain("https://www.reddit.com/r/study"))
        assertEquals("youtube.com", StudyLockRepository.normalizeDomain("  YouTube.com  "))
        assertNull(StudyLockRepository.normalizeDomain("not a domain"))
        assertNull(StudyLockRepository.normalizeDomain("javascript:alert(1)"))
    }

    @Test
    fun scheduleEvaluator_handlesDaytimeAndOvernightWindows() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 21)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
        }
        val daytime = ScheduleEntity(
            title = "Evening Study",
            startHour = 20,
            startMinute = 0,
            endHour = 22,
            endMinute = 0,
            isDaily = true,
            isEnabled = true
        )
        val overnight = ScheduleEntity(
            title = "Night Lock",
            startHour = 21,
            startMinute = 0,
            endHour = 6,
            endMinute = 0,
            isDaily = true,
            isEnabled = true
        )
        assertTrue(ScheduleEvaluator.isScheduleActiveNow(daytime, cal.timeInMillis))
        assertTrue(ScheduleEvaluator.isScheduleActiveNow(overnight, cal.timeInMillis))
    }

    @Test
    fun restrictionValidator_canonicalizesBengaliTargetsAndRejectsUnsupportedTypes() {
        val validDraft = RestrictionDraft(
            title = "৩০ দিনের ইনস্টাগ্রাম লক",
            originalCommand = "আগামী ৩০ দিনের জন্য Instagram বন্ধ করো।",
            restrictionType = CustomRestrictionType.BLOCK_FOR_DURATION,
            targets = listOf("ইনস্টাগ্রাম", "ফেসবুক"),
            durationDays = 30,
            strictModeRequired = true
        )
        val validated = RestrictionValidator.validate(validDraft, AppLanguage.BN)
        assertTrue(validated.isValid)
        assertNotNull(validated.sanitizedDraft)
        assertEquals(listOf("Instagram", "Facebook"), validated.sanitizedDraft?.targets)
        assertEquals(30, validated.sanitizedDraft?.durationDays)

        val invalidTypeDraft = validDraft.copy(restrictionType = "RUN_SHELL_SCRIPT")
        val rejected = RestrictionValidator.validate(invalidTypeDraft, AppLanguage.EN)
        assertFalse(rejected.isValid)
    }

    @Test
    fun conflictDetector_detectsFullBlockVsDailyLimitAndOvernightScheduleOverlaps() {
        val existingBlock = CustomRestrictionEntity(
            id = 1L,
            title = "Block YouTube 7 days",
            originalCommand = "Lock YouTube for 7 days",
            restrictionType = CustomRestrictionType.BLOCK_FOR_DURATION,
            targetsCsv = "YouTube",
            durationDays = 7,
            isEnabled = true
        )
        val dailyLimitCandidate = RestrictionDraft(
            title = "YouTube 20m daily",
            originalCommand = "প্রতিদিন YouTube ২০ মিনিটের বেশি চালাতে পারব না।",
            restrictionType = CustomRestrictionType.DAILY_USAGE_LIMIT,
            targets = listOf("YouTube"),
            dailyLimitMinutes = 20
        )
        val conflicts = RestrictionConflictDetector.detectConflicts(
            candidate = dailyLimitCandidate,
            existingRestrictions = listOf(existingBlock),
            existingSchedules = emptyList()
        )
        assertTrue(conflicts.any { it.severity == ConflictSeverity.CONFLICT })

        // Overnight schedule overlap check (22:00-06:00 vs 23:00-02:00)
        assertTrue(
            RestrictionConflictDetector.timeWindowsOverlap(
                22, 0, 6, 0,
                23, 0, 2, 0
            )
        )
        assertFalse(
            RestrictionConflictDetector.timeWindowsOverlap(
                22, 0, 6, 0,
                9, 0, 12, 0
            )
        )

        // Bengali catalog resolution check
        assertEquals(listOf("com.google.android.youtube"), KnownAppCatalog.resolvePackageNames("ইউটিউব"))
        assertTrue(KnownAppCatalog.resolvePackageNames("সোশ্যাল মিডিয়া").contains("com.instagram.android"))
    }

    @Test
    fun appBlockingEvaluator_blocksSelectedAppsAndGamesAndExemptsEducationalWhitelist() {
        val ownPkg = "com.aistudio.studylock.qvmxkr"
        val customInstagram = BlockerRuleEntity(
            id = 10L,
            ruleKey = "custom_app_com.instagram.android",
            ruleType = BlockerRuleType.CUSTOM_APP,
            label = "Instagram",
            target = "com.instagram.android",
            isEnabled = true
        )
        val gamesCategory = BlockerRuleEntity(
            id = 11L,
            ruleKey = BuiltInRuleKeys.GAMES,
            ruleType = BlockerRuleType.APP_CATEGORY,
            label = "Games",
            target = "category:games",
            isEnabled = true
        )

        // 1. Selected Instagram is blocked
        val igDecision = AppBlockingEvaluator.evaluateForegroundApp(
            foregroundPackage = "com.instagram.android",
            ownPackageName = ownPkg,
            blockerRules = listOf(customInstagram, gamesCategory),
            schedules = emptyList(),
            customRestrictions = emptyList(),
            educationalWhitelistPackages = setOf("org.khanacademy.android"),
            todayUsageByPackage = emptyMap()
        )
        assertTrue(igDecision is BlockDecision.Blocked)
        assertEquals(BlockReasonCode.APP_BLOCKED, (igDecision as BlockDecision.Blocked).reasonCode)

        // 2. Game package is blocked when Games category enabled
        val gameDecision = AppBlockingEvaluator.evaluateForegroundApp(
            foregroundPackage = "com.tencent.ig",
            ownPackageName = ownPkg,
            blockerRules = listOf(gamesCategory),
            schedules = emptyList(),
            customRestrictions = emptyList(),
            educationalWhitelistPackages = setOf("org.khanacademy.android"),
            todayUsageByPackage = emptyMap()
        )
        assertTrue(gameDecision is BlockDecision.Blocked)

        // 3. Educational Whitelist exempts Khan Academy EVEN in ALLOW_ONLY_CATEGORY mode
        val allowOnlyRule = CustomRestrictionEntity(
            id = 20L,
            title = "Educational Apps Only",
            originalCommand = "শুধু Educational Apps চালু রাখো।",
            restrictionType = CustomRestrictionType.ALLOW_ONLY_CATEGORY,
            targetsCsv = "Educational Apps",
            isEnabled = true
        )
        val khanDecision = AppBlockingEvaluator.evaluateForegroundApp(
            foregroundPackage = "org.khanacademy.android",
            ownPackageName = ownPkg,
            blockerRules = emptyList(),
            schedules = emptyList(),
            customRestrictions = listOf(allowOnlyRule),
            educationalWhitelistPackages = setOf("org.khanacademy.android"),
            todayUsageByPackage = emptyMap()
        )
        assertEquals(BlockDecision.Allowed, khanDecision)

        // 4. Non-whitelisted Facebook is blocked in ALLOW_ONLY_CATEGORY mode
        val fbDecision = AppBlockingEvaluator.evaluateForegroundApp(
            foregroundPackage = "com.facebook.katana",
            ownPackageName = ownPkg,
            blockerRules = emptyList(),
            schedules = emptyList(),
            customRestrictions = listOf(allowOnlyRule),
            educationalWhitelistPackages = setOf("org.khanacademy.android"),
            todayUsageByPackage = emptyMap()
        )
        assertTrue(fbDecision is BlockDecision.Blocked)
        assertEquals(BlockReasonCode.ALLOW_ONLY_EDU, (fbDecision as BlockDecision.Blocked).reasonCode)

        // 5. System essential & Study Lock itself are never blocked
        val selfDecision = AppBlockingEvaluator.evaluateForegroundApp(
            foregroundPackage = ownPkg,
            ownPackageName = ownPkg,
            blockerRules = emptyList(),
            schedules = emptyList(),
            customRestrictions = listOf(allowOnlyRule),
            educationalWhitelistPackages = emptySet(),
            todayUsageByPackage = emptyMap()
        )
        assertEquals(BlockDecision.Allowed, selfDecision)
        assertEquals(
            BlockDecision.Allowed,
            AppBlockingEvaluator.evaluateForegroundApp(
                foregroundPackage = "com.android.settings",
                ownPackageName = ownPkg,
                blockerRules = emptyList(),
                schedules = emptyList(),
                customRestrictions = listOf(allowOnlyRule),
                educationalWhitelistPackages = emptySet(),
                todayUsageByPackage = emptyMap()
            )
        )
    }

    @Test
    fun appBlockingEvaluator_enforcesScheduledLockAndDailyUsageLimit() {
        val ownPkg = "com.aistudio.studylock.qvmxkr"
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 15)
            set(Calendar.SECOND, 0)
        }
        val nightSchedule = ScheduleEntity(
            id = 5L,
            title = "Night Study Lock",
            startHour = 22,
            startMinute = 0,
            endHour = 6,
            endMinute = 0,
            isDaily = true,
            isEnabled = true
        )

        val scheduledDecision = AppBlockingEvaluator.evaluateForegroundApp(
            foregroundPackage = "com.google.android.youtube",
            ownPackageName = ownPkg,
            blockerRules = emptyList(),
            schedules = listOf(nightSchedule),
            customRestrictions = emptyList(),
            educationalWhitelistPackages = emptySet(),
            todayUsageByPackage = emptyMap(),
            nowMillis = cal.timeInMillis
        )
        assertTrue(scheduledDecision is BlockDecision.Blocked)
        assertEquals(BlockReasonCode.SCHEDULED_LOCK, (scheduledDecision as BlockDecision.Blocked).reasonCode)

        val dailyLimitRule = CustomRestrictionEntity(
            id = 6L,
            title = "YouTube 20m limit",
            originalCommand = "Limit YouTube to 20 minutes daily",
            restrictionType = CustomRestrictionType.DAILY_USAGE_LIMIT,
            targetsCsv = "YouTube",
            dailyLimitMinutes = 20,
            isEnabled = true
        )
        val underLimit = AppBlockingEvaluator.evaluateForegroundApp(
            foregroundPackage = "com.google.android.youtube",
            ownPackageName = ownPkg,
            blockerRules = emptyList(),
            schedules = emptyList(),
            customRestrictions = listOf(dailyLimitRule),
            educationalWhitelistPackages = emptySet(),
            todayUsageByPackage = mapOf("com.google.android.youtube" to 12)
        )
        assertEquals(BlockDecision.Allowed, underLimit)

        val overLimit = AppBlockingEvaluator.evaluateForegroundApp(
            foregroundPackage = "com.google.android.youtube",
            ownPackageName = ownPkg,
            blockerRules = emptyList(),
            schedules = emptyList(),
            customRestrictions = listOf(dailyLimitRule),
            educationalWhitelistPackages = emptySet(),
            todayUsageByPackage = mapOf("com.google.android.youtube" to 22)
        )
        assertTrue(overLimit is BlockDecision.Blocked)
        assertEquals(BlockReasonCode.DAILY_LIMIT_REACHED, (overLimit as BlockDecision.Blocked).reasonCode)
    }

    @Test
    fun shortFormFeedDetector_detectsSupportedReelsAndShortsSignalsOnlyWhenEnabled() {
        val enabledRules = listOf(
            BlockerRuleEntity(
                ruleKey = BuiltInRuleKeys.INSTAGRAM_REELS,
                ruleType = BlockerRuleType.SHORT_FORM,
                label = "Instagram Reels",
                target = "com.instagram.android",
                isEnabled = true
            ),
            BlockerRuleEntity(
                ruleKey = BuiltInRuleKeys.FACEBOOK_REELS,
                ruleType = BlockerRuleType.SHORT_FORM,
                label = "Facebook Reels",
                target = "com.facebook.katana",
                isEnabled = true
            ),
            BlockerRuleEntity(
                ruleKey = BuiltInRuleKeys.YOUTUBE_SHORTS,
                ruleType = BlockerRuleType.SHORT_FORM,
                label = "YouTube Shorts",
                target = "com.google.android.youtube",
                isEnabled = true
            )
        )

        val igReels = ShortFormFeedDetector.detectFromSignals(
            packageName = "com.instagram.android",
            viewIds = listOf("com.instagram.android:id/clips_viewer_view_pager"),
            contentDescriptions = emptyList(),
            selectedLabels = emptyList(),
            blockerRules = enabledRules
        )
        assertNotNull(igReels)
        assertEquals(BlockReasonCode.REELS_DETECTED, igReels?.reasonCode)

        val fbReels = ShortFormFeedDetector.detectFromSignals(
            packageName = "com.facebook.katana",
            viewIds = emptyList(),
            contentDescriptions = listOf("Reels player"),
            selectedLabels = emptyList(),
            blockerRules = enabledRules
        )
        assertNotNull(fbReels)
        assertEquals(BlockReasonCode.REELS_DETECTED, fbReels?.reasonCode)

        val ytShorts = ShortFormFeedDetector.detectFromSignals(
            packageName = "com.google.android.youtube",
            viewIds = listOf("com.google.android.youtube:id/reel_recycler"),
            contentDescriptions = emptyList(),
            selectedLabels = listOf("Shorts"),
            blockerRules = enabledRules
        )
        assertNotNull(ytShorts)
        assertEquals(BlockReasonCode.SHORTS_DETECTED, ytShorts?.reasonCode)

        // Normal YouTube home feed should NOT trigger Shorts detection
        val ytHome = ShortFormFeedDetector.detectFromSignals(
            packageName = "com.google.android.youtube",
            viewIds = listOf("com.google.android.youtube:id/results"),
            contentDescriptions = listOf("Home"),
            selectedLabels = listOf("Home"),
            blockerRules = enabledRules
        )
        assertNull(ytHome)

        // Disabled rule must NOT detect
        val disabledRules = enabledRules.map { it.copy(isEnabled = false) }
        val disabledIg = ShortFormFeedDetector.detectFromSignals(
            packageName = "com.instagram.android",
            viewIds = listOf("com.instagram.android:id/clips_viewer_view_pager"),
            contentDescriptions = emptyList(),
            selectedLabels = emptyList(),
            blockerRules = disabledRules
        )
        assertNull(disabledIg)
    }

    @Test
    fun dnsFilterEngine_prioritizesEducationalWhitelistAndBlocksBlacklistAndAdultSites() {
        val adultRule = BlockerRuleEntity(
            id = 1L,
            ruleKey = BuiltInRuleKeys.ADULT_PROTECTION,
            ruleType = BlockerRuleType.ADULT_FILTER,
            label = "Adult Website Protection",
            target = "category:adult",
            isEnabled = true
        )
        val redditBlacklist = BlockerRuleEntity(
            id = 2L,
            ruleKey = "website_reddit.com",
            ruleType = BlockerRuleType.WEBSITE,
            label = "reddit.com",
            target = "reddit.com",
            isEnabled = true
        )
        val eduWhitelisted = listOf(
            EducationalWebsiteEntity(id = 1L, domain = "wikipedia.org", label = "Wikipedia"),
            EducationalWebsiteEntity(id = 2L, domain = "khanacademy.org", label = "Khan Academy")
        )

        // 1. Educational website & subdomain always allowed
        assertEquals(
            DnsFilterDecision.Allowed,
            DnsFilterEngine.evaluateDomain("en.wikipedia.org", listOf(adultRule, redditBlacklist), emptyList(), eduWhitelisted)
        )

        // 2. Custom website blacklist blocks domain and subdomains
        val redditDecision = DnsFilterEngine.evaluateDomain("old.reddit.com", listOf(adultRule, redditBlacklist), emptyList(), eduWhitelisted)
        assertTrue(redditDecision is DnsFilterDecision.Blocked)
        assertEquals(BlockReasonCode.WEBSITE_BLOCKED, (redditDecision as DnsFilterDecision.Blocked).reasonCode)

        // 3. Adult filter blocks known adult domains when enabled
        val adultDecision = DnsFilterEngine.evaluateDomain("www.pornhub.com", listOf(adultRule), emptyList(), eduWhitelisted)
        assertTrue(adultDecision is DnsFilterDecision.Blocked)
        assertEquals(BlockReasonCode.ADULT_SITE_BLOCKED, (adultDecision as DnsFilterDecision.Blocked).reasonCode)

        // 4. Adult filter does NOT block when disabled
        val adultDisabled = adultRule.copy(isEnabled = false)
        assertEquals(
            DnsFilterDecision.Allowed,
            DnsFilterEngine.evaluateDomain("www.pornhub.com", listOf(adultDisabled), emptyList(), eduWhitelisted)
        )
    }

    @Test
    fun dnsPacketParser_parsesIpv4UdpQueryAndBuildsValidNxDomainReply() {
        // Construct a minimal valid DNS query payload for "pornhub.com"
        val dnsQuery = byteArrayOf(
            0x12, 0x34, // Transaction ID
            0x01, 0x00, // Standard query with RD=1
            0x00, 0x01, // QDCOUNT = 1
            0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
            7, 'p'.code.toByte(), 'o'.code.toByte(), 'r'.code.toByte(), 'n'.code.toByte(),
            'h'.code.toByte(), 'u'.code.toByte(), 'b'.code.toByte(),
            3, 'c'.code.toByte(), 'o'.code.toByte(), 'm'.code.toByte(),
            0, // Root label
            0x00, 0x01, // QTYPE = A
            0x00, 0x01  // QCLASS = IN
        )
        val udpLen = 8 + dnsQuery.size
        val totalLen = 20 + udpLen
        val packet = ByteArray(totalLen)
        // IPv4 Header (20 bytes)
        packet[0] = 0x45.toByte()
        packet[2] = ((totalLen ushr 8) and 0xFF).toByte()
        packet[3] = (totalLen and 0xFF).toByte()
        packet[8] = 64 // TTL
        packet[9] = 17 // UDP
        // Source IP 10.10.0.1 -> Dest IP 10.10.0.2
        packet[12] = 10; packet[13] = 10; packet[14] = 0; packet[15] = 1
        packet[16] = 10; packet[17] = 10; packet[18] = 0; packet[19] = 2
        // UDP Header: srcPort 54321, dstPort 53
        packet[20] = (54321 ushr 8).toByte()
        packet[21] = (54321 and 0xFF).toByte()
        packet[22] = 0
        packet[23] = 53
        packet[24] = ((udpLen ushr 8) and 0xFF).toByte()
        packet[25] = (udpLen and 0xFF).toByte()
        System.arraycopy(dnsQuery, 0, packet, 28, dnsQuery.size)

        val parsed = DnsPacketParser.parseIpv4UdpDnsRequest(packet, packet.size)
        assertNotNull(parsed)
        assertEquals("pornhub.com", parsed!!.domain)
        assertEquals(54321, parsed.sourcePort)
        assertEquals(53, parsed.destPort)

        val nxDns = DnsPacketParser.buildNxDomainDnsPayload(parsed.dnsPayload)
        // QR bit (0x80) set and RCODE = 3 (NXDOMAIN)
        assertEquals(0x80, nxDns[2].toInt() and 0x80)
        assertEquals(3, nxDns[3].toInt() and 0x0F)

        val replyPacket = DnsPacketParser.buildIpv4UdpResponsePacket(parsed, nxDns)
        // Source & Dest IPs swapped (10.10.0.2 -> 10.10.0.1)
        assertEquals(2, replyPacket[15].toInt() and 0xFF)
        assertEquals(1, replyPacket[19].toInt() and 0xFF)
        // Source & Dest ports swapped (53 -> 54321)
        val replySrcPort = ((replyPacket[20].toInt() and 0xFF) shl 8) or (replyPacket[21].toInt() and 0xFF)
        val replyDstPort = ((replyPacket[22].toInt() and 0xFF) shl 8) or (replyPacket[23].toInt() and 0xFF)
        assertEquals(53, replySrcPort)
        assertEquals(54321, replyDstPort)
    }

    @Test
    fun appBlockingEvaluator_protectsActiveFocusSessionWhileAllowingEduAppsAndSettings() {
        val ownPkg = "com.aistudio.studylock.qvmxkr"

        // During an active Focus Session, distracting apps like Instagram are blocked even without manual rules
        val igDuringFocus = AppBlockingEvaluator.evaluateForegroundApp(
            foregroundPackage = "com.instagram.android",
            ownPackageName = ownPkg,
            blockerRules = emptyList(),
            schedules = emptyList(),
            customRestrictions = emptyList(),
            educationalWhitelistPackages = setOf("org.khanacademy.android"),
            todayUsageByPackage = emptyMap(),
            isFocusSessionActive = true
        )
        assertTrue(igDuringFocus is BlockDecision.Blocked)
        assertEquals(BlockReasonCode.ACTIVE_FOCUS_SESSION, (igDuringFocus as BlockDecision.Blocked).reasonCode)

        // Educational whitelist app stays allowed during Focus Session
        val eduDuringFocus = AppBlockingEvaluator.evaluateForegroundApp(
            foregroundPackage = "org.khanacademy.android",
            ownPackageName = ownPkg,
            blockerRules = emptyList(),
            schedules = emptyList(),
            customRestrictions = emptyList(),
            educationalWhitelistPackages = setOf("org.khanacademy.android"),
            todayUsageByPackage = emptyMap(),
            isFocusSessionActive = true
        )
        assertEquals(BlockDecision.Allowed, eduDuringFocus)

        // Android Settings is NEVER secretly blocked
        val settingsDuringFocus = AppBlockingEvaluator.evaluateForegroundApp(
            foregroundPackage = "com.android.settings",
            ownPackageName = ownPkg,
            blockerRules = emptyList(),
            schedules = emptyList(),
            customRestrictions = emptyList(),
            educationalWhitelistPackages = setOf("org.khanacademy.android"),
            todayUsageByPackage = emptyMap(),
            isFocusSessionActive = true
        )
        assertEquals(BlockDecision.Allowed, settingsDuringFocus)
    }

    @Test
    fun dnsFilterEngine_enforcesSafeBrowsingAndRespectsEducationalExceptionsToggle() {
        val eduWhitelist = listOf(
            EducationalWebsiteEntity(id = 1L, domain = "malware.testing.google.test", label = "Security Lab")
        )
        val blacklistRule = BlockerRuleEntity(
            id = 99L,
            ruleKey = "website_khanacademy.org",
            ruleType = BlockerRuleType.WEBSITE,
            label = "khanacademy.org",
            target = "khanacademy.org",
            isEnabled = true
        )

        // 1. Safe Browsing blocks known unsafe / suspicious scam domains when enabled
        val malwareBlocked = DnsFilterEngine.evaluateDomain(
            rawDomain = "malware.testing.google.test",
            blockerRules = emptyList(),
            customRestrictions = emptyList(),
            educationalWebsites = emptyList(),
            safeBrowsingEnabled = true
        )
        assertTrue(malwareBlocked is DnsFilterDecision.Blocked)
        assertEquals(BlockReasonCode.SAFE_BROWSING_BLOCKED, (malwareBlocked as DnsFilterDecision.Blocked).reasonCode)

        val phishingBlocked = DnsFilterEngine.evaluateDomain(
            rawDomain = "free-robux-generator.xyz",
            blockerRules = emptyList(),
            customRestrictions = emptyList(),
            educationalWebsites = emptyList(),
            safeBrowsingEnabled = true
        )
        assertTrue(phishingBlocked is DnsFilterDecision.Blocked)
        assertEquals(BlockReasonCode.SAFE_BROWSING_BLOCKED, (phishingBlocked as DnsFilterDecision.Blocked).reasonCode)

        // 2. Disabling Safe Browsing allows those domains unless explicitly blacklisted
        val safeOffAllowed = DnsFilterEngine.evaluateDomain(
            rawDomain = "malware.testing.google.test",
            blockerRules = emptyList(),
            customRestrictions = emptyList(),
            educationalWebsites = emptyList(),
            safeBrowsingEnabled = false
        )
        assertEquals(DnsFilterDecision.Allowed, safeOffAllowed)

        // 3. Educational website whitelist overrides Safe Browsing when educationalExceptionsEnabled = true
        val eduOverrideAllowed = DnsFilterEngine.evaluateDomain(
            rawDomain = "malware.testing.google.test",
            blockerRules = emptyList(),
            customRestrictions = emptyList(),
            educationalWebsites = eduWhitelist,
            safeBrowsingEnabled = true,
            educationalExceptionsEnabled = true
        )
        assertEquals(DnsFilterDecision.Allowed, eduOverrideAllowed)

        // 4. Turning off educationalExceptionsEnabled disables whitelist override
        val eduExceptionsDisabled = DnsFilterEngine.evaluateDomain(
            rawDomain = "khanacademy.org",
            blockerRules = listOf(blacklistRule),
            customRestrictions = emptyList(),
            educationalWebsites = listOf(
                EducationalWebsiteEntity(id = 2L, domain = "khanacademy.org", label = "Khan Academy")
            ),
            safeBrowsingEnabled = true,
            educationalExceptionsEnabled = false
        )
        assertTrue(eduExceptionsDisabled is DnsFilterDecision.Blocked)
        assertEquals(BlockReasonCode.WEBSITE_BLOCKED, (eduExceptionsDisabled as DnsFilterDecision.Blocked).reasonCode)
    }

    @Test
    fun continuousWatchTracker_accumulatesContinuousMinutesAndResetsAfterBreak() {
        val tracker = ContinuousWatchTracker(breakResetMillis = 120_000L)
        val t0 = 1_750_000_000_000L

        assertEquals(0, tracker.onForegroundPackage("com.google.android.youtube", isVideoApp = true, isExempt = false, nowMillis = t0))
        // Still watching after 12 minutes
        assertEquals(12, tracker.onForegroundPackage("com.google.android.youtube", isVideoApp = true, isExempt = false, nowMillis = t0 + 12 * 60_000L))
        // Brief 1-minute switch to another app does NOT reset the session
        assertEquals(0, tracker.onForegroundPackage("com.android.calculator2", isVideoApp = false, isExempt = false, nowMillis = t0 + 13 * 60_000L))
        assertEquals(13, tracker.onForegroundPackage("com.google.android.youtube", isVideoApp = true, isExempt = false, nowMillis = t0 + 13 * 60_000L + 30_000L))

        // Leaving video apps at t0 + 14m, then staying away >= 2 minutes resets continuous watching timer
        assertEquals(0, tracker.onForegroundPackage("com.android.calculator2", isVideoApp = false, isExempt = false, nowMillis = t0 + 14 * 60_000L))
        assertEquals(0, tracker.currentContinuousMinutes(t0 + 16 * 60_000L + 30_000L))
        assertEquals(0, tracker.onForegroundPackage("com.google.android.youtube", isVideoApp = true, isExempt = false, nowMillis = t0 + 17 * 60_000L))
    }

    @Test
    fun contentProtectionEngine_enforcesVideoSocialLimitsWarningsAndEducationalExceptions() {
        val settings = ContentProtectionSettings(
            safeBrowsingEnabled = true,
            dailyVideoLimitEnabled = true,
            dailyVideoLimitMinutes = 60,
            continuousVideoLimitEnabled = true,
            continuousVideoLimitMinutes = 20,
            socialMediaLimitEnabled = true,
            socialMediaLimitMinutes = 40,
            videoTimeWarningsEnabled = true,
            videoWarningThresholdPercent = 80,
            educationalExceptionsEnabled = true
        )

        // 1. Approaching continuous video limit (16/20 = 80%) triggers WarningDue
        val continuousWarn = ContentProtectionEngine.evaluateContentLimits(
            foregroundPackage = "com.google.android.youtube",
            settings = settings,
            todayUsageByPackage = mapOf("com.google.android.youtube" to 20),
            educationalWhitelistPackages = emptySet(),
            continuousVideoMinutes = 16
        )
        assertTrue(continuousWarn is ContentLimitEvaluation.WarningDue)
        assertEquals(
            ContentWarningType.CONTINUOUS_VIDEO_APPROACHING,
            (continuousWarn as ContentLimitEvaluation.WarningDue).warningType
        )

        // 2. Reaching continuous video limit (20/20) blocks with CONTINUOUS_VIDEO_LIMIT
        val continuousBlock = ContentProtectionEngine.evaluateContentLimits(
            foregroundPackage = "com.google.android.youtube",
            settings = settings,
            todayUsageByPackage = mapOf("com.google.android.youtube" to 25),
            educationalWhitelistPackages = emptySet(),
            continuousVideoMinutes = 20
        )
        assertTrue(continuousBlock is ContentLimitEvaluation.Blocked)
        assertEquals(BlockReasonCode.CONTINUOUS_VIDEO_LIMIT, (continuousBlock as ContentLimitEvaluation.Blocked).reasonCode)

        // 3. Reaching daily video limit (60/60 across YouTube + Netflix) blocks with DAILY_VIDEO_LIMIT
        val dailyVideoBlock = ContentProtectionEngine.evaluateContentLimits(
            foregroundPackage = "com.netflix.mediaclient",
            settings = settings,
            todayUsageByPackage = mapOf(
                "com.google.android.youtube" to 40,
                "com.netflix.mediaclient" to 22
            ),
            educationalWhitelistPackages = emptySet(),
            continuousVideoMinutes = 5
        )
        assertTrue(dailyVideoBlock is ContentLimitEvaluation.Blocked)
        assertEquals(BlockReasonCode.DAILY_VIDEO_LIMIT, (dailyVideoBlock as ContentLimitEvaluation.Blocked).reasonCode)

        // 4. Social media approaching limit (32/40 = 80%) triggers WarningDue, and 40/40 blocks
        val socialWarn = ContentProtectionEngine.evaluateContentLimits(
            foregroundPackage = "com.instagram.android",
            settings = settings,
            todayUsageByPackage = mapOf("com.instagram.android" to 32),
            educationalWhitelistPackages = emptySet(),
            continuousVideoMinutes = 0
        )
        assertTrue(socialWarn is ContentLimitEvaluation.WarningDue)
        assertEquals(
            ContentWarningType.SOCIAL_MEDIA_APPROACHING,
            (socialWarn as ContentLimitEvaluation.WarningDue).warningType
        )

        val socialBlock = ContentProtectionEngine.evaluateContentLimits(
            foregroundPackage = "com.instagram.android",
            settings = settings,
            todayUsageByPackage = mapOf("com.instagram.android" to 25, "com.facebook.katana" to 18),
            educationalWhitelistPackages = emptySet(),
            continuousVideoMinutes = 0
        )
        assertTrue(socialBlock is ContentLimitEvaluation.Blocked)
        assertEquals(BlockReasonCode.SOCIAL_MEDIA_LIMIT, (socialBlock as ContentLimitEvaluation.Blocked).reasonCode)

        // 5. Educational exception exempts YouTube if the user added it to Educational Whitelist
        val eduExempt = ContentProtectionEngine.evaluateContentLimits(
            foregroundPackage = "com.google.android.youtube",
            settings = settings,
            todayUsageByPackage = mapOf("com.google.android.youtube" to 90),
            educationalWhitelistPackages = setOf("com.google.android.youtube"),
            continuousVideoMinutes = 45
        )
        assertEquals(ContentLimitEvaluation.Allowed, eduExempt)
    }

    @Test
    fun contentProtectionEngine_computesPrivacyFriendlyLocalStatsWithoutHistory() {
        val attempts = listOf(
            BlockedAttemptEntity(packageName = "dns:adult", appLabel = "Adult Content Filter", blockReason = BlockReasonCode.ADULT_SITE_BLOCKED, ruleTitle = "Adult Website Protection", dateKey = "2026-12-14"),
            BlockedAttemptEntity(packageName = "dns:safe_browsing", appLabel = "Safe Browsing Filter", blockReason = BlockReasonCode.SAFE_BROWSING_BLOCKED, ruleTitle = "Safe Browsing Protection", dateKey = "2026-12-14"),
            BlockedAttemptEntity(packageName = "dns:reddit.com", appLabel = "reddit.com", blockReason = BlockReasonCode.WEBSITE_BLOCKED, ruleTitle = "Website Blacklist", dateKey = "2026-12-14"),
            BlockedAttemptEntity(packageName = "com.google.android.youtube", appLabel = "YouTube", blockReason = BlockReasonCode.DAILY_VIDEO_LIMIT, ruleTitle = "Daily Video Limit (60m)", dateKey = "2026-12-14"),
            BlockedAttemptEntity(packageName = "com.google.android.youtube", appLabel = "YouTube", blockReason = BlockReasonCode.CONTINUOUS_VIDEO_LIMIT, ruleTitle = "Continuous Video Limit (20m)", dateKey = "2026-12-14"),
            BlockedAttemptEntity(packageName = "com.instagram.android", appLabel = "Instagram", blockReason = BlockReasonCode.SOCIAL_MEDIA_LIMIT, ruleTitle = "Social Media Limit (45m)", dateKey = "2026-12-14")
        )

        val stats = ContentProtectionEngine.computeLocalStats(
            todayUsageByPackage = mapOf(
                "com.google.android.youtube" to 35,
                "com.netflix.mediaclient" to 15,
                "com.instagram.android" to 25,
                "org.khanacademy.android" to 40
            ),
            educationalWhitelistPackages = setOf("org.khanacademy.android", "com.netflix.mediaclient"),
            educationalExceptionsEnabled = true,
            blockedAttempts = attempts,
            continuousVideoMinutes = 14
        )

        // Netflix exempted via educational whitelist, so video minutes = 35 (YouTube only)
        assertEquals(35, stats.todayVideoMinutes)
        assertEquals(25, stats.todaySocialMinutes)
        assertEquals(14, stats.continuousVideoMinutes)
        assertEquals(1, stats.blockedAdultCount)
        assertEquals(1, stats.blockedSafeBrowsingCount)
        assertEquals(1, stats.blockedWebsiteCount)
        assertEquals(3, stats.totalWebAndSafeBlocks)
        assertEquals(2, stats.blockedVideoLimitCount)
        assertEquals(1, stats.blockedSocialLimitCount)
        assertEquals(3, stats.totalVideoAndSocialLimitBlocks)
    }

    @Test
    fun pinAttemptGuard_enforcesCooldownAfterFiveFailuresAndResetsOnSuccess() {
        val guard = PinAttemptGuard(maxFailures = 5, cooldownMillis = 30_000L)
        val t0 = 1_750_000_000_000L

        // First 4 failures do not trigger lockout
        repeat(4) { idx ->
            assertEquals(0, guard.recordFailure(t0 + idx * 1_000L))
            assertFalse(guard.isLocked(t0 + idx * 1_000L))
        }

        // 5th consecutive failure triggers 30s cooldown
        val lockSeconds = guard.recordFailure(t0 + 5_000L)
        assertEquals(30, lockSeconds)
        assertTrue(guard.isLocked(t0 + 5_000L))
        assertEquals(15, guard.remainingCooldownSeconds(t0 + 20_000L))

        // Cooldown expires cleanly after 30s
        assertFalse(guard.isLocked(t0 + 35_000L))
        assertEquals(0, guard.remainingCooldownSeconds(t0 + 35_000L))

        // Successful verification clears failure streak
        guard.recordFailure(t0 + 40_000L)
        guard.recordFailure(t0 + 41_000L)
        guard.recordSuccess()
        repeat(4) { idx ->
            assertEquals(0, guard.recordFailure(t0 + 50_000L + idx * 1_000L))
        }
        assertFalse(guard.isLocked(t0 + 55_000L))
    }

    @Test
    fun persistedFocusSession_tracksActiveAndCompletedStatesAcrossReboots() {
        val start = 1_750_000_000_000L
        val end = start + 25 * 60_000L
        val session = PersistedFocusSession(
            presetKey = "pomodoro_25",
            totalSeconds = 25 * 60,
            startedAtMillis = start,
            endAtMillis = end,
            strictLockEnabled = true
        )

        // Mid-session after reboot: still active with 10 minutes remaining
        val midReboot = start + 15 * 60_000L
        assertTrue(session.isActiveAt(midReboot))
        assertEquals(10 * 60, session.remainingSecondsAt(midReboot))

        // Session expired while device was off/closed: no longer active, 0 remaining so ViewModel records completion
        val afterExpiry = end + 120_000L
        assertFalse(session.isActiveAt(afterExpiry))
        assertEquals(0, session.remainingSecondsAt(afterExpiry))
    }

    @Test
    fun appStrings_englishAndBengaliTranslationsAreCompleteAndUseBengaliUnicode() {
        val stringGetters = AppStrings::class.java.declaredMethods.filter {
            it.parameterCount == 0 && it.returnType == String::class.java && it.name.startsWith("get")
        }
        assertTrue("Expected AppStrings getters to exist", stringGetters.size > 250)

        var bengaliUnicodeCount = 0
        val bengaliRegex = Regex("[\\u0980-\\u09FF]")

        for (getter in stringGetters) {
            val enValue = getter.invoke(EnglishStrings) as? String
            val bnValue = getter.invoke(BengaliStrings) as? String
            assertNotNull("English getter ${getter.name} should not be null", enValue)
            assertNotNull("Bengali getter ${getter.name} should not be null", bnValue)
            assertTrue("English getter ${getter.name} should not be blank", !enValue.isNullOrBlank())
            assertTrue("Bengali getter ${getter.name} should not be blank", !bnValue.isNullOrBlank())
            if (bengaliRegex.containsMatchIn(bnValue!!)) {
                bengaliUnicodeCount++
            }
        }
        // Vast majority of Bengali strings (excluding brand names like STUDY LOCK) contain Bengali Unicode script
        assertTrue(
            "Expected extensive Bengali Unicode coverage, found $bengaliUnicodeCount of ${stringGetters.size}",
            bengaliUnicodeCount > stringGetters.size * 0.85
        )
    }

    @Test
    fun uninstallGuardDetector_blocksStudyLockUninstallAndNeverBlocksGeneralSettings() {
        val ownPkg = "com.aistudio.studylock.qvmxkr"

        // 1. Package Installer prompt for Study Lock -> blocked
        val installerHit = UninstallGuardDetector.detectFromSignals(
            packageName = "com.google.android.packageinstaller",
            ownPackageName = ownPkg,
            visibleTexts = listOf("Study Lock", "Do you want to uninstall this app?", "Cancel", "OK"),
            uninstallRestrictionEnabled = true
        )
        assertNotNull(installerHit)

        // 2. Settings App Info for Study Lock showing Uninstall / Force stop -> blocked
        val settingsAppInfoHit = UninstallGuardDetector.detectFromSignals(
            packageName = "com.android.settings",
            ownPackageName = ownPkg,
            visibleTexts = listOf("App info", "Study Lock", "Open", "Uninstall", "Force stop"),
            uninstallRestrictionEnabled = true
        )
        assertNotNull(settingsAppInfoHit)

        // 3. Settings Device Admin deactivation for Study Lock -> blocked
        val deactivateAdminHit = UninstallGuardDetector.detectFromSignals(
            packageName = "com.android.settings",
            ownPackageName = ownPkg,
            visibleTexts = listOf("Device admin app", "Study Lock", "Deactivate this device admin app"),
            uninstallRestrictionEnabled = true
        )
        assertNotNull(deactivateAdminHit)

        // 4. General Android Settings (Wi-Fi, Battery, other apps) -> NEVER blocked
        val wifiSettings = UninstallGuardDetector.detectFromSignals(
            packageName = "com.android.settings",
            ownPackageName = ownPkg,
            visibleTexts = listOf("Network & internet", "Wi-Fi", "Battery & display"),
            uninstallRestrictionEnabled = true
        )
        assertNull(wifiSettings)

        val otherAppUninstall = UninstallGuardDetector.detectFromSignals(
            packageName = "com.google.android.packageinstaller",
            ownPackageName = ownPkg,
            visibleTexts = listOf("Calculator", "Do you want to uninstall this app?", "Cancel", "OK"),
            uninstallRestrictionEnabled = true
        )
        assertNull(otherAppUninstall)

        // 5. Disabled toggle -> NEVER triggers
        val disabledGuard = UninstallGuardDetector.detectFromSignals(
            packageName = "com.google.android.packageinstaller",
            ownPackageName = ownPkg,
            visibleTexts = listOf("Study Lock", "Do you want to uninstall this app?"),
            uninstallRestrictionEnabled = false
        )
        assertNull(disabledGuard)
    }

    @Test
    fun timeRegainSystem_calculatesEarnedMinutesTracksPassAndExemptsOutsideFocus() {
        // 1. Earned minutes calculation (5m focus -> 1m regain, min 1m for >=1m focus, capped bank)
        assertEquals(0, TimeRegainCalculator.earnedRegainMinutesForFocus(0))
        assertEquals(1, TimeRegainCalculator.earnedRegainMinutesForFocus(5))
        assertEquals(5, TimeRegainCalculator.earnedRegainMinutesForFocus(25))
        assertEquals(12, TimeRegainCalculator.earnedRegainMinutesForFocus(60))
        assertEquals(18, TimeRegainCalculator.earnedRegainMinutesForFocus(90))
        assertEquals(TimeRegainCalculator.MAX_BANK_MINUTES, TimeRegainCalculator.clampBankMinutes(999))
        assertEquals(0, TimeRegainCalculator.clampBankMinutes(-10))

        // 2. ActiveAppRegainPass tracks active state, remaining seconds, and unused whole minutes refund
        val start = 1_750_000_000_000L
        val pass = ActiveAppRegainPass(
            packageName = "com.instagram.android",
            appLabel = "Instagram",
            grantedMinutes = 10,
            startedAtMillis = start,
            expiresAtMillis = start + 10 * 60_000L
        )
        assertTrue(pass.isActiveAt(start + 3 * 60_000L))
        assertEquals(7 * 60, pass.remainingSecondsAt(start + 3 * 60_000L))
        assertEquals(7, TimeRegainCalculator.unusedWholeMinutes(pass, start + 3 * 60_000L))
        assertFalse(pass.isActiveAt(start + 10 * 60_000L))
        assertEquals(0, pass.remainingSecondsAt(start + 11 * 60_000L))

        // 3. AppBlockingEvaluator allows regained app outside Focus Mode, blocks other apps, and re-blocks during Focus Mode
        val ownPkg = "com.aistudio.studylock.qvmxkr"
        val socialRule = BlockerRuleEntity(
            id = 10L,
            ruleKey = BuiltInRuleKeys.SOCIAL_MEDIA_APPS,
            ruleType = BlockerRuleType.APP_CATEGORY,
            label = "Social Media Apps",
            target = "category:social",
            isEnabled = true
        )

        val igAllowedByPass = AppBlockingEvaluator.evaluateForegroundApp(
            foregroundPackage = "com.instagram.android",
            ownPackageName = ownPkg,
            blockerRules = listOf(socialRule),
            schedules = emptyList(),
            customRestrictions = emptyList(),
            educationalWhitelistPackages = emptySet(),
            todayUsageByPackage = emptyMap(),
            isFocusSessionActive = false,
            activeRegainPackage = "com.instagram.android"
        )
        assertEquals(BlockDecision.Allowed, igAllowedByPass)

        // Other social app (Facebook) stays blocked while Instagram has the pass
        val fbStillBlocked = AppBlockingEvaluator.evaluateForegroundApp(
            foregroundPackage = "com.facebook.katana",
            ownPackageName = ownPkg,
            blockerRules = listOf(socialRule),
            schedules = emptyList(),
            customRestrictions = emptyList(),
            educationalWhitelistPackages = emptySet(),
            todayUsageByPackage = emptyMap(),
            isFocusSessionActive = false,
            activeRegainPackage = "com.instagram.android"
        )
        assertTrue(fbStillBlocked is BlockDecision.Blocked)

        // During an active Focus Session, even the regained package is blocked
        val igBlockedInFocus = AppBlockingEvaluator.evaluateForegroundApp(
            foregroundPackage = "com.instagram.android",
            ownPackageName = ownPkg,
            blockerRules = listOf(socialRule),
            schedules = emptyList(),
            customRestrictions = emptyList(),
            educationalWhitelistPackages = emptySet(),
            todayUsageByPackage = emptyMap(),
            isFocusSessionActive = true,
            activeRegainPackage = "com.instagram.android"
        )
        assertTrue(igBlockedInFocus is BlockDecision.Blocked)
    }
}
