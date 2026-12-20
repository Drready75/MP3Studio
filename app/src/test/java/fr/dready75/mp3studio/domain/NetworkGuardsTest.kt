package fr.dready75.mp3studio.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class NetworkGuardsTest {
    @Test
    fun refuseLesPlagesIpv4EtIpv6NonPubliques() {
        for (literal in listOf(
            "127.0.0.1", "10.0.0.1", "172.16.0.1", "192.168.1.1",
            "169.254.169.254", "100.64.0.1", "0.0.0.0", "255.255.255.255",
            "::1", "fe80::1", "fc00::1", "fd12:3456::1",
        )) {
            assertFalse(literal, NetworkGuards.isPublicAddress(InetAddress.getByName(literal)))
        }
    }

    @Test
    fun accepteDesAdressesPubliques() {
        for (literal in listOf("8.8.8.8", "1.1.1.1", "2606:4700:4700::1111")) {
            assertTrue(literal, NetworkGuards.isPublicAddress(InetAddress.getByName(literal)))
        }
    }
}

