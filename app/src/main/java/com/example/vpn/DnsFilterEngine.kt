package com.example.vpn

import com.example.data.local.BlockReasonCode
import com.example.data.local.BlockerRuleEntity
import com.example.data.local.BlockerRuleType
import com.example.data.local.BuiltInRuleKeys
import com.example.data.local.CustomRestrictionEntity
import com.example.data.local.CustomRestrictionType
import com.example.data.local.EducationalWebsiteEntity

sealed interface DnsFilterDecision {
    data object Allowed : DnsFilterDecision
    data class Blocked(
        val domain: String,
        val reasonCode: String,
        val ruleTitle: String,
        val matchedRuleKey: String? = null
    ) : DnsFilterDecision
}

/**
 * Pure, privacy-friendly on-device DNS domain filter.
 * Priority order:
 * 1. Educational Website Whitelist (NEVER blocked)
 * 2. User Custom Website Blacklist & AI Website Restrictions
 * 3. Adult Website Protection (when enabled)
 */
object DnsFilterEngine {

    // Curated well-known adult domains blocked locally when Adult Website Protection is enabled
    val BUILT_IN_ADULT_DOMAINS: Set<String> = setOf(
        "pornhub.com",
        "xvideos.com",
        "xnxx.com",
        "xhamster.com",
        "redtube.com",
        "youporn.com",
        "tube8.com",
        "spankbang.com",
        "eporner.com",
        "onlyfans.com",
        "chaturbate.com",
        "stripchat.com",
        "bongacams.com",
        "livejasmin.com",
        "camsoda.com",
        "brazzers.com",
        "naughtyamerica.com",
        "bangbros.com",
        "rule34.xxx",
        "nhentai.net",
        "hanime.tv",
        "hentaihaven.xxx",
        "tnaflix.com",
        "beeg.com",
        "txxx.com",
        "motherless.com",
        "youjizz.com",
        "drtuber.com",
        "sunporno.com",
        "vporn.com"
    )

    private val ADULT_DOMAIN_TOKENS: List<String> = listOf(
        "porn",
        "xxx",
        "hentai",
        "xvideo",
        "xnxx",
        "redtube",
        "youporn",
        "chaturbate",
        "sexvideos",
        "adultvideo"
    )

    // Curated safe-browsing phishing, malware, and deceptive scam domains blocked locally
    val BUILT_IN_UNSAFE_DOMAINS: Set<String> = setOf(
        "malware.testing.google.test",
        "testsafebrowsing.appspot.com",
        "eicar.org",
        "amtso.org",
        "phishing-test.example",
        "free-robux-generator.xyz",
        "free-diamonds-ff.xyz",
        "claim-free-crypto-airdrop.xyz",
        "verify-bank-account-urgent.top",
        "win-iphone-prize-now.click",
        "bet365-mirror-fast.xyz",
        "1xbet-bonus-promo.top"
    )

    private val SAFE_BROWSING_SUSPICIOUS_TOKENS: List<String> = listOf(
        "free-robux",
        "free-diamonds",
        "crypto-drainer",
        "wallet-drainer",
        "phishing-test",
        "malware-test",
        "trojan-download",
        "spyware-apk",
        "crack-keygen-free",
        "claim-airdrop-now"
    )

    fun evaluateDomain(
        rawDomain: String,
        blockerRules: List<BlockerRuleEntity>,
        customRestrictions: List<CustomRestrictionEntity>,
        educationalWebsites: List<EducationalWebsiteEntity>,
        safeBrowsingEnabled: Boolean = true,
        educationalExceptionsEnabled: Boolean = true
    ): DnsFilterDecision {
        val domain = rawDomain.trim().trimEnd('.').lowercase()
        if (domain.isEmpty() || !domain.contains('.')) return DnsFilterDecision.Allowed

        // 1. Educational / Custom Website Whitelist ALWAYS takes precedence when enabled
        if (educationalExceptionsEnabled) {
            val whitelistedDomains = educationalWebsites.map { it.domain.trim().lowercase() }
            if (whitelistedDomains.any { matchesDomainOrSubdomain(domain, it) }) {
                return DnsFilterDecision.Allowed
            }
        }

        // 2. Enabled Website Blacklist rules (Blocker tab)
        for (rule in blockerRules) {
            if (!rule.isEnabled || rule.ruleType != BlockerRuleType.WEBSITE) continue
            val target = rule.target.trim().lowercase()
            if (target.isNotEmpty() && matchesDomainOrSubdomain(domain, target)) {
                return DnsFilterDecision.Blocked(
                    domain = domain,
                    reasonCode = BlockReasonCode.WEBSITE_BLOCKED,
                    ruleTitle = rule.label.ifBlank { target },
                    matchedRuleKey = rule.ruleKey
                )
            }
        }

        // 3. Enabled AI BLOCK_WEBSITES custom restrictions
        for (rule in customRestrictions) {
            if (!rule.isEnabled || rule.restrictionType != CustomRestrictionType.BLOCK_WEBSITES) continue
            for (target in rule.targetList()) {
                val clean = target.trim().lowercase().removePrefix("www.")
                if (clean.contains('.') && matchesDomainOrSubdomain(domain, clean)) {
                    return DnsFilterDecision.Blocked(
                        domain = domain,
                        reasonCode = BlockReasonCode.WEBSITE_BLOCKED,
                        ruleTitle = rule.title
                    )
                }
            }
        }

        // 4. Adult Website Protection (when built-in toggle is enabled)
        val adultRule = blockerRules.firstOrNull {
            it.ruleKey == BuiltInRuleKeys.ADULT_PROTECTION && it.isEnabled
        }
        if (adultRule != null && isAdultDomain(domain)) {
            return DnsFilterDecision.Blocked(
                domain = domain,
                reasonCode = BlockReasonCode.ADULT_SITE_BLOCKED,
                ruleTitle = adultRule.label,
                matchedRuleKey = adultRule.ruleKey
            )
        }

        // 5. Safe Browsing Protection (local malware/phishing/scam DNS blocking)
        if (safeBrowsingEnabled && isUnsafeBrowsingDomain(domain)) {
            return DnsFilterDecision.Blocked(
                domain = domain,
                reasonCode = BlockReasonCode.SAFE_BROWSING_BLOCKED,
                ruleTitle = "Safe Browsing Protection"
            )
        }

        return DnsFilterDecision.Allowed
    }

    fun isAdultDomain(domain: String): Boolean {
        val lower = domain.trim().trimEnd('.').lowercase()
        if (BUILT_IN_ADULT_DOMAINS.any { matchesDomainOrSubdomain(lower, it) }) return true
        val labels = lower.split('.')
        if (labels.lastOrNull() == "xxx" || labels.lastOrNull() == "adult" || labels.lastOrNull() == "porn") {
            return true
        }
        return labels.any { label ->
            ADULT_DOMAIN_TOKENS.any { token -> label.contains(token) }
        }
    }

    fun isUnsafeBrowsingDomain(domain: String): Boolean {
        val lower = domain.trim().trimEnd('.').lowercase()
        if (BUILT_IN_UNSAFE_DOMAINS.any { matchesDomainOrSubdomain(lower, it) }) return true
        return SAFE_BROWSING_SUSPICIOUS_TOKENS.any { token -> lower.contains(token) }
    }

    fun matchesDomainOrSubdomain(queryDomain: String, ruleDomain: String): Boolean {
        if (queryDomain == ruleDomain) return true
        return queryDomain.endsWith(".$ruleDomain")
    }
}
