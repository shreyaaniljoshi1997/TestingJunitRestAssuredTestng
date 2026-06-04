package com.sdwan.service;

import com.sdwan.model.Device;
import com.sdwan.model.Tunnel;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * JUnit 5 unit tests for DeviceService.
 * DeviceRepository is mocked with Mockito — no network calls.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("DeviceService")
class DeviceServiceTest {

    @Mock
    DeviceRepository repository;

    @InjectMocks
    DeviceService service;

    // ── Test data ────────────────────────────────────────────────────

    private final Device EDGE1 = new Device("10.0.0.1", "edge-1", "reachable",  "active");
    private final Device EDGE2 = new Device("10.0.0.2", "edge-2", "reachable",  "active");
    private final Device EDGE3 = new Device("10.0.0.3", "edge-3", "unreachable","inactive");

    private final Tunnel TUNNEL_UP   = buildTunnel("10.0.0.1", "10.0.0.2", "mpls",         "up",   15.0, 0.1);
    private final Tunnel TUNNEL_DOWN = buildTunnel("10.0.0.1", "10.0.0.3", "biz-internet", "down", 0.0,  0.0);
    private final Tunnel TUNNEL_SLOW = buildTunnel("10.0.0.1", "10.0.0.4", "lte",          "up",   250.0,1.5);

    // ── getAllDevices ─────────────────────────────────────────────────

    @Nested
    @DisplayName("getAllDevices()")
    class GetAllDevices {

        @Test
        void returnsAllDevices() {
            when(repository.fetchDevices()).thenReturn(List.of(EDGE1, EDGE2, EDGE3));
            assertThat(service.getAllDevices()).hasSize(3);
        }

        @Test
        void returnsEmptyListWhenNoDevices() {
            when(repository.fetchDevices()).thenReturn(List.of());
            assertThat(service.getAllDevices()).isEmpty();
        }
    }

    // ── getReachableDevices ──────────────────────────────────────────

    @Nested
    @DisplayName("getReachableDevices()")
    class GetReachableDevices {

        @Test
        void filtersToOnlyReachableDevices() {
            when(repository.fetchDevices()).thenReturn(List.of(EDGE1, EDGE2, EDGE3));
            List<Device> result = service.getReachableDevices();
            assertThat(result).hasSize(2)
                    .extracting(Device::getHostName)
                    .containsExactlyInAnyOrder("edge-1", "edge-2");
        }

        @Test
        void excludesUnreachableDevices() {
            when(repository.fetchDevices()).thenReturn(List.of(EDGE1, EDGE2, EDGE3));
            assertThat(service.getReachableDevices())
                    .noneMatch(d -> d.getHostName().equals("edge-3"));
        }
    }

    // ── getUnreachableDevices ────────────────────────────────────────

    @Nested
    @DisplayName("getUnreachableDevices()")
    class GetUnreachableDevices {

        @Test
        void returnsOnlyUnreachableDevices() {
            when(repository.fetchDevices()).thenReturn(List.of(EDGE1, EDGE2, EDGE3));
            assertThat(service.getUnreachableDevices())
                    .hasSize(1)
                    .extracting(Device::getSystemIp)
                    .containsExactly("10.0.0.3");
        }
    }

    // ── getDeviceByIp ────────────────────────────────────────────────

    @Nested
    @DisplayName("getDeviceByIp()")
    class GetDeviceByIp {

        @Test
        void findsExistingDevice() {
            when(repository.fetchDevices()).thenReturn(List.of(EDGE1, EDGE2, EDGE3));
            Device device = service.getDeviceByIp("10.0.0.2");
            assertThat(device.getHostName()).isEqualTo("edge-2");
        }

        @Test
        void throwsWhenNotFound() {
            when(repository.fetchDevices()).thenReturn(List.of(EDGE1));
            assertThrows(IllegalArgumentException.class,
                    () -> service.getDeviceByIp("99.99.99.99"));
        }
    }

    // ── reachabilityRatio ────────────────────────────────────────────

    @Nested
    @DisplayName("reachabilityRatio()")
    class ReachabilityRatio {

        @Test
        void twoOutOfThreeIsApprox66Pct() {
            when(repository.fetchDevices()).thenReturn(List.of(EDGE1, EDGE2, EDGE3));
            assertThat(service.reachabilityRatio()).isCloseTo(0.666, within(0.01));
        }

        @Test
        void allReachableReturns1() {
            when(repository.fetchDevices()).thenReturn(List.of(EDGE1, EDGE2));
            assertThat(service.reachabilityRatio()).isEqualTo(1.0);
        }

        @Test
        void emptyListReturns0() {
            when(repository.fetchDevices()).thenReturn(List.of());
            assertThat(service.reachabilityRatio()).isEqualTo(0.0);
        }
    }

    // ── allTunnelsUp ─────────────────────────────────────────────────

    @Nested
    @DisplayName("allTunnelsUp()")
    class AllTunnelsUp {

        @Test
        void returnsTrueWhenAllUp() {
            when(repository.fetchTunnels("10.0.0.1")).thenReturn(List.of(TUNNEL_UP, TUNNEL_SLOW));
            assertTrue(service.allTunnelsUp("10.0.0.1"));
        }

        @Test
        void returnsFalseWhenAnyDown() {
            when(repository.fetchTunnels("10.0.0.1")).thenReturn(List.of(TUNNEL_UP, TUNNEL_DOWN));
            assertFalse(service.allTunnelsUp("10.0.0.1"));
        }

        @Test
        void returnsFalseWhenNoTunnels() {
            when(repository.fetchTunnels("10.0.0.1")).thenReturn(List.of());
            assertFalse(service.allTunnelsUp("10.0.0.1"));
        }
    }

    // ── tunnelsExceedingLatency ──────────────────────────────────────

    @Nested
    @DisplayName("tunnelsExceedingLatency()")
    class TunnelsExceedingLatency {

        @Test
        void detectsHighLatencyTunnel() {
            when(repository.fetchTunnels("10.0.0.1"))
                    .thenReturn(List.of(TUNNEL_UP, TUNNEL_SLOW));
            List<Tunnel> slow = service.tunnelsExceedingLatency("10.0.0.1", 100.0);
            assertThat(slow).hasSize(1)
                    .extracting(Tunnel::getColor)
                    .containsExactly("lte");
        }

        @Test
        void downTunnelsExcludedFromLatencyCheck() {
            when(repository.fetchTunnels("10.0.0.1"))
                    .thenReturn(List.of(TUNNEL_DOWN));
            // DOWN tunnel has 0 ms but isUp()==false — should not be flagged
            assertThat(service.tunnelsExceedingLatency("10.0.0.1", 1.0)).isEmpty();
        }
    }

    // ── tunnelsByColor ───────────────────────────────────────────────

    @Nested
    @DisplayName("tunnelsByColor()")
    class TunnelsByColor {

        @Test
        void groupsCorrectly() {
            when(repository.fetchTunnels("10.0.0.1"))
                    .thenReturn(List.of(TUNNEL_UP, TUNNEL_DOWN, TUNNEL_SLOW));
            var grouped = service.tunnelsByColor("10.0.0.1");
            assertThat(grouped).containsKeys("mpls", "biz-internet", "lte");
            assertThat(grouped.get("mpls")).hasSize(1);
        }
    }

    // ── helpers ──────────────────────────────────────────────────────

    private static Tunnel buildTunnel(String src, String dst, String color,
                                      String state, double latency, double loss) {
        Tunnel t = new Tunnel(src, dst, color, state);
        t.setLatencyMs(latency);
        t.setLossPercent(loss);
        return t;
    }
}
