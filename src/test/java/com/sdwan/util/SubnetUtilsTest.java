package com.sdwan.util;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * JUnit 5 unit tests for SubnetUtils.
 * Covers IPv4 validation, CIDR arithmetic, containment, and overlap detection.
 */
@DisplayName("SubnetUtils")
class SubnetUtilsTest {

    // ── isValidIpv4 ──────────────────────────────────────────────────

    @Nested
    @DisplayName("isValidIpv4()")
    class IsValidIpv4 {

        @ParameterizedTest(name = "{0} is valid")
        @ValueSource(strings = {"192.168.1.1", "10.0.0.0", "255.255.255.255", "0.0.0.0", "172.16.0.1"})
        void validAddresses(String ip) {
            assertTrue(SubnetUtils.isValidIpv4(ip));
        }

        @ParameterizedTest(name = "{0} is invalid")
        @ValueSource(strings = {"256.0.0.1", "192.168.1", "192.168.1.1.1", "abc", "", "::1", "192.168.01.1"})
        void invalidAddresses(String ip) {
            assertFalse(SubnetUtils.isValidIpv4(ip));
        }

        @Test
        @DisplayName("null returns false")
        void nullReturnsFalse() {
            assertFalse(SubnetUtils.isValidIpv4(null));
        }
    }

    // ── isValidCidr ──────────────────────────────────────────────────

    @Nested
    @DisplayName("isValidCidr()")
    class IsValidCidr {

        @ParameterizedTest(name = "{0} is valid CIDR")
        @ValueSource(strings = {"10.0.0.0/8", "192.168.0.0/24", "0.0.0.0/0", "10.1.2.3/32"})
        void validCidrs(String cidr) {
            assertTrue(SubnetUtils.isValidCidr(cidr));
        }

        @ParameterizedTest(name = "{0} is invalid CIDR")
        @ValueSource(strings = {"10.0.0.0/33", "999.0.0.0/8", "10.0.0.0", "abc/24", ""})
        void invalidCidrs(String cidr) {
            assertFalse(SubnetUtils.isValidCidr(cidr));
        }
    }

    // ── networkAddress ───────────────────────────────────────────────

    @Nested
    @DisplayName("networkAddress()")
    class NetworkAddress {

        @ParameterizedTest(name = "cidr={0} → {1}")
        @CsvSource({
            "192.168.10.0/24, 192.168.10.0",
            "10.1.2.5/16,     10.1.0.0",
            "172.16.5.7/12,   172.16.0.0",
            "10.0.0.0/8,      10.0.0.0"
        })
        void networkAddressCalculation(String cidr, String expected) {
            assertThat(SubnetUtils.networkAddress(cidr)).isEqualTo(expected);
        }
    }

    // ── broadcastAddress ─────────────────────────────────────────────

    @Nested
    @DisplayName("broadcastAddress()")
    class BroadcastAddress {

        @ParameterizedTest(name = "cidr={0} → {1}")
        @CsvSource({
            "192.168.1.0/24,  192.168.1.255",
            "10.0.0.0/30,     10.0.0.3",
            "172.16.0.0/16,   172.16.255.255"
        })
        void broadcastAddressCalculation(String cidr, String expected) {
            assertThat(SubnetUtils.broadcastAddress(cidr)).isEqualTo(expected);
        }
    }

    // ── usableHosts ──────────────────────────────────────────────────

    @Nested
    @DisplayName("usableHosts()")
    class UsableHosts {

        @ParameterizedTest(name = "/{0} → {1} usable hosts")
        @CsvSource({
            "10.0.0.0/24, 254",
            "10.0.0.0/30, 2",
            "10.0.0.0/32, 0",
            "10.0.0.0/31, 0",
            "10.0.0.0/16, 65534"
        })
        void usableHostCounts(String cidr, long expected) {
            assertThat(SubnetUtils.usableHosts(cidr)).isEqualTo(expected);
        }
    }

    // ── ipInSubnet ───────────────────────────────────────────────────

    @Nested
    @DisplayName("ipInSubnet()")
    class IpInSubnet {

        @Test
        void ipInsideSubnetReturnsTrue() {
            assertTrue(SubnetUtils.ipInSubnet("10.0.1.5", "10.0.0.0/16"));
        }

        @Test
        void networkAddressIsInsideSubnet() {
            assertTrue(SubnetUtils.ipInSubnet("10.0.0.0", "10.0.0.0/24"));
        }

        @Test
        void broadcastAddressIsInsideSubnet() {
            assertTrue(SubnetUtils.ipInSubnet("10.0.0.255", "10.0.0.0/24"));
        }

        @Test
        void ipOutsideSubnetReturnsFalse() {
            assertFalse(SubnetUtils.ipInSubnet("172.16.0.1", "10.0.0.0/8"));
        }

        @Test
        void invalidIpReturnsFalse() {
            assertFalse(SubnetUtils.ipInSubnet("bad-ip", "10.0.0.0/8"));
        }
    }

    // ── overlaps ─────────────────────────────────────────────────────

    @Nested
    @DisplayName("overlaps() and findOverlaps()")
    class Overlaps {

        @Test
        void supernetAndSubnetOverlap() {
            assertTrue(SubnetUtils.overlaps("10.0.0.0/16", "10.0.1.0/24"));
        }

        @Test
        void distinctSubnetsDoNotOverlap() {
            assertFalse(SubnetUtils.overlaps("10.0.0.0/24", "10.0.1.0/24"));
        }

        @Test
        void findOverlapsReturnsAllConflictingPairs() {
            List<String> cidrs = List.of(
                    "10.0.0.0/16",
                    "10.0.1.0/24",   // inside /16
                    "192.168.0.0/24",
                    "192.168.0.128/25" // inside /24
            );
            List<String[]> overlaps = SubnetUtils.findOverlaps(cidrs);
            assertThat(overlaps).hasSize(2);
        }

        @Test
        void findOverlapsNoConflicts() {
            List<String> cidrs = List.of("10.0.0.0/24", "10.0.1.0/24", "172.16.0.0/24");
            assertThat(SubnetUtils.findOverlaps(cidrs)).isEmpty();
        }
    }
}
