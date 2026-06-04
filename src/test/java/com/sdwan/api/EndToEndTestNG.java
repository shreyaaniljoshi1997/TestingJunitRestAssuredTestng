package com.sdwan.api;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.sdwan.model.Device;
import com.sdwan.model.Tunnel;
import com.sdwan.service.DeviceService;
import io.restassured.RestAssured;
import io.restassured.response.Response;
import org.testng.Assert;
import org.testng.annotations.*;
import org.testng.asserts.SoftAssert;

import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static io.restassured.RestAssured.*;

/**
 * TestNG end-to-end suite exercising DeviceService + VManageClient
 * against a WireMock HTTP server.
 *
 * Demonstrates: @BeforeSuite, @BeforeMethod, @AfterSuite,
 *               soft assertions, @DataProvider, and @Test(priority).
 */
public class EndToEndTestNG {

    private static WireMockServer wireMock;
    private static String BASE_URL;

    private VManageClient client;
    private DeviceService service;

    // ── Suite lifecycle ──────────────────────────────────────────────

    @BeforeSuite
    public void startServer() {
        wireMock = new WireMockServer(WireMockConfiguration.options().dynamicPort());
        wireMock.start();
        BASE_URL = "http://localhost:" + wireMock.port();
        RestAssured.baseURI = BASE_URL;
    }

    @AfterSuite
    public void stopServer() {
        if (wireMock != null) wireMock.stop();
    }

    @BeforeMethod
    public void setupStubsAndClient() {
        wireMock.resetAll();

        // Auth stubs
        wireMock.stubFor(post(urlEqualTo("/j_security_check"))
                .willReturn(aResponse().withStatus(200)
                        .withHeader("Set-Cookie", "JSESSIONID=E2ETOKEN; Path=/")));
        wireMock.stubFor(get(urlEqualTo("/dataservice/client/token"))
                .willReturn(aResponse().withStatus(200).withBody("e2e-xsrf")));

        // Data stubs
        wireMock.stubFor(get(urlEqualTo("/dataservice/device"))
                .willReturn(aResponse().withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(DEVICES_JSON)));

        wireMock.stubFor(get(urlPathEqualTo("/dataservice/device/bfd/sessions"))
                .withQueryParam("deviceId", equalTo("10.0.0.1"))
                .willReturn(aResponse().withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(TUNNELS_10_0_0_1)));

        wireMock.stubFor(get(urlPathEqualTo("/dataservice/device/bfd/sessions"))
                .withQueryParam("deviceId", equalTo("10.0.0.2"))
                .willReturn(aResponse().withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(TUNNELS_10_0_0_2)));

        client  = new VManageClient(BASE_URL, "admin", "pass");
        client.login();
        service = new DeviceService(new VManageAdapter(client));
    }

    // ── Priority 1: Login & connectivity ────────────────────────────

    @Test(priority = 1, description = "vManage login flow completes without error")
    public void loginSucceeds() {
        // No exception thrown by setUp means login worked
        Assert.assertNotNull(client, "Client should be initialized after login");
    }

    @Test(priority = 1, description = "GET /dataservice/device returns HTTP 200")
    public void devicesEndpointReturns200() {
        Response resp = given()
                .cookie("JSESSIONID", "E2ETOKEN")
                .header("X-XSRF-TOKEN", "e2e-xsrf")
                .when()
                .get("/dataservice/device");
        Assert.assertEquals(resp.statusCode(), 200);
    }

    // ── Priority 2: Device inventory ────────────────────────────────

    @Test(priority = 2, description = "Inventory lists expected device count")
    public void inventoryContainsAllDevices() {
        List<Device> devices = service.getAllDevices();
        Assert.assertEquals(devices.size(), 3, "Expected 3 devices in inventory");
    }

    @Test(priority = 2, description = "Reachability ratio is 2/3")
    public void reachabilityRatioIsCorrect() {
        double ratio = service.reachabilityRatio();
        Assert.assertEquals(ratio, 2.0 / 3.0, 0.01);
    }

    @Test(priority = 2, description = "Exactly 2 devices are reachable")
    public void exactlyTwoDevicesReachable() {
        Assert.assertEquals(service.getReachableDevices().size(), 2);
    }

    @Test(priority = 2, description = "Exactly 1 device is unreachable")
    public void exactlyOneDeviceUnreachable() {
        List<Device> unreachable = service.getUnreachableDevices();
        Assert.assertEquals(unreachable.size(), 1);
        Assert.assertEquals(unreachable.get(0).getHostName(), "edge-3");
    }

    // ── Priority 3: Tunnel health SLA checks (soft assertions) ───────

    @Test(priority = 3, description = "edge-1 tunnels meet latency and loss SLA")
    public void edge1TunnelsSatisfySla() {
        SoftAssert soft = new SoftAssert();
        List<Tunnel> tunnels = client.fetchTunnels("10.0.0.1");

        for (Tunnel t : tunnels) {
            if (t.isUp()) {
                soft.assertTrue(t.meetsLatencySla(200.0),
                        "Tunnel " + t.getColor() + " exceeds latency SLA");
                soft.assertTrue(t.meetsLossSla(2.0),
                        "Tunnel " + t.getColor() + " exceeds loss SLA");
            }
        }
        soft.assertAll();
    }

    @Test(priority = 3, description = "edge-1 has at least one UP tunnel")
    public void edge1HasAtLeastOneUpTunnel() {
        Assert.assertTrue(service.allTunnelsUp("10.0.0.1"),
                "All edge-1 tunnels should be up in this test scenario");
    }

    @Test(priority = 3, description = "Slow LTE tunnel on edge-2 flagged by latency check")
    public void edge2SlowTunnelDetected() {
        List<Tunnel> slowTunnels = service.tunnelsExceedingLatency("10.0.0.2", 100.0);
        Assert.assertFalse(slowTunnels.isEmpty(), "Expected at least one slow tunnel on edge-2");
        Assert.assertEquals(slowTunnels.get(0).getColor(), "lte");
    }

    // ── DataProvider: per-device reachability check ──────────────────

    @DataProvider(name = "deviceReachability")
    public Object[][] deviceReachabilityData() {
        return new Object[][] {
            { "10.0.0.1", "edge-1", true  },
            { "10.0.0.2", "edge-2", true  },
            { "10.0.0.3", "edge-3", false },
        };
    }

    @Test(dataProvider = "deviceReachability",
          description = "Per-device reachability status is correct")
    public void deviceReachabilityStatus(String ip, String hostname, boolean expectedReachable) {
        Device device = service.getDeviceByIp(ip);
        Assert.assertEquals(device.isReachable(), expectedReachable,
                hostname + " reachability mismatch");
        Assert.assertEquals(device.getHostName(), hostname);
    }

    // ── Helper adapter: wraps VManageClient as DeviceRepository ──────

    private record VManageAdapter(VManageClient client) implements com.sdwan.service.DeviceRepository {
        @Override
        public List<Device> fetchDevices() { return client.fetchDevices(); }
        @Override
        public List<Tunnel> fetchTunnels(String systemIp) { return client.fetchTunnels(systemIp); }
    }

    // ── Stub JSON ─────────────────────────────────────────────────────

    private static final String DEVICES_JSON = """
            {"data":[
              {"system-ip":"10.0.0.1","host-name":"edge-1","reachability":"reachable","device-state":"active"},
              {"system-ip":"10.0.0.2","host-name":"edge-2","reachability":"reachable","device-state":"active"},
              {"system-ip":"10.0.0.3","host-name":"edge-3","reachability":"unreachable","device-state":"inactive"}
            ]}""";

    private static final String TUNNELS_10_0_0_1 = """
            {"data":[
              {"src-ip":"10.0.0.1","dst-ip":"10.0.0.2","color":"mpls","state":"up","latency":18.0,"loss":0.0},
              {"src-ip":"10.0.0.1","dst-ip":"10.0.0.3","color":"biz-internet","state":"up","latency":42.0,"loss":0.2}
            ]}""";

    private static final String TUNNELS_10_0_0_2 = """
            {"data":[
              {"src-ip":"10.0.0.2","dst-ip":"10.0.0.1","color":"mpls","state":"up","latency":20.0,"loss":0.0},
              {"src-ip":"10.0.0.2","dst-ip":"10.0.0.4","color":"lte","state":"up","latency":220.0,"loss":1.8}
            ]}""";
}
