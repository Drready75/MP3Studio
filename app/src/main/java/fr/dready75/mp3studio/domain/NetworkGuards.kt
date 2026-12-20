package fr.dready75.mp3studio.domain

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

/**
 * Refuse les destinations locales, privées ou réservées. Une URL est fournie
 * par l'utilisateur : l'application ne doit pas devenir un client HTTP interne.
 */
object NetworkGuards {
    fun isPublicAddress(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress ||
            address.isLoopbackAddress ||
            address.isLinkLocalAddress ||
            address.isSiteLocalAddress ||
            address.isMulticastAddress
        ) {
            return false
        }

        if (address is Inet4Address) {
            val octets = address.address.map { it.toInt() and 0xFF }
            val (a, b, c) = Triple(octets[0], octets[1], octets[2])
            return when {
                a == 0 || a == 10 || a == 127 || a >= 240 -> false
                a == 100 && b in 64..127 -> false
                a == 169 && b == 254 -> false
                a == 172 && b in 16..31 -> false
                a == 192 && b == 168 -> false
                a == 192 && b == 0 && c == 0 -> false
                a == 192 && b == 0 && c == 2 -> false
                a == 198 && b in 18..19 -> false
                a == 198 && b == 51 && c == 100 -> false
                a == 203 && b == 0 && c == 113 -> false
                else -> true
            }
        }

        if (address is Inet6Address) {
            val first = address.address[0].toInt() and 0xFF
            // fc00::/7 : adresses locales uniques IPv6.
            if ((first and 0xFE) == 0xFC) return false
        }
        return true
    }
}
