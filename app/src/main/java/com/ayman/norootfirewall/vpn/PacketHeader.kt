package com.ayman.norootfirewall.vpn

import com.ayman.norootfirewall.data.GlobalFilterEntity
import java.net.InetAddress
import java.nio.ByteBuffer

/**
 * نموذج ترويسة الحزمة المحللة (Parsed IPv4 / IPv6 Packet Header)
 * يحتوي على كافة المعلومات المستخرجة من الحزمة الخام (Raw IP Packet) الواردة من واجهة TUN.
 */
data class ParsedPacket(
    val ipVersion: Int,
    val protocolNumber: Int,
    val protocolName: String,
    val sourceIp: String,
    val destinationIp: String,
    val sourcePort: Int,
    val destinationPort: Int,
    val totalLength: Int,
    val headerLength: Int,
    val isTcpSyn: Boolean = false
)

/**
 * محلل حزم الشبكة عالي الأداء (Low-Overhead Packet Parser & Filter Matcher)
 * يقرأ البايتات مباشرة من `ByteBuffer` لاستخراج ترويسة IPv4/IPv6 وترويسة طبقة النقل (TCP/UDP/ICMP).
 */
object PacketParser {

    const val PROTO_ICMP = 1
    const val PROTO_TCP = 6
    const val PROTO_UDP = 17
    const val PROTO_ICMPV6 = 58

    /**
     * قراءة وتحليل حزمة IP خام (IPv4 أو IPv6) من الذاكرة المؤقتة (ByteBuffer).
     * يعيد `null` إذا كانت الحزمة تالفة أو أقصر من الحد الأدنى للترويسة.
     */
    fun parse(buffer: ByteBuffer, length: Int): ParsedPacket? {
        if (length < 20) return null

        val versionAndIhl = buffer.get(0).toInt() and 0xFF
        val version = versionAndIhl ushr 4

        return when (version) {
            4 -> parseIpv4(buffer, length, versionAndIhl)
            6 -> parseIpv6(buffer, length)
            else -> null
        }
    }

    private fun parseIpv4(buffer: ByteBuffer, length: Int, versionAndIhl: Int): ParsedPacket? {
        val ihlBytes = (versionAndIhl and 0x0F) * 4
        if (ihlBytes < 20 || length < ihlBytes) return null

        val totalLength = ((buffer.get(2).toInt() and 0xFF) shl 8) or (buffer.get(3).toInt() and 0xFF)
        val protocol = buffer.get(9).toInt() and 0xFF

        val srcIp = formatIpv4(buffer, 12)
        val dstIp = formatIpv4(buffer, 16)

        var srcPort = 0
        var dstPort = 0
        var isSyn = false

        if ((protocol == PROTO_TCP || protocol == PROTO_UDP) && length >= ihlBytes + 4) {
            srcPort = ((buffer.get(ihlBytes).toInt() and 0xFF) shl 8) or
                (buffer.get(ihlBytes + 1).toInt() and 0xFF)
            dstPort = ((buffer.get(ihlBytes + 2).toInt() and 0xFF) shl 8) or
                (buffer.get(ihlBytes + 3).toInt() and 0xFF)

            if (protocol == PROTO_TCP && length >= ihlBytes + 14) {
                val flags = buffer.get(ihlBytes + 13).toInt() and 0xFF
                val synBit = (flags and 0x02) != 0
                val ackBit = (flags and 0x10) != 0
                isSyn = synBit && !ackBit
            }
        }

        return ParsedPacket(
            ipVersion = 4,
            protocolNumber = protocol,
            protocolName = protocolName(protocol),
            sourceIp = srcIp,
            destinationIp = dstIp,
            sourcePort = srcPort,
            destinationPort = dstPort,
            totalLength = totalLength.coerceAtLeast(length),
            headerLength = ihlBytes,
            isTcpSyn = isSyn
        )
    }

    private fun parseIpv6(buffer: ByteBuffer, length: Int): ParsedPacket? {
        if (length < 40) return null

        val payloadLen = ((buffer.get(4).toInt() and 0xFF) shl 8) or (buffer.get(5).toInt() and 0xFF)
        val nextHeader = buffer.get(6).toInt() and 0xFF

        val srcBytes = ByteArray(16)
        val dstBytes = ByteArray(16)
        for (i in 0 until 16) {
            srcBytes[i] = buffer.get(8 + i)
            dstBytes[i] = buffer.get(24 + i)
        }

        val srcIp = try {
            InetAddress.getByAddress(srcBytes).hostAddress ?: "::1"
        } catch (_: Exception) {
            "::1"
        }
        val dstIp = try {
            InetAddress.getByAddress(dstBytes).hostAddress ?: "::1"
        } catch (_: Exception) {
            "::1"
        }

        var srcPort = 0
        var dstPort = 0
        var isSyn = false
        val headerLen = 40

        if ((nextHeader == PROTO_TCP || nextHeader == PROTO_UDP) && length >= headerLen + 4) {
            srcPort = ((buffer.get(headerLen).toInt() and 0xFF) shl 8) or
                (buffer.get(headerLen + 1).toInt() and 0xFF)
            dstPort = ((buffer.get(headerLen + 2).toInt() and 0xFF) shl 8) or
                (buffer.get(headerLen + 3).toInt() and 0xFF)

            if (nextHeader == PROTO_TCP && length >= headerLen + 14) {
                val flags = buffer.get(headerLen + 13).toInt() and 0xFF
                isSyn = (flags and 0x02) != 0 && (flags and 0x10) == 0
            }
        }

        return ParsedPacket(
            ipVersion = 6,
            protocolNumber = nextHeader,
            protocolName = protocolName(nextHeader),
            sourceIp = srcIp,
            destinationIp = dstIp,
            sourcePort = srcPort,
            destinationPort = dstPort,
            totalLength = headerLen + payloadLen,
            headerLength = headerLen,
            isTcpSyn = isSyn
        )
    }

    private fun formatIpv4(buffer: ByteBuffer, offset: Int): String {
        val b0 = buffer.get(offset).toInt() and 0xFF
        val b1 = buffer.get(offset + 1).toInt() and 0xFF
        val b2 = buffer.get(offset + 2).toInt() and 0xFF
        val b3 = buffer.get(offset + 3).toInt() and 0xFF
        return "$b0.$b1.$b2.$b3"
    }

    fun protocolName(proto: Int): String = when (proto) {
        PROTO_TCP -> "TCP"
        PROTO_UDP -> "UDP"
        PROTO_ICMP -> "ICMP"
        PROTO_ICMPV6 -> "ICMPv6"
        else -> "IP($proto)"
    }

    /**
     * يبني حزمة TCP RST (إعادة تعيين الاتصال) لإرسالها فوراً إلى واجهة الـ TUN عند حظر حزمة TCP.
     * هذا يمنع التطبيق المحظور من الانتظار الطويل (Timeout) ويغلق المقبس (Socket) فوراً وبكفاءة،
     * مما يوفر استهلاك البطارية والمعالج.
     */
    fun buildIpv4TcpResetResponse(originalBuffer: ByteBuffer, length: Int): ByteArray? {
        val versionAndIhl = originalBuffer.get(0).toInt() and 0xFF
        if ((versionAndIhl ushr 4) != 4) return null
        val ihl = (versionAndIhl and 0x0F) * 4
        if (length < ihl + 20) return null
        val protocol = originalBuffer.get(9).toInt() and 0xFF
        if (protocol != PROTO_TCP) return null

        val response = ByteArray(40) // 20 bytes IPv4 header + 20 bytes TCP header
        // IPv4 Header
        response[0] = 0x45.toByte() // Version 4, IHL 5 (20 bytes)
        response[1] = 0x00.toByte()
        response[2] = 0x00.toByte()
        response[3] = 40.toByte() // Total length = 40
        response[4] = 0x00.toByte()
        response[5] = 0x00.toByte()
        response[6] = 0x40.toByte() // Don't Fragment
        response[7] = 0x00.toByte()
        response[8] = 64.toByte() // TTL
        response[9] = PROTO_TCP.toByte()

        // Swap Source & Destination IP (bytes 12..15 <-> 16..19)
        for (i in 0 until 4) {
            response[12 + i] = originalBuffer.get(16 + i)
            response[16 + i] = originalBuffer.get(12 + i)
        }

        // Compute IPv4 header checksum
        var sum = 0
        for (i in 0 until 20 step 2) {
            val word = ((response[i].toInt() and 0xFF) shl 8) or (response[i + 1].toInt() and 0xFF)
            sum += word
        }
        while ((sum ushr 16) != 0) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        val ipChecksum = sum.inv() and 0xFFFF
        response[10] = ((ipChecksum ushr 8) and 0xFF).toByte()
        response[11] = (ipChecksum and 0xFF).toByte()

        // TCP Header (swap ports)
        response[20] = originalBuffer.get(ihl + 2)
        response[21] = originalBuffer.get(ihl + 3)
        response[22] = originalBuffer.get(ihl)
        response[23] = originalBuffer.get(ihl + 1)

        // Sequence number = incoming ACK, ACK number = incoming SEQ + 1
        val inSeq = originalBuffer.getInt(ihl + 4)
        val inAck = originalBuffer.getInt(ihl + 8)
        val outSeq = inAck
        val outAck = inSeq + 1

        ByteBuffer.wrap(response).apply {
            putInt(24, outSeq)
            putInt(28, outAck)
        }
        response[32] = 0x50.toByte() // Data offset = 5 (20 bytes)
        response[33] = 0x14.toByte() // Flags: RST (0x04) + ACK (0x10)
        response[34] = 0x00.toByte()
        response[35] = 0x00.toByte()

        return response
    }

    /**
     * التحقق مما إذا كانت الحزمة تطابق فلتراً عاماً (Pre-Filter أو Post-Filter)
     * يدعم مطابقة البروتوكول، الشبكة (واي فاي / بيانات)، المنفذ، وعنوان IP (أو CIDR أو *).
     */
    fun matchesGlobalFilter(
        filter: GlobalFilterEntity,
        packet: ParsedPacket,
        isWifiActive: Boolean
    ): Boolean {
        if (!filter.enabled) return false

        // 1. فحص نوع الشبكة الحالية
        if (isWifiActive && !filter.applyOnWifi) return false
        if (!isWifiActive && !filter.applyOnMobile) return false

        // 2. فحص البروتوكول
        if (filter.protocol != "ALL" && !filter.protocol.equals(packet.protocolName, ignoreCase = true)) {
            return false
        }

        // 3. فحص المنفذ (Port = 0 يعني جميع المنافذ)
        if (filter.port > 0 && filter.port != packet.destinationPort) {
            return false
        }

        // 4. فحص عنوان IP الوجهة
        return matchesIpRule(filter.ipAddress.trim(), packet.destinationIp)
    }

    fun matchesIpRule(ruleIp: String, targetIp: String): Boolean {
        if (ruleIp.isEmpty() || ruleIp == "*" || ruleIp.equals("ANY", ignoreCase = true)) {
            return true
        }
        if (ruleIp == targetIp) return true

        // دعم Wildcard البسيط مثل 192.168.1.*
        if (ruleIp.contains("*")) {
            val prefix = ruleIp.substringBefore("*")
            return targetIp.startsWith(prefix)
        }

        // دعم صيغة الشبكات الفرعية CIDR مثل 198.51.100.0/24
        if (ruleIp.contains("/")) {
            val parts = ruleIp.split("/")
            if (parts.size == 2) {
                val networkIp = ipv4ToInt(parts[0]) ?: return false
                val targetIpInt = ipv4ToInt(targetIp) ?: return false
                val prefixLen = parts[1].toIntOrNull()?.coerceIn(0, 32) ?: return false
                val mask = if (prefixLen == 0) 0 else (-1 shl (32 - prefixLen))
                return (networkIp and mask) == (targetIpInt and mask)
            }
        }

        return false
    }

    private fun ipv4ToInt(ip: String): Int? {
        val octets = ip.split(".")
        if (octets.size != 4) return null
        var result = 0
        for (part in octets) {
            val value = part.toIntOrNull() ?: return null
            if (value !in 0..255) return null
            result = (result shl 8) or value
        }
        return result
    }
}
