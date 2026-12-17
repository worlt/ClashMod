package com.github.kr328.clash.design

import java.net.InetAddress
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeSiteTesterTest {
    @Test fun ipv6FollowsTheActiveVpnRouteOnly() {
        assertTrue(shouldUseIpv6ForSiteTest(vpnRouteActive = false, vpnIpv6Enabled = false))
        assertTrue(shouldUseIpv6ForSiteTest(vpnRouteActive = false, vpnIpv6Enabled = true))
        assertFalse(shouldUseIpv6ForSiteTest(vpnRouteActive = true, vpnIpv6Enabled = false))
        assertTrue(shouldUseIpv6ForSiteTest(vpnRouteActive = true, vpnIpv6Enabled = true))
    }

    @Test fun probeAddressesRespectVpnIpv6RoutingAndRejectPrivateDnsAnswers() {
        val ipv4 = InetAddress.getByName("8.8.8.8")
        val ipv6 = InetAddress.getByName("2606:4700:4700::1111")
        assertEquals(listOf(ipv4), probeAddresses(arrayOf(ipv6, ipv4), allowIpv6 = false))
        assertEquals(listOf(ipv6, ipv4), probeAddresses(arrayOf(ipv6, ipv4), allowIpv6 = true))
        assertTrue(probeAddresses(arrayOf(InetAddress.getByName("10.0.0.1"), ipv4), allowIpv6 = true).isEmpty())
        assertTrue(probeAddresses(arrayOf(ipv6), allowIpv6 = false).isEmpty())
    }

    @Test fun onlyPublicUnicastAddressesAreEligible() {
        for (address in listOf(
            "10.0.0.1", "100.64.0.1", "127.0.0.1", "169.254.1.1", "172.16.0.1",
            "192.0.0.1", "192.0.0.9", "192.0.2.1",
            "192.168.1.1", "198.18.0.1", "198.51.100.1", "203.0.113.1", "240.0.0.1",
            "224.0.0.1", "::", "::1", "fc00::1", "fe80::1", "ff02::1", "2001::1", "2001:db8::1", "2001:20::1", "2002::1", "3ffe::1", "3fff::1", "5f00::1"
        )) assertFalse(address, isPublicAddress(InetAddress.getByName(address)))

        for (address in listOf("8.8.8.8", "1.1.1.1", "2606:4700:4700::1111", "64:ff9b::808:808")) {
            assertTrue(address, isPublicAddress(InetAddress.getByName(address)))
        }
        assertFalse(isPublicAddress(InetAddress.getByName("64:ff9b::a00:1")))
        assertFalse(isPublicAddress(InetAddress.getByName("64:ff9b:1::a00:1")))
    }
}
