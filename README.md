# BrickBot FTC Quickstart

The robot code framework of FTC Team 15996 BrickBot, built on FTC SDK 12.0. You write
subsystems, button bindings and commands. The framework initializes your hardware, runs
everything once per loop, and skips hardware writes that wouldn't change anything.

It's written in Kotlin and works from both Java and Kotlin. The examples below are in Java.

- [What's inside](#whats-inside)
- [Setup](#setup)
- [Your first OpMode](#your-first-opmode)
- [How an OpMode runs](#how-an-opmode-runs)
- [Features](#features): [OpModes](#opmodes-and-annotations) · [Subsystems](#subsystems) ·
  [Bindings](#bindings) · [Commands](#commands) · [Devices](#devices) · [Hubs](#hubs) ·
  [PDFS controller](#pdfs-controller) · [Motion profile](#motion-profile) ·
  [Updatables](#updatables) · [Localization](#localization) · [Robot class](#robot-class) ·
  [Recording and playback](#recording-and-playback)
- [Included libraries](#included-libraries)
- [Not finished yet](#not-finished-yet)
- [Common mistakes](#common-mistakes)

## What's inside

| Feature | What it does | Status |
|---|---|---|
| `BrickOpMode` | Base OpMode that runs the whole framework | Ready |
| `Subsystem` | One class per mechanism, split into read, compute and write | Ready |
| `Bindings` | Keeps gamepad controls in their own class | Ready |
| Commands | Timed and multi-step actions that don't block the loop | Ready |
| `BrickMotor`, `BrickServo`, `BrickCRServo`, `BrickEncoder`, `BrickDigitalChannel` | Hardware wrappers that initialize themselves | Ready |
| `HubManager` | Bulk sensor reads and battery voltage | Ready |
| `PDFSController`, `MotionProfile` | Control loops and smooth motion | Ready |
| `@Localizer`, `PinpointLocalizer` | Tracks the robot's position, for example with a goBILDA Pinpoint | Ready |
| `@Robot` | Calls your robot class's init and update methods | Ready |
| `@Recording`, `@Playback` | Record a TeleOp and replay it as an autonomous | Ready, doesn't correct drift |
| `Follower` | Drives a mecanum robot to a point | **Not usable yet** |

"Ready" describes the code. Tune and test every mechanism on your own robot.

## Setup

1. Clone the repository and open it in Android Studio.
2. Let Gradle sync, connect to the Control Hub, and run the `TeamCode` configuration.

To check that the code compiles from a terminal:

```
./gradlew :TeamCode:assembleDebug
```

If the build fails with `Unsupported class file major version`, your Java is too new for the
project's Gradle version. Point `JAVA_HOME` at the JDK that comes with Android Studio.

| Path | Contents |
|---|---|
| `TeamCode/src/main/kotlin/brickbot/quickstart/` | The framework. Change it only for general fixes. |
| `TeamCode/src/main/java/org/brickbot/ftc/` | Your robot code goes here |
| `TeamCode/src/main/java/org/brickbot/ftc/examplecode/` | Example subsystems, bindings and OpModes |
| `build.dependencies.gradle` | Libraries and their versions |
| `references/QUICKSTART.md` | Detailed behaviour and known bugs of every class |

## Your first OpMode

This example runs an intake motor while the right trigger is held. It needs a motor named
`intake` in the robot configuration.

**1. The subsystem** controls the mechanism.

```java
package org.brickbot.ftc;

import com.qualcomm.robotcore.hardware.HardwareMap;

import brickbot.quickstart.devices.BrickMotor;
import brickbot.quickstart.subsystems.Subsystem;

public class Intake extends Subsystem {
    private final BrickMotor motor = new BrickMotor("intake");
    private boolean running;

    @Override
    public void init(HardwareMap hwMap) {
        running = false; // the object survives between OpModes, so reset its state here
    }

    @Override
    public void read() { }

    @Override
    public void compute() { }

    @Override
    public void write() {
        motor.setPower(running ? 1.0 : 0.0);
    }

    public void setRunning(boolean running) {
        this.running = running;
    }
}
```

**2. The robot class** holds one copy of each subsystem, so every other class can reach it.

```java
package org.brickbot.ftc;

public final class MyRobot {
    private static final MyRobot INSTANCE = new MyRobot();

    public final Intake intake = new Intake();

    private MyRobot() { }

    public static MyRobot getInstance() {
        return INSTANCE;
    }
}
```

**3. The bindings** connect the gamepads to the subsystems.

```java
package org.brickbot.ftc;

import com.qualcomm.robotcore.hardware.Gamepad;

import brickbot.quickstart.recordautonomous.Bindings;

public class MyBindings extends Bindings {
    // Creating the robot here registers its devices in time to be initialized.
    private final MyRobot robot = MyRobot.getInstance();

    @Override
    public void update(Gamepad gamepad1, Gamepad gamepad2) {
        robot.intake.setRunning(gamepad1.right_trigger > 0.5);
    }
}
```

**4. The OpMode** ties them together.

```java
package org.brickbot.ftc;

import com.qualcomm.robotcore.eventloop.opmode.TeleOp;

import brickbot.quickstart.opmode.BrickOpMode;
import brickbot.quickstart.opmode.annotations.Bindings;

@TeleOp(name = "My TeleOp")
@Bindings(bindings = MyBindings.class)
public class MyTeleOp extends BrickOpMode {
    @Override
    public void onInit() { }

    @Override
    public void initLoop() { }

    @Override
    public void onStart() { }

    @Override
    public void run() {
        telemetry.addData("Status", "Running");
    }
}
```

You never call `hardwareMap.get()`, `telemetry.update()` or the subsystem methods yourself.

## How an OpMode runs

| Moment | What happens |
|---|---|
| **INIT pressed** | Your robot, bindings and localizer are created → devices → each subsystem's `init()` → hubs → localizer → robot `init()` → your `onInit()` |
| **Waiting for START** | Every loop: `initLoop()` → framework update |
| **START pressed** | `onStart()`, once |
| **Running** | Every loop: `run()` → framework update → `Bindings.update()` → telemetry |
| **STOP pressed** | Commands and updatables are cleared |

A framework update runs the localizer, the robot's `update()`, the commands, the subsystems and
the updatables, in that order. Then it clears the sensor cache.

Three rules follow from this order:

1. **Create devices and subsystems before `onInit()`.** Anything created later is never
   initialized and crashes on first use. Creating them through the bindings class, as above,
   always works.
2. **Subsystems already run before START.** `write()` can move the robot during INIT. If a
   mechanism must stay still, don't command it until `onStart()`.
3. **Never block the loop.** `sleep()` or a long `while` loop freezes every subsystem and all
   sensor readings. Use [commands](#commands) for anything that takes time.

## Features

### OpModes and annotations

Extend `BrickOpMode` and override `onInit()`, `initLoop()`, `onStart()` and `run()`. They can be
empty.

| Annotation | Use |
|---|---|
| `@TeleOp` or `@Autonomous` | Required. Same as in the FTC SDK. |
| `@Bindings(bindings = X.class)` | Required on **every** OpMode. For an autonomous, use a bindings class with an empty `update()` that still creates your robot. |
| `@Robot(robot = X.class)` | Optional. See [Robot class](#robot-class). |
| `@Localizer(localizer = X.class)` | Optional. See [Localization](#localization). |
| `@Recording`, `@Playback` | Optional. See [Recording and playback](#recording-and-playback). |
| `@Disabled` | Hides the OpMode on the Driver Station. |

Inside an OpMode you can use `getCommandScheduler()`, `getSubsystemManager()`,
`getUpdatableManager()`, `getHubManager()` and `getLoopFrequency()` (the average since START). With
`@Localizer` you also have `getLocalizer()`, and with `@Playback`, `getPlaybackPose()`.

### Subsystems

Extend `Subsystem` once per mechanism. Creating the object registers it. Every loop then calls:

1. `read()`: get sensor values.
2. `compute()`: decide what to do.
3. `write()`: send powers and positions.

Other code should only change a subsystem's state through methods such as `setRunning()`.

If a step doesn't need to run every loop, give it an interval, for example
`setReadIntervalMs(50)`. `setComputeIntervalMs` and `setWriteIntervalMs` work the same way.

Only one instance per class is kept. For two similar mechanisms, write two classes or one
subsystem that controls both.

### Bindings

Extend `Bindings` and put all gamepad controls in `update()`. It runs every loop after START.

- The class needs a public constructor with no parameters.
- Read a button directly (`gamepad1.a`) for "while held", and use `gamepad1.aWasPressed()` for
  "once per press".

### Commands

A command is an action the scheduler runs a little at a time, once per loop, until it finishes.

```java
CommandScheduler.INSTANCE.schedule(
        new SequentialCommand("score",
                new InstantCommand(() -> claw.setPosition(0.6)),
                new SleepCommand(300),
                new InstantCommand(() -> lift.setTarget(1200)),
                new WaitUntilCommand("liftUp", () -> lift.isAtTarget(), 2000),
                new InstantCommand(() -> claw.setPosition(0.2))
        )
);
```

| Command | What it does |
|---|---|
| `InstantCommand(action)` | Runs the action once |
| `SleepCommand(ms)` | Waits, without blocking the loop |
| `WaitUntilCommand(condition)` | Waits for the condition. To add a timeout from Java, include a name: `WaitUntilCommand(name, condition, timeoutMs)`. |
| `ConditionalCommand(function)` | Calls the function every loop until it returns `true` |
| `TimedCommand(function, seconds)` | Calls the function every loop until the time is up, or until it returns `true` |
| `LoopCommand(command, count)` | Repeats another command |
| `SequentialCommand(commands...)` | Runs commands one after another |
| `ParallelCommand(commands...)` | Runs commands together and finishes when all of them have |

⚠️ `TimedCommand` takes **seconds** (`0.5`), the other commands take **milliseconds** (`500`).

Every command also takes an optional name as its first
parameter. You need names to cancel commands or to declare conflicts:

```java
// Scheduling either of these cancels the other. Declare conflicts in onInit().
CommandScheduler.INSTANCE.addConflictGroup("score", "retract");

// Cancel a running command.
CommandScheduler.INSTANCE.remove("score");
```

- Scheduling the same command again does **not** restart it, it runs a second copy. Put its name
  in a conflict group, even alone, to replace the running copy instead.
- Don't call `schedule()` or `remove()` from inside a command. Do it from bindings, `run()` or a
  subsystem.
- Schedule on a button **press**, not while the button is held.

### Devices

| Class | Use it for |
|---|---|
| `BrickMotor` | Motors. Has every `DcMotorEx` method. |
| `BrickServo` | Position servos |
| `BrickCRServo` | Continuous rotation servos |
| `BrickEncoder` | Reading the encoder on a motor port, without affecting the motor |
| `BrickDigitalChannel` | Digital sensors: break beams, limit switches, touch sensors |

Create one with its name from the robot configuration, for example `new BrickServo("claw")`. Set
motor directions and modes in your subsystem's `init()`, never in a constructor: the hardware isn't
connected yet at that point.

**Small changes are skipped.** To keep loops fast, motors and CR servos ignore power changes of
0.05 or less. Setting exactly 0 always gets through. For precise control, lower the limit:

```java
motor.setWriteDelta(0.005);
```

Because of this, `getPower()` and `getPosition()` on these classes return the last value that was
actually sent.

**Encoders on a shared port.** An external encoder plugged into a motor's port uses that motor's
name. The motor and the encoder can both exist:

```java
BrickMotor drive = new BrickMotor("frontLeft");
BrickEncoder flywheel = new BrickEncoder("frontLeft");
```

`BrickEncoder` has `getCurrentPosition()` in ticks, `getVelocity()` in ticks per second,
`reset()` and `setReversed()`. Setting the motor's direction doesn't change the encoder's sign.

**Digital sensors.** `isActive()` tells you if the sensor is triggered. Pass `true` as the second
parameter if yours reads LOW when triggered. `getState()` returns the raw level.

```java
BrickDigitalChannel beam = new BrickDigitalChannel("beam", true);
```

Otherwise, create each device only once. If two `BrickMotor`s have the same name, only the last
one works.

### Hubs

`HubManager` reads all motor encoders, motor velocities and digital inputs of a hub in one
transfer per loop, which is much faster than reading them one by one. It's automatic. Within one
loop, reading the same encoder twice gives the same value.

It also gives you the battery voltage, which is useful for keeping motor power consistent:

```java
double volts = HubManager.INSTANCE.getVoltage().getAsDouble();
```

If you have an Expansion Hub that you only write to, you can turn off its manual caching with
`getHubManager().disableExpansionHubCaching()` in `onInit()`. It applies to that OpMode only, and
throws an error if there is no Expansion Hub.

### PDFS controller

`PDFSController` moves a mechanism to a target position. Its output is the sum of:

| Gain | Purpose |
|---|---|
| **P** (`kP`) | Pushes harder the further you are from the target |
| **D** (`kD`) | Slows the movement down to prevent overshoot |
| **F** (`kF`) | Constant push, for example to hold a lift up against gravity |
| **S** (`kStatic`) | Small extra push to overcome friction near the target |

```java
PDFSController controller = new PDFSController(kP, kD, kF, kStatic)
        .setErrorThreshold(20); // kStatic only applies within 20 ticks of the target

// Every loop, in compute():
double power = controller.compute(motor.getCurrentPosition(), target);
```

- Call `compute()` exactly once per loop. After a pause, or after resetting the encoder, call
  `reset()` first.
- The output isn't limited, and neither is the target. Clamp the target to what your mechanism
  can physically reach.
- **Load that changes with position**, such as a multi-stage lift: use the
  `(kP, kD, minKF, maxKF, kStatic)` constructor and `setLimits(min, max)`. F then changes
  gradually between the two positions.
- **Load that changes with angle**, such as an arm: call `setFeedforwardMultiplier()` every loop
  with the cosine of the arm's angle from horizontal.

Tune F first, until the mechanism holds its position. Then raise P until it moves quickly, add D
to remove overshoot, and add S if it stops just short of the target.

### Motion profile

`MotionProfile` turns a sudden jump in target into a smooth movement that speeds up, cruises and
slows down. Use it with a `PDFSController`.

```java
MotionProfile profile = new MotionProfile(maxAcceleration, maxVelocity);

// Once, when the target changes:
profile.setMotion(motor.getCurrentPosition(), newTarget, 0);

// Every loop, in compute():
profile.update();
double power = controller.compute(motor.getCurrentPosition(), profile.getPosition());
```

An optional third constructor parameter sets a different deceleration. `getTimeToMotionEnd()`
returns the seconds left. Don't rely on `getTimeTo(position)`, its math looks wrong.

### Updatables

For an object that only needs an `update()` call every loop, implement `Updatable` and register it
in `onInit()`:

```java
UpdatableManager.INSTANCE.addUpdatable(profile);
```

The list is cleared when the OpMode stops, so register again in every OpMode. If you register an
object here, don't also call its `update()` yourself.

### Localization

A `Localizer` tracks where the robot is on the field. Pass its class to the OpMode, and the
framework creates it, initializes it on INIT and updates it at the start of every loop.

For a goBILDA Pinpoint named `pinpoint` with goBILDA 4-bar pods, extend `PinpointLocalizer` and
set your own pod offsets and directions:

```java
package org.brickbot.ftc;

import com.qualcomm.hardware.gobilda.GoBildaPinpointDriver.EncoderDirection;
import com.qualcomm.robotcore.hardware.HardwareMap;

import org.firstinspires.ftc.robotcore.external.navigation.DistanceUnit;

import brickbot.quickstart.follower.PinpointLocalizer;

public class MyLocalizer extends PinpointLocalizer {
    @Override
    public void init(HardwareMap hwMap) {
        super.init(hwMap);
        // How far left of center the forward pod is, then how far forward of center the strafe pod is.
        setEncoderOffsets(0, 0, DistanceUnit.MM);
        // The forward pod, then the strafe pod.
        setEncoderDirection(EncoderDirection.FORWARD, EncoderDirection.FORWARD);
        reset(); // start at (0, 0, 0). The robot must stand still during INIT.
    }
}
```

Add `@Localizer(localizer = MyLocalizer.class)` to the OpMode and read the position anywhere in it:

```java
Pose pose = getLocalizer().getPosition();
telemetry.addData("Position", pose.getX() + ", " + pose.getY() + ", " + pose.getHeading());
```

A `Pose` is in **centimetres and degrees**, with the heading between -180° and 180°.

For any other sensor or library, write a class that implements `Localizer`. It needs a public
constructor with no parameters.

### Robot class

`@Robot` lets the framework call your robot class for you. Extend `Robot` and keep a single
instance, returned by a static `getInstance()`:

```java
package org.brickbot.ftc;

import com.qualcomm.robotcore.hardware.HardwareMap;

import brickbot.quickstart.subsystems.Robot;

public class CompetitionRobot extends Robot {
    private static final CompetitionRobot INSTANCE = new CompetitionRobot();

    public final Intake intake = new Intake();

    private CompetitionRobot() { }

    public static CompetitionRobot getInstance() {
        return INSTANCE;
    }

    @Override
    public void init(HardwareMap hwMap) { }

    @Override
    public void update() { }
}
```

Then add `@Robot(robot = CompetitionRobot.class)` to the OpMode.

| Method | When it's called |
|---|---|
| `init(hwMap)` | On INIT, after all devices, subsystems and the localizer are ready |
| `teleOpInit()` or `autonomousInit()` | Right after `init()`, depending on the OpMode. Overriding them is optional. |
| `update()` | Every loop, before commands and subsystems. Also runs before START. |

Don't call these methods yourself, or they run twice.

### Recording and playback

Drive a 30-second autonomous by hand in TeleOp, save it, and replay it. Playback feeds the
recorded gamepads to your bindings with the original timing.

**1. Record.** `@Recording` needs a TeleOp with `@Bindings` and `@Localizer`:

```java
package org.brickbot.ftc;

import com.qualcomm.robotcore.eventloop.opmode.TeleOp;

import brickbot.quickstart.opmode.annotations.Localizer;
import brickbot.quickstart.opmode.annotations.Bindings;
import brickbot.quickstart.opmode.annotations.Recording;

@TeleOp(name = "Record Auto")
@Bindings(bindings = MyBindings.class)
@Localizer(localizer = MyLocalizer.class)
@Recording(filename = "leftAuto")
public class RecordAuto extends MyTeleOp { }
```

| Button on gamepad 1 | What it does |
|---|---|
| **Share** (Back on Xbox) | Starts recording when released. Pressing it again starts over. |
| **Touchpad** | Saves the finished recording |

After 30 seconds the recording stops and both gamepads rumble. Then press the touchpad. The
Driver Station shows the file name once it's saved, or the reason if it failed.

Files go to `FIRST/recordings` on the Control Hub. Existing files are never overwritten: the first
save is `leftAuto.json`, the next `leftAuto1.json`, then `leftAuto2.json`.

Override `onRecordingStart()` and `onRecordingEnd()` to run code at those moments, for example to
start the flywheel.

**2. Play it back** with the **same bindings**:

```java
package org.brickbot.ftc;

import com.qualcomm.robotcore.eventloop.opmode.Autonomous;

import brickbot.quickstart.opmode.BrickOpMode;
import brickbot.quickstart.opmode.annotations.Bindings;
import brickbot.quickstart.opmode.annotations.Playback;

@Autonomous(name = "Left Auto")
@Bindings(bindings = MyBindings.class)
@Playback(filename = "leftAuto")
public class LeftAuto extends BrickOpMode {
    @Override
    public void onInit() { }

    @Override
    public void initLoop() { }

    @Override
    public void onStart() { }

    @Override
    public void run() { }
}
```

INIT fails with an error if the file is missing or empty. When the recording ends, the bindings
receive released gamepads, so the sticks don't stay pushed.

For a playback that matches the recording:

- **Do all control through the gamepads passed to `Bindings.update()`.** Code that reads the
  OpMode's own `gamepad1` isn't replayed.
- Start from the same field position, with mechanisms in the same state. Whatever
  `onRecordingStart()` does, do in the playback's `onStart()` too.
- Let go of all buttons before you start recording.
- Don't use Share and gamepad 1's touchpad in your bindings.

⚠️ **Playback doesn't correct the robot's position.** It repeats your inputs, so wheel slip,
battery level or a bump will make it drift. To correct for that yourself, add a localizer and
compare `getPlaybackPose()`, where the robot was at that moment of the recording, with
`getLocalizer().getPosition()`. Both must start from the same position. `getPlaybackPose()` is
`null` before the first recorded moment and after the last.

## Included libraries

These are set up in `build.dependencies.gradle`, so you can use them right away.

| Library | Version | Use it for |
|---|---|---|
| [Pedro Pathing](https://pedropathing.com) | `revhub` 3.0.2, `tuning` 1.0.3 | Following paths in autonomous, and the tuners it needs |
| [Panels](https://panels.bylazar.com) | `fullpanels` 1.0.20 | Changing constants, plotting values and drawing the field from a browser |

- **Pedro Pathing** creates and drives the drive motors itself. Don't command the same motors through
  `BrickMotor`. Most Pedro tutorials online are for older versions and don't work with version 3.
- ⚠️ **Panels isn't allowed at competitions** (rule R704.D of the 2026–2027 manual bans streaming
  tools). Remove or disable it for competition builds, and make sure your OpModes work without it.

## Not finished yet

**`Follower`** isn't usable: it never updates its own position and mixes up degrees and radians.
`references/QUICKSTART.md` has the details. Use Pedro Pathing instead.

## Common mistakes

| What you see | Likely cause |
|---|---|
| `UninitializedPropertyAccessException` | The device was created in `onInit()` or later, or two devices of the same type share a name |
| Crash on INIT about a missing device | The name doesn't match the robot configuration. Devices from an OpMode you ran earlier are initialized too. After fixing it, restart the robot. |
| `NullPointerException` on INIT of an autonomous | `@Bindings` is missing |
| `ConcurrentModificationException` | `schedule()` was called from inside a command |
| INIT fails with "Could not read the recording" | The file named in `@Playback` isn't in `FIRST/recordings` |
| A `TimedCommand` never seems to end | Its time is in seconds, not milliseconds |
| A motor ignores small power changes | Lower its `setWriteDelta()` |
| A sensor value never changes | Something is blocking the loop, or an updatable wasn't registered |
| Something moves before START | A subsystem's `write()` runs during INIT, or its state wasn't reset in `init()` |
| A command runs several times at once | It's scheduled every loop. Use `aWasPressed()` or a conflict group. |
