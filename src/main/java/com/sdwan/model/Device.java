package com.sdwan.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Represents a WAN-edge device returned by the SD-WAN vManage REST API.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class Device {

    @JsonProperty("system-ip")
    private String systemIp;

    @JsonProperty("host-name")
    private String hostName;

    @JsonProperty("reachability")
    private String reachability;   // "reachable" | "unreachable"

    @JsonProperty("device-state")
    private String deviceState;    // "active" | "inactive"

    @JsonProperty("site-id")
    private String siteId;

    @JsonProperty("version")
    private String softwareVersion;

    // ── constructors ────────────────────────────────────────────────
    public Device() {}

    public Device(String systemIp, String hostName,
                  String reachability, String deviceState) {
        this.systemIp    = systemIp;
        this.hostName    = hostName;
        this.reachability = reachability;
        this.deviceState  = deviceState;
    }

    // ── helpers ─────────────────────────────────────────────────────
    public boolean isReachable() {
        return "reachable".equalsIgnoreCase(reachability);
    }

    public boolean isActive() {
        return "active".equalsIgnoreCase(deviceState);
    }

    // ── getters / setters ────────────────────────────────────────────
    public String getSystemIp()        { return systemIp; }
    public void   setSystemIp(String v) { this.systemIp = v; }

    public String getHostName()        { return hostName; }
    public void   setHostName(String v) { this.hostName = v; }

    public String getReachability()        { return reachability; }
    public void   setReachability(String v) { this.reachability = v; }

    public String getDeviceState()        { return deviceState; }
    public void   setDeviceState(String v) { this.deviceState = v; }

    public String getSiteId()        { return siteId; }
    public void   setSiteId(String v) { this.siteId = v; }

    public String getSoftwareVersion()        { return softwareVersion; }
    public void   setSoftwareVersion(String v) { this.softwareVersion = v; }

    @Override
    public String toString() {
        return String.format("Device{ip='%s', host='%s', reachability='%s', state='%s'}",
                systemIp, hostName, reachability, deviceState);
    }
}
