package brickbot.quickstart.devices

import com.qualcomm.robotcore.hardware.DcMotorEx
import com.qualcomm.robotcore.hardware.HardwareDevice
import com.qualcomm.robotcore.hardware.HardwareMap

/**
 * Read-only access to the encoder port of a motor port.
 *
 * The encoder is read through the motor device of that port, so [deviceName] is the configuration
 * name of the motor on that port. It may be the same name as a [BrickMotor] (e.g. an external
 * encoder plugged into a drive motor's encoder port).
 *
 * Reset and direction are handled in software, so this class never changes the motor's run mode
 * or direction (which would affect the motor that shares the port).
 */
class BrickEncoder(deviceName: String): HardwareDevice, BrickDevice(deviceName) {
    private lateinit var motor: DcMotorEx

    private var offset = 0
    private var sign = 1

    override fun init(hwMap: HardwareMap) {
        motor = hwMap.get(DcMotorEx::class.java, deviceName)
    }

    /**
     * @param reversed true to invert the sign of the position and velocity.
     */
    fun setReversed(reversed: Boolean) {
        val newSign = if (reversed) -1 else 1
        if (newSign != sign) {
            // Keep the same zero point: the reading simply changes sign.
            offset = -offset
            sign = newSign
        }
    }

    /**
     * @return the position in ticks since the last [reset] (or since init).
     */
    fun getCurrentPosition(): Int {
        return sign * motor.currentPosition - offset
    }

    /**
     * @return the velocity in ticks per second.
     */
    fun getVelocity(): Double {
        return sign * motor.velocity
    }

    /**
     * Sets the current position to 0 without touching the motor's run mode.
     */
    fun reset() {
        offset = sign * motor.currentPosition
    }

    override fun getManufacturer(): HardwareDevice.Manufacturer? {
        return motor.manufacturer
    }

    override fun getConnectionInfo(): String? {
        return motor.connectionInfo
    }

    override fun getVersion(): Int {
        return motor.version
    }

    override fun resetDeviceConfigurationForOpMode() {
        motor.resetDeviceConfigurationForOpMode()
    }

    override fun close() {
        motor.close()
    }
}
