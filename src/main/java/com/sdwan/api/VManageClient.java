package com.sdwan.api;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sdwan.model.Device;
import com.sdwan.model.Tunnel;
import com.sdwan.service.DeviceRepository;

import java.util.List;
import java.util.Map;

/**
 * Production DeviceRepository backed by the vManage REST API.
 * REST Assured is used for HTTP calls; Jackson handles JSON binding.
 *
 * Usage:
 *   VManageClient client = new VManageClient("https://vmanage:8443", "admin", "pass");
 *   client.login();
 *   List<Device> devices = client.fetchDevices();
 */
public class VManageClient implements DeviceRepository {

    private final String baseUrl;
    private final String username;
    private final String password;
    private final ObjectMapper mapper = new ObjectMapper();

    // REST Assured RequestSpecification is constructed lazily after login
    private io.restassured.specification.RequestSpecification spec;

    public VManageClient(String baseUrl, String username, String password) {
        this.baseUrl  = baseUrl.replaceAll("/$", "");
        this.username = username;
        this.password = password;
    }

    // ── Authentication ───────────────────────────────────────────────

    /**
     * POST /j_security_check — sets session cookie and XSRF token.
     * Must be called before any data-plane methods.
     */
    public void login() {
        // Step 1: session cookie
        io.restassured.response.Response authResp =
            io.restassured.RestAssured
                .given()
                    .baseUri(baseUrl)
                    .relaxedHTTPSValidation()
                    .contentType("application/x-www-form-urlencoded")
                    .formParam("j_username", username)
                    .formParam("j_password", password)
                .when()
                    .post("/j_security_check")
                .then()
                    .statusCode(200)
                    .extract().response();

        String jsessionId = authResp.cookie("JSESSIONID");

        // Step 2: XSRF token
        String token =
            io.restassured.RestAssured
                .given()
                    .baseUri(baseUrl)
                    .relaxedHTTPSValidation()
                    .cookie("JSESSIONID", jsessionId)
                .when()
                    .get("/dataservice/client/token")
                .then()
                    .statusCode(200)
                    .extract().asString();

        // Build shared spec with auth headers
        spec = io.restassured.RestAssured
                .given()
                    .baseUri(baseUrl)
                    .relaxedHTTPSValidation()
                    .cookie("JSESSIONID", jsessionId)
                    .header("X-XSRF-TOKEN", token)
                    .accept("application/json");
    }

    // ── Data methods ─────────────────────────────────────────────────

    @Override
    public List<Device> fetchDevices() {
        String body = spec
            .when()
                .get("/dataservice/device")
            .then()
                .statusCode(200)
                .extract().asString();

        return parseDataArray(body, new TypeReference<>() {});
    }

    @Override
    public List<Tunnel> fetchTunnels(String systemIp) {
        String body = spec
            .queryParam("deviceId", systemIp)
            .when()
                .get("/dataservice/device/bfd/sessions")
            .then()
                .statusCode(200)
                .extract().asString();

        return parseDataArray(body, new TypeReference<>() {});
    }

    public Map<String, Object> getDeviceHealth(String systemIp) {
        String body = spec
            .queryParam("deviceId", systemIp)
            .when()
                .get("/dataservice/device/system/synced/status")
            .then()
                .statusCode(200)
                .extract().asString();

        return parseDataArray(body, new TypeReference<Map<String, Object>>() {})
                .stream().findFirst().orElse(Map.of());
    }

    // ── Private helpers ──────────────────────────────────────────────

    private <T> List<T> parseDataArray(String json, TypeReference<List<T>> typeRef) {
        try {
            JsonNode root = mapper.readTree(json);
            JsonNode data = root.path("data");
            return mapper.convertValue(data, typeRef);
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse API response", e);
        }
    }
}
