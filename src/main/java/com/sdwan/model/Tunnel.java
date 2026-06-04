package com.sdwan.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Represents an SD-WAN data-plane tunnel (BFD / IPSec).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class Tunnel {

    @JsonProperty("src-ip")
    private String srcIp;

    @JsonProperty("dst-ip")
    private String dstIp;

    @JsonProperty("color")
    private String color;      // e.g. "mpls", "biz-internet", "lte"

    @JsonProperty("state")
    private String state;      // "up" | "down"

    @JsonProperty("latency")
    private double latencyMs;

    @JsonProperty("loss")
    private double lossPercent;

    @JsonProperty("jitter")
    private double jitterMs;

    // ── constructors ────────────────────────────────────────────────
    public Tunnel() {}

    public Tunnel(String srcIp, String dstIp, String color, String state) {
        this.srcIp  = srcIp;
        this.dstIp  = dstIp;
        this.color  = color;
        this.state  = state;
    }

    // ── helpers ─────────────────────────────────────────────────────
    public boolean isUp() { return "up".equalsIgnoreCase(state); }

    public boolean meetsLatencySla(double maxMs) {
        return isUp() && latencyMs <= maxMs;
    }

    public boolean meetsLossSla(double maxPct) {
        return isUp() && lossPercent <= maxPct;
    }

    // ── getters / setters ────────────────────────────────────────────
    public String getSrcIp()          { return srcIp; }
    public void   setSrcIp(String v)   { this.srcIp = v; }

    public String getDstIp()          { return dstIp; }
    public void   setDstIp(String v)   { this.dstIp = v; }

    public String getColor()          { return color; }
    public void   setColor(String v)   { this.color = v; }

    public String getState()          { return state; }
    public void   setState(String v)   { this.state = v; }

    public double getLatencyMs()       { return latencyMs; }
    public void   setLatencyMs(double v){ this.latencyMs = v; }

    public double getLossPercent()       { return lossPercent; }
    public void   setLossPercent(double v){ this.lossPercent = v; }

    public double getJitterMs()        { return jitterMs; }
    public void   setJitterMs(double v) { this.jitterMs = v; }

    @Override
    public String toString() {
        return String.format("Tunnel{%s->%s color='%s' state='%s' lat=%.1fms loss=%.1f%%}",
                srcIp, dstIp, color, state, latencyMs, lossPercent);
    }
}
