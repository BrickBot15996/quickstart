---
name: new-subsystem
description: Create a new robot subsystem (mechanism class) on the BrickBot quickstart. Use when the user asks to add, create or scaffold a subsystem or mechanism (lift, intake, turret, arm, claw, shooter, drive...), or to move mechanism code into a Subsystem.
---

# New subsystem

Creates a `Subsystem` that follows the quickstart's read → compute → write model and is
registered correctly. Read `references/QUICKSTART.md` §4–§6 first if it isn't in context.

## 1. Gather the facts (ask for anything missing, don't guess)

| Fact | Source |
|---|---|
| Mechanism name and purpose | user |
| Each device: type (`BrickMotor` / `BrickServo` / `BrickCRServo` / `BrickEncoder` / `BrickDigitalChannel`) and **exact name in the hardware configuration** | `references/ROBOT.md`, otherwise ask the user |
| States/modes the mechanism needs (e.g. `IDLE`, `INTAKE`, `OUTTAKE`; or target positions) | user |
| Control type: open-loop power, servo positions, `PDFSController`, `MotionProfile` + PDFS | user / ROBOT.md |
| **Physical limits** (travel, rotation, servo range, max power, collision risks) with units | `references/ROBOT.md`. If a limit isn't there, **stop and ask**, then write the answer into ROBOT.md (CLAUDE.md rule 1). |
| What commands it (bindings, autonomous, other subsystems) | user |

## 2. Check for conflicts before writing code

- **Device names are unique per wrapper type** in `DeviceManager`. If two wrappers of the same
  type share a name, only the last one constructed is initialized, and the other throws on first
  use. (A `BrickEncoder` may share its name with the `BrickMotor` on the same port.) Search for existing
  uses with `grep -rn 'new Brick[A-Za-z]*("NAME")' TeamCode/src/main`. Each physical device must
  be constructed **exactly once** in the whole codebase, so if it's already constructed elsewhere
  (e.g. in `RobotHardware`), reuse that instance instead of creating a second one.
- **One instance per subsystem class**: `SubsystemManager` is keyed by `class.simpleName`. Never
  construct the subsystem in more than one place, and never as an anonymous class.

## 3. Files to create or change

Season code lives in `TeamCode/src/main/java/org/brickbot/ftc/<season package>/`. The
`examplecode/` package shows the conventions. If the season package isn't obvious, ask.

1. **Constants**: add a nested `public static class <Name>Constants` to the season `Constants`
   class. It holds the limits, preset positions and gains as `public static` fields, **each with
   its unit in a comment** (ticks, cm, deg, servo position 0–1, power −1–1).
2. **Subsystem class**: `subsystems/<Name>.java`, using the template below.
3. **Registration**: add a `public final <Name> <name>` field to the robot singleton
   (`RobotHardware` or its season equivalent) and construct it **in the singleton's constructor**.
   The singleton is first touched by the `Bindings` constructor, which runs before
   `DeviceManager`/`SubsystemManager` init. A subsystem or device constructed later (in
   `onInit`, `onStart`, lazily…) is never initialized.
4. **`references/ROBOT.md`**: add or update the mechanism entry with its devices, limits, presets
   and any answers the user gave.

## 4. Template (Java)

```java
package org.brickbot.ftc.SEASON.subsystems;

import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.DcMotorSimple;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.util.Range;

import org.jetbrains.annotations.NotNull;

import brickbot.quickstart.controlalgorithms.PDFSController;
import brickbot.quickstart.devices.BrickMotor;
import brickbot.quickstart.subsystems.Subsystem;

import static org.brickbot.ftc.SEASON.Constants.LiftConstants.*;

public class Lift extends Subsystem {
    public enum LiftState { IDLE, LOW, HIGH }

    // Devices: constructed here, exactly once in the codebase.
    private final BrickMotor liftMotor = new BrickMotor("liftMotor");
    private final PDFSController controller = new PDFSController(kP, kD, kF, kStatic);

    // State set from outside (bindings/commands) through setters only.
    private LiftState state = LiftState.IDLE;   // must be a SAFE state: write() already runs during INIT

    // read() → compute() → write() data flow.
    private double position;   // ticks, filled in read()
    private double target;     // ticks, filled in compute()
    private double power;      // -1..1, filled in compute(), sent in write()

    @Override
    public void init(@NotNull HardwareMap hwMap) {
        // The devices are already initialized at this point (DeviceManager runs first).
        liftMotor.setDirection(DcMotorSimple.Direction.FORWARD);   // check: positive power must increase the encoder
        liftMotor.setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE);
        liftMotor.setMode(DcMotor.RunMode.STOP_AND_RESET_ENCODER); // zero = position at INIT, document this in ROBOT.md
        liftMotor.setMode(DcMotor.RunMode.RUN_WITHOUT_ENCODER);
        liftMotor.setWriteDelta(0.01);                             // the default 0.05 drops small corrections
    }

    @Override
    public void read() {
        position = liftMotor.getCurrentPosition();   // the only place hardware is read
    }

    @Override
    public void compute() {
        switch (state) {
            case IDLE: target = MIN_POSITION; break;
            case LOW:  target = LOW_POSITION; break;
            case HIGH: target = HIGH_POSITION; break;
        }
        target = Range.clip(target, MIN_POSITION, MAX_POSITION);
        power = Range.clip(controller.compute(position, target), -MAX_POWER, MAX_POWER);
    }

    @Override
    public void write() {
        liftMotor.setPower(power);   // the only place hardware is written
    }

    public void setState(LiftState state) { this.state = state; }
    public LiftState getState() { return state; }
    public boolean atTarget() { return Math.abs(target - position) < TOLERANCE; }
}
```

Keep the pattern even for simple mechanisms (an open-loop intake just maps state → power in
`compute()`).

## 5. Rules

- Hardware I/O happens **only** in `read()` (sensors) and `write()` (actuators). Setters and
  getters only touch fields.
- **Clamp every actuator output against the ROBOT.md limits at the last step before `write()`**,
  even if the setters already clamp.
- **The initial state must not move anything dangerous.** `write()` runs during the init loop,
  and a `BrickServo`'s first `setPosition` is always sent, so servos jump to their initial
  position on INIT. Tell the user which mechanisms move on INIT.
- No `sleep()`, no `while` loops, no waiting inside the subsystem. Use state plus timestamps
  (`ElapsedTime`) or commands.
- Expose an `atTarget()`/`isBusy()`-style getter whenever commands will need to wait for the
  mechanism (`new WaitUntilCommand("waitLift", robot.lift::atTarget, 2000)`).
- `PDFSController` caveats (QUICKSTART.md §6): call `compute()` exactly once per loop (the D
  term measures `dt` between calls), and kStatic only applies inside `errorThreshold`.
  Feedforward is a constant kF, or is interpolated over position with `minKF`/`maxKF` +
  `setLimits`, and either is scaled by `setFeedforwardMultiplier` (e.g. `cos(angle)` for arms).
  Tune F first (it should just hold the load), then P, then kStatic, then add a small kD if it
  overshoots.
- A `MotionProfile` must have `update()` called every loop: call it in `compute()`, or register
  it with `UpdatableManager` in the OpMode's `onInit`.
- Lower `setReadIntervalMs`/`setWriteIntervalMs` only for slow, non-safety-critical devices
  (e.g. I2C sensors).

## 6. Finish

1. `./gradlew :TeamCode:assembleDebug` must pass.
2. Run the `robot-safety-review` skill on the change.
3. Give the user an on-robot test plan: what moves on INIT, how to test each state at low power
   first, which direction each output should move, and what to watch in telemetry.
