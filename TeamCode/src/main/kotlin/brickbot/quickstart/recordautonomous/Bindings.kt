package brickbot.quickstart.recordautonomous

import com.qualcomm.robotcore.hardware.Gamepad

abstract class Bindings {
    /**
     * Called every loop after START. Only use the gamepads passed here: in a `@Playback` OpMode
     * they are the recorded ones, not the OpMode's own gamepads.
     */
    abstract fun update(gamepad1: Gamepad, gamepad2: Gamepad);
}
