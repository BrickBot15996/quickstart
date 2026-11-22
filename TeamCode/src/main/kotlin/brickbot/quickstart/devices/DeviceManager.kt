package brickbot.quickstart.devices

import com.qualcomm.robotcore.hardware.HardwareMap

object DeviceManager {
    private var deviceList = mutableMapOf<String, BrickDevice>()

    /**
     * This method adds a device to the device map.
     * Devices are keyed by wrapper type AND name: a second wrapper of the same type with the same
     * name replaces the first, but different wrapper types may share a name. This lets a
     * BrickEncoder read the encoder port of a motor that is also wrapped as a BrickMotor.
     * @param device The device to add to the map.
     */
    fun addDevice(device: BrickDevice) {
        deviceList["${device::class.java.simpleName}:${device.deviceName}"] = device
    }

    fun clear() {
        deviceList.clear()
    }

    fun initDevices(hardwareMap: HardwareMap) {
        deviceList.values.forEach { it.init(hardwareMap) }
    }
}