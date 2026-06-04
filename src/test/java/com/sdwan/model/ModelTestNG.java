package com.sdwan.model;

import org.testng.annotations.*;
import org.testng.Assert;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * TestNG tests for the Device and Tunnel model classes.
 * Demonstrates @BeforeClass, @DataProvider, @Test(groups), and soft assertions.
 */
public class ModelTestNG {

    // ── Setup ────────────────────────────────────────────────────────

    private Device reachableDevice;
    private Device unreachableDevice;
    private List<Tunnel> tunnels;

    @BeforeClass
    public void setUp() {
        reachableDevice   = new Device("10.0.0.1", "edge-1", "reachable", "active");
        unreachableDevice = new Device("10.0.0.2", "edge-2", "unreachable", "inactive");

        tunnels = new ArrayList<>();
        Tunnel up = new Tunnel("10.0.0.1", "10.0.0.2", "mpls", "up");
        up.setLatencyMs(12.5);
        up.setLossPercent(0.0);
        up.setJitterMs(1.2);
        tunnels.add(up);

        Tunnel down = new Tunnel("10.0.0.1", "10.0.0.3", "biz-internet", "down");
        down.setLatencyMs(0.0);
        down.setLossPercent(100.0);
        tunnels.add(down);

        Tunnel lte = new Tunnel("10.0.0.1", "10.0.0.4", "lte", "up");
        lte.setLatencyMs(95.0);
        lte.setLossPercent(0.5);
        tunnels.add(lte);
    }

    // ── Device model tests ───────────────────────────────────────────

    @Test(groups = "device")
    public void reachableDeviceIsReachable() {
        Assert.assertTrue(reachableDevice.isReachable(),
                "Device with 'reachable' status should report isReachable()=true");
    }

    @Test(groups = "device")
    public void unreachableDeviceIsNotReachable() {
        Assert.assertFalse(unreachableDevice.isReachable());
    }

    @Test(groups = "device")
    public void reachableDeviceIsActive() {
        Assert.assertTrue(reachableDevice.isActive());
    }

    @Test(groups = "device")
    public void unreachableDeviceIsNotActive() {
        Assert.assertFalse(unreachableDevice.isActive());
    }

    @Test(groups = "device")
    public void deviceToStringContainsHostName() {
        assertThat(reachableDevice.toString()).contains("edge-1");
    }

    @Test(groups = "device")
    public void deviceGettersReturnCorrectValues() {
        Assert.assertEquals(reachableDevice.getSystemIp(), "10.0.0.1");
        Assert.assertEquals(reachableDevice.getHostName(), "edge-1");
        Assert.assertEquals(reachableDevice.getReachability(), "reachable");
        Assert.assertEquals(reachableDevice.getDeviceState(), "active");
    }

    // ── Tunnel model tests ───────────────────────────────────────────

    @Test(groups = "tunnel")
    public void upTunnelReportsIsUp() {
        Assert.assertTrue(tunnels.get(0).isUp());
    }

    @Test(groups = "tunnel")
    public void downTunnelReportsNotUp() {
        Assert.assertFalse(tunnels.get(1).isUp());
    }

    @Test(groups = "tunnel")
    public void tunnelMeetsLatencySlaWhenUnderThreshold() {
        Tunnel t = tunnels.get(0); // latency = 12.5 ms
        Assert.assertTrue(t.meetsLatencySla(50.0));
    }

    @Test(groups = "tunnel")
    public void tunnelFailsLatencySlaWhenOverThreshold() {
        Tunnel t = tunnels.get(0); // latency = 12.5 ms
        Assert.assertFalse(t.meetsLatencySla(10.0));
    }

    @Test(groups = "tunnel")
    public void downTunnelFailsLatencySlaRegardlessOfThreshold() {
        Tunnel down = tunnels.get(1); // state = down
        Assert.assertFalse(down.meetsLatencySla(999.0),
                "A DOWN tunnel must always fail the latency SLA");
    }

    @Test(groups = "tunnel")
    public void tunnelMeetsLossSlaWhenUnderThreshold() {
        Tunnel lte = tunnels.get(2); // loss = 0.5%
        Assert.assertTrue(lte.meetsLossSla(1.0));
    }

    @Test(groups = "tunnel")
    public void tunnelFailsLossSlaWhenOverThreshold() {
        Tunnel lte = tunnels.get(2); // loss = 0.5%
        Assert.assertFalse(lte.meetsLossSla(0.3));
    }

    // ── DataProvider: latency SLA boundary tests ─────────────────────

    @DataProvider(name = "latencyThresholds")
    public Object[][] latencyThresholds() {
        return new Object[][] {
            // { latencyMs, threshold, expectedResult }
            { 10.0,  50.0, true  },
            { 50.0,  50.0, true  },   // exactly at threshold passes
            { 50.1,  50.0, false },
            { 100.0, 200.0, true },
            { 250.0, 100.0, false },
        };
    }

    @Test(dataProvider = "latencyThresholds", groups = "tunnel")
    public void latencySlaParameterized(double latencyMs, double threshold, boolean expected) {
        Tunnel t = new Tunnel("1.1.1.1", "2.2.2.2", "mpls", "up");
        t.setLatencyMs(latencyMs);
        Assert.assertEquals(t.meetsLatencySla(threshold), expected,
                String.format("latency=%.1f threshold=%.1f should be %b", latencyMs, threshold, expected));
    }

    // ── DataProvider: loss SLA boundary tests ────────────────────────

    @DataProvider(name = "lossThresholds")
    public Object[][] lossThresholds() {
        return new Object[][] {
            { 0.0,  1.0,  true  },
            { 1.0,  1.0,  true  },   // exactly at threshold
            { 1.01, 1.0,  false },
            { 5.0,  10.0, true  },
        };
    }

    @Test(dataProvider = "lossThresholds", groups = "tunnel")
    public void lossSlaParameterized(double lossPercent, double threshold, boolean expected) {
        Tunnel t = new Tunnel("1.1.1.1", "2.2.2.2", "mpls", "up");
        t.setLossPercent(lossPercent);
        Assert.assertEquals(t.meetsLossSla(threshold), expected);
    }

    // ── AfterClass ───────────────────────────────────────────────────

    @AfterClass
    public void tearDown() {
        tunnels.clear();
    }
}
