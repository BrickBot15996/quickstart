package brickbot.quickstart.follower

import com.qualcomm.hardware.gobilda.GoBildaPinpointDriver
import com.qualcomm.robotcore.hardware.HardwareMap
import org.firstinspires.ftc.robotcore.external.navigation.AngleUnit
import org.firstinspires.ftc.robotcore.external.navigation.DistanceUnit
import org.firstinspires.ftc.robotcore.external.navigation.Pose2D
import org.firstinspires.ftc.robotcore.external.navigation.UnnormalizedAngleUnit

/**
 * Localizer for a goBILDA Pinpoint named "pinpoint". To use it with `@Localizer`, extend it and
 * override `init(hwMap)` to set the pod offsets and directions after calling `super.init(hwMap)`.
 */
open class PinpointLocalizer: Localizer {
    private lateinit var pinpoint: GoBildaPinpointDriver
    private lateinit var hardwareMap: HardwareMap

    fun setHardwareMap(hwMap: HardwareMap): PinpointLocalizer {
        hardwareMap = hwMap
        return this
    }

    fun setOffsets(xOffset: Double, yOffset: Double, distanceUnit: DistanceUnit) {
        pinpoint.setOffsets(xOffset, yOffset, distanceUnit)
    }

    fun reset() {
        pinpoint.resetPosAndIMU()
    }

    fun setPosition(distanceUnit: DistanceUnit, angleUnit: AngleUnit, x: Double, y: Double, heading: Double) {
        pinpoint.position = Pose2D(distanceUnit, x, y, angleUnit, heading)
    }

    override fun getPosition(): Pose {
        return Pose(pinpoint.position)
    }

    override fun getXVelocity(): Double {
        return pinpoint.getVelX(DistanceUnit.CM)
    }

    override fun getYVelocity(): Double {
        return pinpoint.getVelY(DistanceUnit.CM)
    }

    override fun getAngularVelocity(): Double {
        return pinpoint.getHeadingVelocity(UnnormalizedAngleUnit.DEGREES)
    }

    @JvmOverloads
    fun getX(distanceUnit: DistanceUnit = DistanceUnit.CM): Double {
        return pinpoint.getPosX(distanceUnit)
    }

    @JvmOverloads
    fun getY(distanceUnit: DistanceUnit = DistanceUnit.CM): Double {
        return pinpoint.getPosY(distanceUnit)
    }

    @JvmOverloads
    fun getHeading(unnormalizedAngleUnit: UnnormalizedAngleUnit = UnnormalizedAngleUnit.DEGREES): Double {
        return pinpoint.getHeading(unnormalizedAngleUnit)
    }

    fun setEncoderDirection(directionForward: GoBildaPinpointDriver.EncoderDirection, directionStrafe: GoBildaPinpointDriver.EncoderDirection) {
        pinpoint.setEncoderDirections(directionForward, directionStrafe)
    }

    fun setEncoderOffsets(offsetStrafe: Double, offsetForward: Double, distanceUnit: DistanceUnit) {
        pinpoint.setOffsets(offsetStrafe, offsetForward, distanceUnit)
    }

    override fun init(hwMap: HardwareMap) {
        setHardwareMap(hwMap).init()
    }

    fun init() {
        pinpoint = hardwareMap.get(GoBildaPinpointDriver::class.java, "pinpoint")
        pinpoint.setEncoderResolution(GoBildaPinpointDriver.GoBildaOdometryPods.goBILDA_4_BAR_POD)
    }

    override fun update() {
        pinpoint.update()
    }


}