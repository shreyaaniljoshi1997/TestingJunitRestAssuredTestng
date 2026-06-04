package com.sdwan.service;

import com.sdwan.model.Device;
import com.sdwan.model.Tunnel;

import java.util.List;

/**
 * Data-access contract for SD-WAN devices and tunnels.
 * Implemented by the REST client in production; mocked in unit tests.
 */
public interface DeviceRepository {
    List<Device> fetchDevices();
    List<Tunnel> fetchTunnels(String systemIp);
}
