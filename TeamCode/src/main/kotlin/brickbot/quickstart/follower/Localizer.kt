package brickbot.quickstart.follower

import brickbot.quickstart.updatable.Updatable
import com.qualcomm.robotcore.hardware.HardwareMap

/**
 * Tracks the position of the robot, in centimetres and degrees.
 *
 * Pass it to an OpMode with `@Localizer` and BrickOpMode creates it (it needs a public constructor
 * with no parameters), calls [init] once on INIT and [update] at the start of every loop.
 */
interface Localizer: Updatable {
    fun init(hwMap: HardwareMap)
    fun getPosition(): Pose
    fun getXVelocity(): Double
    fun getYVelocity(): Double
    fun getAngularVelocity(): Double
}
