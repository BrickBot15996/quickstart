package brickbot.quickstart.subsystems

import com.qualcomm.robotcore.hardware.HardwareMap

/**
 * Holds the subsystems and shared state of your robot. Pass it to an OpMode with `@Robot` and
 * BrickOpMode calls these methods for you.
 *
 * It must be a singleton: a Java class with a static `getInstance()`, or a Kotlin `object`.
 */
abstract class Robot {
    protected lateinit var hardwareMap: HardwareMap

    /** Called once on INIT, after all devices, subsystems and hubs are initialized. */
    abstract fun init(hwMap: HardwareMap)

    /** Called every loop before commands and subsystems, during both INIT and the run. */
    abstract fun update()

    /** Called once after [init] in an `@Autonomous` OpMode. */
    open fun autonomousInit() { }

    /** Called once after [init] in a `@TeleOp` OpMode. */
    open fun teleOpInit() { }
}
