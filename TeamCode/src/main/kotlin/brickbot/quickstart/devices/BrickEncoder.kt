package brickbot.quickstart.devices

import com.qualcomm.robotcore.hardware.DcMotorControllerEx
import com.qualcomm.robotcore.hardware.DcMotorEx
import com.qualcomm.robotcore.hardware.HardwareDevice
import com.qualcomm.robotcore.hardware.HardwareMap

/**
 * Read-only access to the encoder on a motor port. [deviceName] is the configuration name of the
 * motor on that port; it may be the same name as a [BrickMotor] (DeviceManager keys by type + name).
 *
 * Reads go through the motor controller by port, so they are raw: the direction of a motor
 * sharing the port does not affect them. [reset] and [setReversed] are software only and never
 * change the motor's run mode or direction.
 */
class BrickEncoder(deviceName: String): HardwareDevice, BrickDevice(deviceName) {
    private lateinit var motor: DcMotorEx
    private lateinit var controller: DcMotorControllerEx
    private var port = 0

    private var offset = 0
    private var sign = 1

    override fun init(hwMap: HardwareMap) {
        motor = hwMap.get(DcMotorEx::class.java, deviceName)
        controller = motor.controller as DcMotorControllerEx
        port = motor.portNumber
    }

    private fun rawPosition(): Int = controller.getMotorCurrentPosition(port)

    /** @return ticks since the last [reset], with the sign set by [setReversed]. */
    fun getCurrentPosition(): Int = sign * (rawPosition() - offset)

    /** @return velocity in ticks per second, with the sign set by [setReversed]. */
    fun getVelocity(): Double = sign * controller.getMotorVelocity(port)

    /** Makes the current position read as 0. Software only. */
    fun reset() {
        offset = rawPosition()
    }

    /** Flips the sign of position and velocity. Software only. */
    fun setReversed(reversed: Boolean) {
        sign = if (reversed) -1 else 1
    }

    fun isReversed(): Boolean = sign < 0

    override fun getManufacturer(): HardwareDevice.Manufacturer? = motor.manufacturer

    override fun getConnectionInfo(): String? = motor.connectionInfo

    override fun getVersion(): Int = motor.version

    override fun resetDeviceConfigurationForOpMode() {
        motor.resetDeviceConfigurationForOpMode()
    }

    override fun close() {
        motor.close()
    }
}
