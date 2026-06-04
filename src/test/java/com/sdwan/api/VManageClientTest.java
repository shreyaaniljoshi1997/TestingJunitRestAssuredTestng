package com.sdwan.api;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.sdwan.model.Device;
import com.sdwan.model.Tunnel;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.*;

import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static io.restassured.RestAssured.*;
import static org.assertj.core.api.Assertions.*;
import static org.hamcrest.Matchers.*;

/**
 * REST Assured + WireMock integration tests.
 *
 * A WireMock server stands in for the real vManage endpoint.
 * Tests verify HTTP contract (status codes, JSON schema, headers)
 * AND domain parsing (Device / Tunnel objects produced by VManageClient).
 */
@DisplayName("VManageClient — REST Assured + WireMock")
class VManageClientTest {

    static WireMockServer wireMock;
    static String BASE_URL;

    // ── WireMock lifecycle ───────────────────────────────────────────

    @BeforeAll
    static void startWireMock() {
        wireMock = new WireMockServer(WireMockConfiguration.options().dynamicPort());
        wireMock.start();
        BASE_URL = "http://localhost:" + wireMock.port();
        RestAssured.baseURI = BASE_URL;
    }

    @AfterAll
    static void stopWireMock() {
        wireMock.stop();
    }

    @BeforeEach
    void resetStubs() {
        wireMock.resetAll();
        stubAuthEndpoints();
    }

    // ── Stub helpers ─────────────────────────────────────────────────

    private void stubAuthEndpoints() {
        // Session cookie endpoint
        wireMock.stubFor(post(urlEqualTo("/j_security_check"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Set-Cookie", "JSESSIONID=TESTTOKEN; Path=/; HttpOnly")));

        // XSRF token endpoint
        wireMock.stubFor(get(urlEqualTo("/dataservice/client/token"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withBody("mock-xsrf-token")));
    }

    private void stubDevices(String jsonBody) {
        wireMock.stubFor(get(urlEqualTo("/dataservice/device"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(jsonBody)));
    }

    private void stubTunnels(String systemIp, String jsonBody) {
        wireMock.stubFor(get(urlPathEqualTo("/dataservice/device/bfd/sessions"))
                .withQueryParam("deviceId", equalTo(systemIp))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(jsonBody)));
    }

    // ── REST Assured raw HTTP contract tests ─────────────────────────

    @Nested
    @DisplayName("Raw HTTP contract (REST Assured DSL)")
    class RawHttpContract {

        @Test
        @DisplayName("GET /dataservice/device returns 200 and application/json")
        void devicesEndpointReturns200Json() {
            stubDevices(DEVICES_JSON);

            given()
                .cookie("JSESSIONID", "TESTTOKEN")
                .header("X-XSRF-TOKEN", "mock-xsrf-token")
            .when()
                .get("/dataservice/device")
            .then()
                .statusCode(200)
                .contentType(ContentType.JSON)
                .body("data", hasSize(3));
        }

        @Test
        @DisplayName("Device response contains required fields")
        void deviceResponseHasRequiredFields() {
            stubDevices(DEVICES_JSON);

            given()
                .cookie("JSESSIONID", "TESTTOKEN")
            .when()
                .get("/dataservice/device")
            .then()
                .statusCode(200)
                .body("data[0].'system-ip'",   notNullValue())
                .body("data[0].'host-name'",   notNullValue())
                .body("data[0].reachability",  notNullValue());
        }

        @Test
        @DisplayName("BFD sessions endpoint accepts deviceId query param")
        void bfdSessionsAcceptsDeviceIdParam() {
            stubTunnels("10.0.0.1", TUNNELS_JSON);

            given()
                .cookie("JSESSIONID", "TESTTOKEN")
                .queryParam("deviceId", "10.0.0.1")
            .when()
                .get("/dataservice/device/bfd/sessions")
            .then()
                .statusCode(200)
                .body("data", hasSize(2));
        }

        @Test
        @DisplayName("404 response is handled gracefully")
        void missingEndpointReturns404() {
            given()
                .cookie("JSESSIONID", "TESTTOKEN")
            .when()
                .get("/dataservice/nonexistent")
            .then()
                .statusCode(404);
        }
    }

    // ── VManageClient domain-object tests ────────────────────────────

    @Nested
    @DisplayName("VManageClient domain parsing")
    class ClientDomainParsing {

        private VManageClient buildAndLogin() {
            VManageClient client = new VManageClient(BASE_URL, "admin", "password");
            client.login();
            return client;
        }

        @Test
        @DisplayName("fetchDevices() returns correct count")
        void fetchDevicesCount() {
            stubDevices(DEVICES_JSON);
            List<Device> devices = buildAndLogin().fetchDevices();
            assertThat(devices).hasSize(3);
        }

        @Test
        @DisplayName("fetchDevices() maps system-ip correctly")
        void fetchDevicesMapsSystemIp() {
            stubDevices(DEVICES_JSON);
            List<Device> devices = buildAndLogin().fetchDevices();
            assertThat(devices)
                    .extracting(Device::getSystemIp)
                    .containsExactlyInAnyOrder("10.0.0.1", "10.0.0.2", "10.0.0.3");
        }

        @Test
        @DisplayName("fetchDevices() correctly maps reachability")
        void fetchDevicesMapsReachability() {
            stubDevices(DEVICES_JSON);
            List<Device> devices = buildAndLogin().fetchDevices();
            long reachableCount = devices.stream().filter(Device::isReachable).count();
            assertThat(reachableCount).isEqualTo(2);
        }

        @Test
        @DisplayName("fetchTunnels() parses state and color")
        void fetchTunnelsParsesStateAndColor() {
            stubTunnels("10.0.0.1", TUNNELS_JSON);
            List<Tunnel> tunnels = buildAndLogin().fetchTunnels("10.0.0.1");
            assertThat(tunnels).hasSize(2);
            assertThat(tunnels)
                    .extracting(Tunnel::getColor)
                    .containsExactlyInAnyOrder("mpls", "biz-internet");
        }

        @Test
        @DisplayName("fetchTunnels() correctly identifies up/down tunnels")
        void fetchTunnelsIdentifiesUpDown() {
            stubTunnels("10.0.0.1", TUNNELS_JSON);
            List<Tunnel> tunnels = buildAndLogin().fetchTunnels("10.0.0.1");
            assertThat(tunnels.stream().filter(Tunnel::isUp).count()).isEqualTo(1);
            assertThat(tunnels.stream().filter(t -> !t.isUp()).count()).isEqualTo(1);
        }
    }

    // ── Stub JSON payloads ────────────────────────────────────────────

    private static final String DEVICES_JSON = """
            {
              "data": [
                { "system-ip": "10.0.0.1", "host-name": "edge-1",
                  "reachability": "reachable",   "device-state": "active"   },
                { "system-ip": "10.0.0.2", "host-name": "edge-2",
                  "reachability": "reachable",   "device-state": "active"   },
                { "system-ip": "10.0.0.3", "host-name": "edge-3",
                  "reachability": "unreachable", "device-state": "inactive" }
              ]
            }
            """;

    private static final String TUNNELS_JSON = """
            {
              "data": [
                { "src-ip": "10.0.0.1", "dst-ip": "10.0.0.2",
                  "color": "mpls",         "state": "up",   "latency": 14.5, "loss": 0.0 },
                { "src-ip": "10.0.0.1", "dst-ip": "10.0.0.3",
                  "color": "biz-internet", "state": "down", "latency":  0.0, "loss": 100.0 }
              ]
            }
            """;
}
