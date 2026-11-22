---
name: new-opmode
description: Create a new TeleOp or Autonomous OpMode (and its Bindings) on the BrickBot quickstart. Use when the user asks to add, create or scaffold an OpMode, TeleOp, Autonomous, auto routine, tuning/test OpMode, or gamepad bindings.
---

# New OpMode

Creates a `BrickOpMode` subclass and the `Bindings` it needs. Read `references/QUICKSTART.md`
§2, §3 and §8 first if they aren't in context.

## 1. Gather the facts

- **TeleOp or Autonomous**, the display `name` and the `group` (driver station list).
- For TeleOp: the **gamepad layout**. Which buttons/sticks do what, on which gamepad. Check the
  existing Bindings classes for buttons that are already used.
- For Autonomous: alliance/start position, the sequence of actions, and the field positions
  involved (from `references/GAME.md`; ask if missing, never invent coordinates).
- Which subsystems are involved. They must already exist and be registered in the robot
  singleton; otherwise use the `new-subsystem` skill first.

## 2. Non-negotiable structure (or the OpMode crashes or misbehaves)

- Extend `brickbot.quickstart.opmode.BrickOpMode`, not `LinearOpMode`/`OpMode`.
- Annotate with **`@TeleOp` or `@Autonomous`** and **always with `@Bindings`**, even for
  Autonomous. `handleAnnotations` dereferences it unconditionally.
- Override **all four**: `onInit`, `initLoop`, `onStart`, `run` (empty bodies are fine).
- **Do not use** `@Robot` (ignored), `@Localizer`, `@Recording` or `@Playback`. They're broken
  or unimplemented (QUICKSTART.md §2, §8). If the user asks for them, explain that and offer to
  fix the quickstart first.
- **Never block**: no `sleep()`, no `while` loops, no waiting in any method. `run()` is called
  once per loop by the base class. (The example `Tuning.run()` calls `sleep(10)`; don't copy that.)
- Telemetry: only `telemetry.addData/addLine`. **Don't call `telemetry.update()`**, the base class
  does it.

## 3. Bindings

Create `<Name>Bindings extends brickbot.quickstart.recordautonomous.Bindings` next to the other
Bindings classes, unless an existing one fits.

```java
public class TeleOpBindings extends Bindings {
    private final RobotHardware robot;

    public TeleOpBindings() {                       // public no-arg constructor: created by reflection
        robot = RobotHardware.getInstance();        // also makes devices/subsystems exist before init
    }

    @Override
    public void update(@NotNull Gamepad gamepad1, @NotNull Gamepad gamepad2) {
        // Continuous inputs: pass values to subsystem setters.
        robot.mecanumDrive.setInputs(-gamepad1.left_stick_y, gamepad1.left_stick_x, gamepad1.right_stick_x);

        // One-shot actions: use edge detection, never the raw button.
        if (gamepad2.dpadUpWasPressed()) robot.lift.setState(Lift.LiftState.HIGH);
        if (gamepad2.crossWasPressed())  CommandScheduler.INSTANCE.schedule(Commands.SCORE);
    }
}
```

- Bindings call **subsystem setters or schedule commands**. They don't set motor powers directly
  (the exception is a dedicated tuning/test OpMode).
- `update` only runs **after START**, once per loop, after the subsystems. Anything it changes
  takes effect on the next loop.
- For Autonomous, use an empty Bindings class (create one shared `EmptyBindings` if none exists).
- After adding a TeleOp layout, document it for the drivers (in `references/` if the user keeps
  a controls file).

## 4. TeleOp template

```java
@TeleOp(name = "TeleOp", group = "Competition")
@Bindings(bindings = TeleOpBindings.class)
public class MainTeleOp extends BrickOpMode {
    private final RobotHardware robot = RobotHardware.getInstance();

    @Override public void onInit() {
        // Conflict groups must be declared here or later (the scheduler is reset before onInit).
        getCommandScheduler().addConflictGroup("liftUp", "liftDown");
        // Register Updatables every run (the list is cleared on stop).
        // getUpdatableManager().addUpdatable(robot.localizer);
        // Set safe initial subsystem states (write() runs during the init loop).
    }
    @Override public void initLoop() { }
    @Override public void onStart() { }
    @Override public void run() {
        telemetry.addData("Lift state", robot.lift.getState());
    }
}
```

## 5. Autonomous

Build the routine from commands and schedule it once in `onStart()`.

⚠️ **Check `SequentialCommand.clone()` first.** While it returns `new ParallelCommand(...)`, a
scheduled `SequentialCommand` runs all its steps **at the same time**. If the bug is still
there, stop and tell the user. Offer to fix it (change it to return `SequentialCommand`, then
update QUICKSTART.md §3). Don't write an autonomous that relies on sequencing until it's fixed.

```java
@Autonomous(name = "Auto Red Left", group = "Competition", preselectTeleOp = "TeleOp")
@Bindings(bindings = EmptyBindings.class)
public class AutoRedLeft extends BrickOpMode {
    private final RobotHardware robot = RobotHardware.getInstance();

    private final Command routine = new SequentialCommand("auto",
        new InstantCommand("liftHigh", () -> robot.lift.setState(Lift.LiftState.HIGH)),
        new WaitUntilCommand("waitLift", robot.lift::atTarget, 2000),   // timeouts are in MILLISECONDS
        new InstantCommand("open", () -> robot.claw.setState(Claw.ClawState.OPEN)),
        new SleepCommand("drop", 300)
    );

    @Override public void onInit() { /* safe initial states, register Updatables */ }
    @Override public void initLoop() { }
    @Override public void onStart() { getCommandScheduler().schedule(routine); }
    @Override public void run() { }
}
```

Command rules (QUICKSTART.md §3):
- Every `WaitUntilCommand` that waits on a mechanism **gets a timeout**, so a stuck mechanism
  can't freeze the autonomous.
- Never call `schedule`/`remove` from inside a command's lambda.
- The scheduler schedules a *clone*. To check progress, use mechanism state, not the command
  object.
- Driving: the quickstart `Follower` is not usable as-is (QUICKSTART.md §7). Ask the user how the
  autonomous should drive before writing movement code.

## 6. Finish

1. `./gradlew :TeamCode:assembleDebug` must pass.
2. Run the `robot-safety-review` skill on the change.
3. Give the user an on-robot test plan: the OpMode name on the driver station, what moves on
   INIT and on START, the button layout to test (TeleOp) or each step to watch (Autonomous), and
   to test first with the robot on a stand / at reduced power.
