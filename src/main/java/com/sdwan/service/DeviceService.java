package com.sdwan.service;

import com.sdwan.model.Device;
import com.sdwan.model.Tunnel;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Business-logic layer for SD-WAN device and tunnel operations.
 * Depends on DeviceRepository (injected) so it is unit-testable with Mockito.
 */
public class DeviceService {

    private final DeviceRepository repository;

    public DeviceService(DeviceRepository repository) {
        this.repository = repository;
    }

    // ── Device queries ───────────────────────────────────────────────

    /** Return all registered WAN-edge devices. */
    public List<Device> getAllDevices() {
        return repository.fetchDevices();
    }

    /** Return only reachable devices. */
    public List<Device> getReachableDevices() {
        return repository.fetchDevices().stream()
                .filter(Device::isReachable)
                .collect(Collectors.toList());
    }

    /** Return only unreachable devices. */
    public List<Device> getUnreachableDevices() {
        return repository.fetchDevices().stream()
                .filter(d -> !d.isReachable())
                .collect(Collectors.toList());
    }

    /**
     * Find a device by its system IP.
     * @throws IllegalArgumentException if not found.
     */
    public Device getDeviceByIp(String systemIp) {
        return repository.fetchDevices().stream()
                .filter(d -> systemIp.equals(d.getSystemIp()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Device not found: " + systemIp));
    }

    /** Return reachability ratio (0.0 – 1.0). */
    public double reachabilityRatio() {
        List<Device> all = repository.fetchDevices();
        if (all.isEmpty()) return 0.0;
        long reachable = all.stream().filter(Device::isReachable).count();
        return (double) reachable / all.size();
    }

    // ── Tunnel queries ───────────────────────────────────────────────

    /** Return all tunnels for a device. */
    public List<Tunnel> getTunnels(String systemIp) {
        return repository.fetchTunnels(systemIp);
    }

    /** Return tunnels that are currently down. */
    public List<Tunnel> getDownTunnels(String systemIp) {
        return repository.fetchTunnels(systemIp).stream()
                .filter(t -> !t.isUp())
                .collect(Collectors.toList());
    }

    /** Return true only when ALL tunnels for the device are up. */
    public boolean allTunnelsUp(String systemIp) {
        List<Tunnel> tunnels = repository.fetchTunnels(systemIp);
        return !tunnels.isEmpty() && tunnels.stream().allMatch(Tunnel::isUp);
    }

    /**
     * Return tunnels that violate the latency SLA threshold.
     * @param maxMs maximum acceptable average latency in milliseconds
     */
    public List<Tunnel> tunnelsExceedingLatency(String systemIp, double maxMs) {
        return repository.fetchTunnels(systemIp).stream()
                .filter(t -> t.isUp() && t.getLatencyMs() > maxMs)
                .collect(Collectors.toList());
    }

    /** Group tunnels by transport color. */
    public Map<String, List<Tunnel>> tunnelsByColor(String systemIp) {
        return repository.fetchTunnels(systemIp).stream()
                .collect(Collectors.groupingBy(Tunnel::getColor));
    }
}
