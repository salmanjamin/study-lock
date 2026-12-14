package com.example.vpn

/**
 * Pure, bounds-checked IPv4 + UDP + DNS packet parser and response builder
 * used by StudyLockVpnService for strictly local DNS filtering.
 */
object DnsPacketParser {

    private const val PROTOCOL_UDP = 17
    private const val DNS_PORT = 53
    private const val UDP_HEADER_LEN = 8
    private const val DNS_HEADER_LEN = 12

    data class ParsedDnsRequest(
        val domain: String,
        val ipHeaderLength: Int,
        val sourceIp: ByteArray,
        val destIp: ByteArray,
        val sourcePort: Int,
        val destPort: Int,
        val dnsPayload: ByteArray
    )

    /**
     * Parses an IPv4 UDP packet destined to port 53 and extracts the queried DNS hostname.
     * Returns null safely on any non-IPv4, non-UDP, non-port-53, or malformed packet.
     */
    fun parseIpv4UdpDnsRequest(packet: ByteArray, length: Int): ParsedDnsRequest? {
        if (length < 20 + UDP_HEADER_LEN + DNS_HEADER_LEN || length > packet.size) return null

        val version = (packet[0].toInt() ushr 4) and 0x0F
        if (version != 4) return null

        val ihl = (packet[0].toInt() and 0x0F) * 4
        if (ihl < 20 || length < ihl + UDP_HEADER_LEN + DNS_HEADER_LEN) return null

        val protocol = packet[9].toInt() and 0xFF
        if (protocol != PROTOCOL_UDP) return null

        val srcPort = readUInt16(packet, ihl)
        val dstPort = readUInt16(packet, ihl + 2)
        if (dstPort != DNS_PORT) return null

        val udpLength = readUInt16(packet, ihl + 4)
        val dnsOffset = ihl + UDP_HEADER_LEN
        val dnsLen = (udpLength - UDP_HEADER_LEN).coerceAtMost(length - dnsOffset)
        if (dnsLen < DNS_HEADER_LEN) return null

        val dnsPayload = packet.copyOfRange(dnsOffset, dnsOffset + dnsLen)
        val domain = extractDomainFromDnsPayload(dnsPayload) ?: return null

        return ParsedDnsRequest(
            domain = domain,
            ipHeaderLength = ihl,
            sourceIp = packet.copyOfRange(12, 16),
            destIp = packet.copyOfRange(16, 20),
            sourcePort = srcPort,
            destPort = dstPort,
            dnsPayload = dnsPayload
        )
    }

    /**
     * Extracts the first QNAME from a raw DNS query payload with strict bounds checking.
     */
    fun extractDomainFromDnsPayload(dns: ByteArray): String? {
        if (dns.size < DNS_HEADER_LEN + 2) return null
        val qdCount = readUInt16(dns, 4)
        if (qdCount < 1) return null

        val labels = mutableListOf<String>()
        var idx = DNS_HEADER_LEN
        var safetySteps = 0

        while (idx < dns.size && safetySteps < 64) {
            safetySteps++
            val labelLen = dns[idx].toInt() and 0xFF
            if (labelLen == 0) {
                break
            }
            // Reject compression pointers or invalid label lengths in queries
            if (labelLen >= 64 || idx + 1 + labelLen > dns.size) {
                return null
            }
            val label = String(dns, idx + 1, labelLen, Charsets.US_ASCII)
            labels.add(label)
            idx += 1 + labelLen
        }

        if (labels.isEmpty()) return null
        return labels.joinToString(".").lowercase()
    }

    /**
     * Builds a synthetic DNS NXDOMAIN response payload for a blocked domain query.
     */
    fun buildNxDomainDnsPayload(queryPayload: ByteArray): ByteArray {
        if (queryPayload.size < DNS_HEADER_LEN) return queryPayload
        val response = queryPayload.copyOf()
        // QR = 1 (Response), preserve OPCODE & RD, set RA = 1, RCODE = 3 (NXDOMAIN)
        val reqByte2 = queryPayload[2].toInt() and 0xFF
        response[2] = (0x80 or (reqByte2 and 0x79)).toByte()
        response[3] = 0x83.toByte()
        // ANCOUNT = 0, NSCOUNT = 0, ARCOUNT = 0
        response[6] = 0
        response[7] = 0
        response[8] = 0
        response[9] = 0
        response[10] = 0
        response[11] = 0
        return response
    }

    /**
     * Wraps a DNS response payload into a valid IPv4 + UDP reply packet back to the requester.
     */
    fun buildIpv4UdpResponsePacket(
        request: ParsedDnsRequest,
        dnsResponsePayload: ByteArray
    ): ByteArray {
        val ipHeaderLen = 20
        val udpLen = UDP_HEADER_LEN + dnsResponsePayload.size
        val totalLen = ipHeaderLen + udpLen
        val out = ByteArray(totalLen)

        // IPv4 Header
        out[0] = 0x45.toByte() // Version 4, IHL 5 (20 bytes)
        out[1] = 0x00
        writeUInt16(out, 2, totalLen)
        out[4] = 0x00
        out[5] = 0x00
        out[6] = 0x40.toByte() // Don't Fragment
        out[7] = 0x00
        out[8] = 64.toByte() // TTL
        out[9] = PROTOCOL_UDP.toByte()
        // Checksum bytes 10..11 filled after addresses
        // Swap source and destination IPs
        System.arraycopy(request.destIp, 0, out, 12, 4)
        System.arraycopy(request.sourceIp, 0, out, 16, 4)

        val ipChecksum = computeIpv4HeaderChecksum(out, ipHeaderLen)
        writeUInt16(out, 10, ipChecksum)

        // UDP Header (swap source and destination ports)
        writeUInt16(out, ipHeaderLen, request.destPort)
        writeUInt16(out, ipHeaderLen + 2, request.sourcePort)
        writeUInt16(out, ipHeaderLen + 4, udpLen)
        // UDP checksum optional (0) in IPv4; computing pseudo-header checksum is even cleaner
        writeUInt16(out, ipHeaderLen + 6, 0)

        System.arraycopy(dnsResponsePayload, 0, out, ipHeaderLen + UDP_HEADER_LEN, dnsResponsePayload.size)

        val udpChecksum = computeUdpChecksum(out, ipHeaderLen, udpLen)
        writeUInt16(out, ipHeaderLen + 6, udpChecksum)

        return out
    }

    private fun computeIpv4HeaderChecksum(header: ByteArray, len: Int): Int {
        var sum = 0L
        var i = 0
        while (i < len) {
            if (i != 10) {
                sum += readUInt16(header, i)
            }
            i += 2
        }
        while (sum ushr 16 != 0L) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        return (sum.inv() and 0xFFFF).toInt()
    }

    private fun computeUdpChecksum(packet: ByteArray, ipHeaderLen: Int, udpLen: Int): Int {
        var sum = 0L
        // Pseudo-header: src IP (12..15), dst IP (16..19), zero+proto, udpLen
        sum += readUInt16(packet, 12)
        sum += readUInt16(packet, 14)
        sum += readUInt16(packet, 16)
        sum += readUInt16(packet, 18)
        sum += PROTOCOL_UDP
        sum += udpLen

        var i = ipHeaderLen
        val end = ipHeaderLen + udpLen
        while (i + 1 < end) {
            sum += readUInt16(packet, i)
            i += 2
        }
        if (i < end) {
            sum += (packet[i].toInt() and 0xFF) shl 8
        }
        while (sum ushr 16 != 0L) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        val result = (sum.inv() and 0xFFFF).toInt()
        return if (result == 0) 0xFFFF else result
    }

    private fun readUInt16(buf: ByteArray, offset: Int): Int =
        ((buf[offset].toInt() and 0xFF) shl 8) or (buf[offset + 1].toInt() and 0xFF)

    private fun writeUInt16(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = ((value ushr 8) and 0xFF).toByte()
        buf[offset + 1] = (value and 0xFF).toByte()
    }
}
