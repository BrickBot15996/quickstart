package brickbot.quickstart.devices

import com.qualcomm.robotcore.hardware.DigitalChannel
import com.qualcomm.robotcore.hardware.DigitalChannelController
import com.qualcomm.robotcore.hardware.HardwareDevice
import com.qualcomm.robotcore.hardware.HardwareMap

/**
 * Wrapper for a digital port (break beam, limit switch, touch sensor...).
 *
 * The channel is set to INPUT in [init]. [getState] returns the raw logic level, while [isActive]
 * returns the level flipped by [setInverted], so subsystem code can ask "is a ball there?"
 * without knowing whether the sensor is active-low or active-high.
 *
 * On a hub in MANUAL bulk-caching mode, reads come from the bulk cache (cleared once per loop).
 */
class BrickDigitalChannel @JvmOverloads constructor(
    deviceName: String,
    private var inverted: Boolean = false
) : DigitalChannel, BrickDevice(deviceName) {
    private lateinit var channel: DigitalChannel

    override fun init(hwMap: HardwareMap) {
        channel = hwMap.get(DigitalChannel::class.java, deviceName)
        channel.mode = DigitalChannel.Mode.INPUT
    }

    /**
     * Software-only flag; safe to call before [init] (e.g. in a constructor).
     * @param inverted true if the sensor is active when the line reads LOW (false).
     */
    fun setInverted(inverted: Boolean) {
        this.inverted = inverted
    }

    fun isInverted(): Boolean = inverted

    /** @return the logic level adjusted by [setInverted]: true means the sensor is triggered. */
    fun isActive(): Boolean = channel.state != inverted

    /** @return the raw logic level (true = HIGH). */
    override fun getState(): Boolean = channel.state

    override fun setState(state: Boolean) {
        channel.state = state
    }

    override fun getMode(): DigitalChannel.Mode? = channel.mode

    override fun setMode(mode: DigitalChannel.Mode?) {
        channel.mode = mode
    }

    @Deprecated("Use setMode(DigitalChannel.Mode)")
    @Suppress("DEPRECATION")
    override fun setMode(mode: DigitalChannelController.Mode?) {
        channel.setMode(mode)
    }

    override fun getManufacturer(): HardwareDevice.Manufacturer? = channel.manufacturer

    override fun getConnectionInfo(): String? = channel.connectionInfo

    override fun getVersion(): Int = channel.version

    override fun resetDeviceConfigurationForOpMode() {
        channel.resetDeviceConfigurationForOpMode()
    }

    override fun close() {
        channel.close()
    }
}
