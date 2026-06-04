package com.sdwan.util;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;

/**
 * Lightweight IPv4 subnet utilities.
 * No external dependencies — pure Java.
 */
public final class SubnetUtils {

    private SubnetUtils() {}

    // ── Validation ───────────────────────────────────────────────────

    /**
     * Returns true if the string is a valid dotted-decimal IPv4 address.
     */
    public static boolean isValidIpv4(String address) {
        if (address == null || address.isBlank()) return false;
        String[] parts = address.split("\\.", -1);
        if (parts.length != 4) return false;
        try {
            for (String part : parts) {
                int val = Integer.parseInt(part);
                if (val < 0 || val > 255) return false;
                // reject leading zeros (e.g. "01")
                if (part.length() > 1 && part.startsWith("0")) return false;
            }
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * Returns true if the string is a valid CIDR block (e.g. "10.0.0.0/8").
     */
    public static boolean isValidCidr(String cidr) {
        if (cidr == null || !cidr.contains("/")) return false;
        String[] parts = cidr.split("/", 2);
        if (!isValidIpv4(parts[0])) return false;
        try {
            int prefix = Integer.parseInt(parts[1]);
            return prefix >= 0 && prefix <= 32;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    // ── Subnet arithmetic ────────────────────────────────────────────

    /**
     * Returns the integer prefix length from a CIDR string.
     */
    public static int prefixLength(String cidr) {
        return Integer.parseInt(cidr.split("/")[1]);
    }

    /**
     * Returns the network address for a CIDR block.
     * Example: "192.168.1.5/24" → "192.168.1.0"
     */
    public static String networkAddress(String cidr) {
        long[] parts = parseCidr(cidr);
        long netmask  = parts[1];
        long network  = parts[0] & netmask;
        return longToIp(network);
    }

    /**
     * Returns the broadcast address for a CIDR block.
     */
    public static String broadcastAddress(String cidr) {
        long[] parts   = parseCidr(cidr);
        long netmask   = parts[1];
        long network   = parts[0] & netmask;
        long broadcast = network | (~netmask & 0xFFFFFFFFL);
        return longToIp(broadcast);
    }

    /**
     * Returns the number of usable host addresses in the subnet.
     * /32 → 0, /31 → 0, otherwise 2^(32-prefix) - 2
     */
    public static long usableHosts(String cidr) {
        int prefix = prefixLength(cidr);
        if (prefix >= 31) return 0;
        return (1L << (32 - prefix)) - 2;
    }

    /**
     * Returns true if {@code ip} falls within {@code cidr}.
     */
    public static boolean ipInSubnet(String ip, String cidr) {
        if (!isValidIpv4(ip) || !isValidCidr(cidr)) return false;
        long[] parts  = parseCidr(cidr);
        long netmask  = parts[1];
        long network  = parts[0] & netmask;
        long address  = ipToLong(ip);
        return (address & netmask) == network;
    }

    /**
     * Returns true if the two CIDR blocks overlap.
     */
    public static boolean overlaps(String cidr1, String cidr2) {
        return ipInSubnet(networkAddress(cidr1), cidr2)
            || ipInSubnet(networkAddress(cidr2), cidr1)
            || ipInSubnet(broadcastAddress(cidr1), cidr2)
            || ipInSubnet(broadcastAddress(cidr2), cidr1);
    }

    /**
     * Returns all pairs of overlapping CIDRs from the given list.
     */
    public static List<String[]> findOverlaps(List<String> cidrs) {
        List<String[]> result = new ArrayList<>();
        for (int i = 0; i < cidrs.size(); i++) {
            for (int j = i + 1; j < cidrs.size(); j++) {
                if (overlaps(cidrs.get(i), cidrs.get(j))) {
                    result.add(new String[]{cidrs.get(i), cidrs.get(j)});
                }
            }
        }
        return result;
    }

    // ── Private helpers ──────────────────────────────────────────────

    /** Parse a CIDR string into [hostBits, netmaskBits]. */
    private static long[] parseCidr(String cidr) {
        String[] parts = cidr.split("/");
        long address = ipToLong(parts[0]);
        int  prefix  = Integer.parseInt(parts[1]);
        long netmask = prefix == 0 ? 0L : (0xFFFFFFFFL << (32 - prefix)) & 0xFFFFFFFFL;
        return new long[]{address, netmask};
    }

    public static long ipToLong(String ip) {
        String[] octets = ip.split("\\.");
        long result = 0;
        for (String octet : octets) {
            result = (result << 8) | Integer.parseInt(octet);
        }
        return result & 0xFFFFFFFFL;
    }

    public static String longToIp(long address) {
        return String.format("%d.%d.%d.%d",
                (address >> 24) & 0xFF,
                (address >> 16) & 0xFF,
                (address >>  8) & 0xFF,
                 address        & 0xFF);
    }
}
