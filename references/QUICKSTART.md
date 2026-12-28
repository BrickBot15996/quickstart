# BrickBot Quickstart Reference

Reference for agents working with the FTC Team 15996 BrickBot quickstart in
`TeamCode/src/main/kotlin/brickbot/quickstart/`. It covers what each package does, the
OpMode lifecycle, and behaviour that is easy to get wrong, including known bugs in the
current code. Usage examples (Java) are in `TeamCode/src/main/java/org/brickbot/ftc/examplecode/`.

The code is Kotlin and meant to be called from Kotlin or Java. Most public classes use
`@JvmOverloads`. "Singleton" below means a Kotlin `object`: it lives for the whole Robot
Controller app process, so its state carries over from one OpMode run to the next.

---

## 1. Package map

| Package | Contents | Purpose |
|---|---|---|
| `opmode/` | `BrickOpMode`, `annotations/` | Base OpMode that runs all the infrastructure |
| `commandbase/` | `Command`, `CommandScheduler`, 8 command types | Non-blocking command system |
| `subsystems/` | `Subsystem`, `SubsystemManager`, `Robot` | read/compute/write subsystem loop |
| `devices/` | `BrickMotor`, `BrickServo`, `BrickCRServo`, `BrickEncoder`, `BrickDigitalChannel`, `BrickDevice`, `DeviceManager`, `HubManager` | Hardware wrappers that cache writes, plus bulk-read handling |
| `controlalgorithms/` | `PDFSController`, `PDFSConstants`, `MotionProfile`, `ProfileConstraints` | Control loops |
| `follower/` | `Follower`, `Localizer`, `PinpointLocalizer`, `Pose` | Mecanum point-to-point follower and goBILDA Pinpoint odometry |
| `recordautonomous/` | `Bindings`, `RecordingData`, `RobotState` | Gamepad bindings, and recording TeleOp to replay as autonomous |
| `updatable/` | `Updatable`, `UpdatableManager` | Generic objects that get `update()` called every loop |
| `examples/` | (empty) | — |

---

## 2. `BrickOpMode`: lifecycle and rules

Every OpMode should extend `brickbot.quickstart.opmode.BrickOpMode`, which extends `LinearOpMode`.
You must override all four abstract methods, even if you leave them empty:
`onInit()`, `initLoop()`, `onStart()` and `run()`.
`onRecordingStart()` and `onRecordingEnd()` are optional (`open`).

### Execution order (`runOpMode`)
1. **`handleAnnotations()`** reads and checks the annotations, gets the `@Robot` singleton, **creates
   the `@Bindings` class** and then the `@Localizer` class with their no-arg constructors
   (reflection), handles the filename, and reads the recording file for `@Playback`.
2. **`initInfrastructure()`**:
   `CommandScheduler.reset()` → `DeviceManager.initDevices(hardwareMap)` →
   `SubsystemManager.init(hardwareMap)` → `HubManager.init(hardwareMap)` → `localizer.init(hardwareMap)`
   → `robot.init(hardwareMap)` → `robot.autonomousInit()` or `robot.teleOpInit()`.
3. The user's `onInit()`.
4. Init loop: `initLoop()` → `runInfrastructure()` → telemetry update.
5. `waitForStart()`, then the user's `onStart()`.
6. Main loop: `run()` → `runInfrastructure()` → recording or playback logic →
   **`bindings.update(gamepad1, gamepad2)`** (the recorded gamepads in a `@Playback` OpMode) → loop-frequency telemetry → `telemetry.update()`.
7. `stopInfrastructure()`: `UpdatableManager.clear()` and `CommandScheduler.reset()`.

`runInfrastructure()` runs `localizer.update()` → `robot.update()` → `CommandScheduler.run()` → `SubsystemManager.run()` →
`UpdatableManager.run()` → `HubManager.clearCache()`.

### Consequences
- **Devices and subsystems must already be constructed when step 2 runs.** That means they must
  exist before `onInit()`, for example as OpMode fields or inside a singleton touched before
  then. Anything created in `onInit()` or later is registered but **never initialized**, and the
  first use of its `lateinit` hardware field throws `UninitializedPropertyAccessException`.
  The example `RobotHardware` singleton works only because the `TeleOpBindings` constructor
  calls `RobotHardware.getInstance()` in step 1.
- **Never call a device method (`setDirection`, `setMode`, `setPower`, …) in a constructor, field
  initializer or static initializer.** The SDK device inside a `Brick*` wrapper only exists after
  `DeviceManager.initDevices`, so the call throws `UninitializedPropertyAccessException`. Do it in
  `Subsystem.init(hwMap)`. When **Panels** is enabled this crashes the whole app: its `ClassFinder`
  initializes every class at app start, so a throwing singleton fails in `<clinit>`, and every later
  `getInstance()` throws `NoClassDefFoundError` until the app restarts.
- Subsystems, commands and updatables **already run during the init loop**, so subsystem
  `write()` can move hardware before START.
- `Bindings.update` runs **only after START**, and after the infrastructure in each loop. A
  command scheduled from bindings first runs on the next loop.
- The base class calls `telemetry.update()` every loop. Add telemetry with `addData` in
  `run()` / `initLoop()` and don't call `update()` yourself.
- **Never block** in `onInit`, `onStart` or `run`. A long `while` loop stops the scheduler and
  subsystems, and with MANUAL bulk caching all sensor reads stay stale because the cache is only
  cleared in `runInfrastructure()`.
- `loopFrequency` (protected) is the **average** frequency since START, not the current one.
- Protected helpers you can use: `commandScheduler`, `subsystemManager`, `updatableManager`,
  `hubManager`, `localizer` (only with `@Localizer`, otherwise it throws) and `playbackPose` (§8). In
  Java they are `getHubManager()` and so on.
- `stopInfrastructure` does **not** clear `SubsystemManager` or `DeviceManager`. Subsystems and
  devices registered by an earlier OpMode stay in those singletons and are initialized and run
  again in later OpModes in the same app session (see §4 and §5).

### Annotations (all `@Retention(RUNTIME)` on the class)
| Annotation | Arg | Notes |
|---|---|---|
| `@TeleOp` / `@Autonomous` (SDK) | — | **One of them is required**, otherwise a RuntimeException is thrown. |
| `@Bindings(bindings = X::class)` | `KClass<out recordautonomous.Bindings>` | The validation only asks for it in TeleOp or Playback, **but `handleAnnotations` dereferences it with `!!` every time, so in practice every BrickOpMode needs it** (an Autonomous without it throws an NPE). Use an empty Bindings subclass for autonomous. |
| `@Localizer(localizer = X::class)` | `KClass<out follower.Localizer>` | Required for `@Recording`, optional elsewhere. Created with its no-arg constructor, `init(hwMap)` on INIT, `update()` at the start of every loop (init loop included). |
| `@Recording(filename)` | String | TeleOp only. See §8. |
| `@Playback(filename)` | String | Autonomous only, needs `@Bindings`. See §8. |
| `@Robot(robot = X::class)` | `KClass<out subsystems.Robot>` | Must be a singleton: a static `getInstance()` or a Kotlin `object`, otherwise INIT throws. Never constructed by the framework, so it's the same instance your code uses. See §4. |

Validation rules: an Autonomous can't be `@Recording`. A TeleOp can't be `@Playback`. A TeleOp
needs `@Bindings`. A TeleOp with `@Recording` needs `@Localizer`.

---

## 3. Commandbase (`commandbase/`)

`Command(commandName = "")` is abstract with `run(): Boolean` (true means finished) and
`clone(): Command`. Commands are polled: `run()` is called once per loop until it returns true,
and it **must never block**.

### `CommandScheduler` (singleton)
- `schedule(cmd | vararg | List)`: **adds `cmd.clone()`, not the instance you pass.** Keeping a
  reference to that instance tells you nothing about the scheduled copy. Because it clones, the
  same command object can be scheduled again and again, each time with fresh state.
- `run()` calls `run()` on every active command and removes the ones that return true
  (`removeIf`).
- `remove(name | vararg | List)` removes **every** active command with that name. Names are the
  only handle, and unnamed commands (`""`) can't be targeted one at a time.
- `addConflictGroup(names...)`: scheduling any command whose name is in the group first removes
  all active commands with names in the group, **including its own name**. So rescheduling
  replaces the running instance. A name belongs to only one group: calling it again overwrites
  that name's group. Commands that aren't in a group pile up if you schedule them repeatedly.
- `reset()` = `clearCommands()` + `clearConflicts()`. BrickOpMode calls it **before `onInit()`**
  and at stop, so conflict groups must be declared in `onInit()` or later, never in a static
  initializer.
- ⚠️ **Do not call `schedule`/`remove` from inside a command's `run()` (or a lambda it calls).**
  `schedule` changes the list while `removeIf` is iterating over it, which throws
  `ConcurrentModificationException`. `remove` replaces the list, so that loop's removals are
  lost. Schedule from `run()`, `Bindings.update`, or subsystem code instead.

### Command types
Every constructor takes `commandName` first, with a default of `""`. In Kotlin, use named
arguments (for example `InstantCommand(unitFunction = { ... })`) or pass a name.
**Units differ: `SleepCommand` and `WaitUntilCommand` take milliseconds (`Long`), `TimedCommand`
takes seconds (`Double`).** Java silently converts a `long` to `double`, so passing milliseconds to
`TimedCommand` compiles and waits 1000× too long.

| Class | Constructor (after name) | Finishes when | Notes |
|---|---|---|---|
| `InstantCommand` | `Runnable` | The first call | — |
| `ConditionalCommand` | `BooleanSupplier` | The supplier returns true | The supplier is called once per loop. It is the action itself. |
| `WaitUntilCommand` | `BooleanSupplier, timeoutMs = Long.MAX_VALUE` | Condition true or timeout | — |
| `SleepCommand` | `timeoutMs` | Time passed | — |
| `TimedCommand` | `BooleanSupplier, timeoutSeconds` **or** `Runnable, timeoutSeconds` (`Double`) | Supplier true or timeout. The Runnable form always runs until the timeout. | The Runnable is called every loop. |
| `LoopCommand` | `command: Command, loopCount: Int` | The inner command has finished `loopCount` times | It runs a **Command** N times, not a method. It returns true one loop after the last iteration ends. `loopCount <= 0` finishes at once. |
| `SequentialCommand` | `MutableList<Command>` or `vararg Command` | All children done, one after another | Children that finish in the same loop are chained within that loop (`while`). |
| `ParallelCommand` | `MutableList<Command>` or `vararg Command` | All children done | It returns true **one loop after** the last child finishes. |

Timing details: every timer (Sleep, Timed, WaitUntil) **starts on the first `run()`**, not when
the command is constructed. So inside a Sequential it starts when that step is reached.

`SequentialCommand.clone()` returns a `SequentialCommand` (fixed 2026-11-22; it used to return a
`ParallelCommand`, which ran all steps at once).

The group commands change their internal list as they run (children are removed). The
`MutableList` constructor uses the list you give it directly, so don't reuse that list. Instances
aren't meant to be re-run; schedule a clone instead, which the scheduler already does.

---

## 4. Subsystems (`subsystems/`)

### `Subsystem` (abstract)
- **Registers itself with `SubsystemManager` in its constructor** (the base `init` block).
- Override `init(hwMap)`, `read()`, `compute()`, `write()`. Each loop, `read`, `compute` and
  `write` each run if their interval has passed: `setReadIntervalMs`, `setComputeIntervalMs`,
  `setWriteIntervalMs` (chainable, they return the `Subsystem`). The default is 0, meaning every loop. The order is always read → compute
  → write.
- The intended pattern: read sensors in `read()`, run control logic in `compute()`, set
  motor/servo outputs in `write()`. Other code changes subsystem state through setters (see the
  example `Intake.setIntakeState`).

### `SubsystemManager` (singleton)
- Keyed by **`class.simpleName`**. A second instance of the same class **replaces** the first,
  and anonymous classes all share the key `""`. One instance per subsystem class.
- There's no getter. Reach subsystems through your own references, for example a
  `RobotHardware` singleton.
- `init` is called once in `initInfrastructure`. `run()` is called every loop. Iteration follows
  insertion order. `clear()` exists but **BrickOpMode never calls it**.

### `Robot` (abstract)
`init(hwMap)`, `update()`, and the optional `autonomousInit()` and `teleOpInit()`. With `@Robot`,
BrickOpMode calls them (see §2 for the order). `update()` also runs during the init loop. Don't call
`init` yourself as well. Without `@Robot`, nothing calls them. The example uses a singleton
(`RobotHardware.getInstance()`) that holds the devices and subsystems and is shared with Bindings.
`hardwareMap` is a protected field for your own use; the framework doesn't set it.

---

## 5. Devices (`devices/`)

All wrappers extend `BrickDevice(deviceName)`, which **registers itself with `DeviceManager` in
its constructor**, and implement the matching SDK interface (`DcMotorEx`, `Servo`, `CRServo`,
`DigitalChannel`, `HardwareDevice`) by delegating to a `lateinit` SDK device that is fetched in `init(hwMap)`.
`deviceName` must match the name in the Robot Controller configuration.

### `DeviceManager` (singleton)
- Keyed by **wrapper type + device name** (e.g. `BrickMotor:rearLeft`).
  - Different wrapper types **may share a name**. A `BrickMotor("rearLeft")` and a
    `BrickEncoder("rearLeft")` both get initialized; this is how you read an external encoder
    plugged into a motor's port.
  - Two wrappers of the **same type with the same name** (e.g. a typo like the example's
    `rearRight = new BrickMotor("frontRight")`) means **only the last one is initialized**, and
    the other throws on first use.
- `initDevices` runs once, before `onInit()` (see §2). It is never cleared between OpModes.

### Write caching (main behaviour to know)
Each wrapper's `init()` resets its last-written cache (wrappers outlive an OpMode), so the first command of every OpMode is always sent.

| Wrapper | Default `writeDelta` | Rule |
|---|---|---|
| `BrickMotor.setPower` | 0.05 | Clipped to [-1, 1]. Written only if `|new − last| > writeDelta` **or** the new value is exactly 0 and the last wasn't. |
| `BrickCRServo.setPower` | 0.05 | Same as BrickMotor. |
| `BrickServo.setPosition` | 0.0 | Clipped to [0, 1]. The first call always writes; after that, only if `|Δ| > writeDelta`. |

- `getPower()` / `getPosition()` return the **last value actually written**, not the last value
  requested.
- ⚠️ Small changes are ignored. Starting from 0, `setPower(0.03)` is **never sent** (a change of
  0.03 is not more than 0.05). For PID or fine control, lower it with `setWriteDelta(...)`.
- All other `DcMotorEx` methods (mode, velocity, encoder, PIDF, current, direction,
  zeroPowerBehavior and so on) are passed straight through. `BrickMotor.init` prints a line to
  stdout.

### `BrickEncoder`
Read-only access to a motor port's encoder. The name is the **configuration name of the motor on
that port**, and it may be the same as a `BrickMotor`.
- `getCurrentPosition()`: ticks since the last `reset()`.
- `getVelocity()`: ticks per second.
- `reset()` and `setReversed(boolean)` work **in software** (offset and sign). They never change
  the motor's run mode or direction, so a motor sharing the port is unaffected. Don't use the
  motor's `setDirection` to flip the encoder; use `setReversed`.
- Reads go through the motor controller by port number (`DcMotorControllerEx`), so they are
  **raw**: the direction set on a `BrickMotor` sharing the port does not flip them.
- Reads come from the bulk cache (cleared once per loop) when the port is on a MANUAL-cached hub.
- `close()` closes the underlying motor device, which is shared with any `BrickMotor` on the same
  port.

### `BrickDigitalChannel`
Wrapper for a digital port (break beam, limit switch, touch sensor). It implements the SDK
`DigitalChannel`.
- Constructor: `BrickDigitalChannel(name)` or `BrickDigitalChannel(name, inverted)`.
- `init` gets the channel and sets it to **`Mode.INPUT`**.
- `getState()` returns the **raw** logic level (true = HIGH). `isActive()` returns the level flipped
  by `inverted`, so true means the sensor is triggered. Set `inverted = true` for active-low sensors.
- `setInverted(boolean)` is software only, so it's safe in a constructor. Every other method passes
  through to the SDK device and must wait until after `init`.
- Reads come from the bulk cache when the port is on a MANUAL-cached hub.

### `HubManager` (singleton)
- `init` finds the Control Hub (`isParent`, then a name containing "control", then the first
  module) and the Expansion Hub (the first module whose name contains "expansion"), and sets both
  to **`BulkCachingMode.MANUAL`**. If there is no Expansion Hub, its caching is quietly turned off.
- `clearCache()` is called at the end of every `runInfrastructure()`. Within one loop, all
  encoder and sensor reads that go through the hubs return the **same cached snapshot**.
- `voltage: DoubleSupplier` gives the Control Hub input voltage. It is valid after init.
- `disableExpansionHubCaching()` switches the Expansion Hub to AUTO, for the current OpMode only. It throws if there is no
  Expansion Hub. Call it in `onInit` (runs after `HubManager.init`).
- `HubManager.init` runs **after** device and subsystem init, so reads made in `Subsystem.init`
  are not bulk-cached yet. `update()` is empty.

---

## 6. Control algorithms (`controlalgorithms/`)

### `PDFSController`
Constructors: `(kP, kD, minKF, maxKF, kStatic)`, `(kP, kD, kF, kStatic)`, `(PDFSConstants)`.
The setters are chainable (they return `this`): `setConstants(...)`, `setTarget`,
`setErrorThreshold` (default 50), `setLimits(minPos, maxPos)`, `setFeedforwardMultiplier(m)`
(clipped to [-1, 1]), `setKF`, `reset()`. `getKF(position)` returns the kF used at a position.
`reset()` forgets the last position, so the next `compute()` uses velocity 0. Call it when the
controller is used again after a pause or after the encoder was reset. `target` is readable.

`compute(current)` / `compute(current, target)` returns
`kP·error − kD·velocity + static + feedforward`, where `error = target − current`. There is
**no I term, and the output isn't clipped**. The units are whatever position units you pass in.

What the current code actually does (check this before tuning):
- **The D term is derivative on measurement**: `velocity = (current − last) / dt`, where `dt` is
  the time since the previous `compute()` call (the timer resets every call). The term
  `−kD·velocity` opposes motion, so it damps. The first call returns velocity 0. Velocity is in
  position units per second, so kD is much smaller than kP. Because `dt` is measured between
  calls, **call `compute()` exactly once per loop**. After a long pause between calls, the first
  velocity is underestimated (harmless). Readings come from bulk-cached encoders, so expect some
  noise. If kD causes jitter, filter the velocity.
- **Static (`kStatic`) is only added when `|error| < errorThreshold`**, as
  `sign(error)·kStatic`. So it applies *near* the target, not far from it.
- **Feedforward** = `multiplier · getKF(current)`. With a single kF (`minKF == maxKF`), or before
  `setLimits` is called, `getKF` returns `minKF`, a constant. After
  `setLimits(minPos, maxPos)`, kF is interpolated linearly from `minKF` at `minPos` to `maxKF` at
  `maxPos`, and clamped outside that range. Use it for loads that change with position (e.g. a
  lift whose later stages engage higher up). Use `setFeedforwardMultiplier` (e.g. `cos(angle)`
  for an arm) for loads that change with angle. Both can be combined. The feedforward is added
  everywhere, including at the target.
- `setLimits` throws unless `minPos < maxPos`. It **only** affects the feedforward. It doesn't
  clamp the target or the output, so clamp those yourself.
- `setKF(kF)` sets a single kF. It **throws if the controller has an interpolated kF**
  (`minKF != maxKF`); use `setConstants` to change those.

`PDFSConstants(kP, kD, minKF, maxKF, kStatic)` / `(kP, kD, kF, kStatic)` holds the values.

### `MotionProfile` (`Updatable`; credited to team 19043 Cyliis)
- Constructors: `(maxAcceleration, maxVelocity, maxDeceleration = maxAcceleration)` or
  `(ProfileConstraints)`. It is an asymmetric trapezoidal profile (accelerate → cruise →
  decelerate).
- `setMotion(initialPosition, finalPosition, initialVelocity)` computes the phase times and
  **resets the internal timer**, so the profile starts at that moment.
- **`getPosition()`, `getVelocity()` and `getSignedVelocity()` return values stored by
  `update()`.** You must call `update()` every loop (or register it with `UpdatableManager`),
  otherwise they stay stale. `getPosition(time)` calculates directly from the time you pass.
- `getPhase()` returns 1 (accelerating), 2 (cruising), 3 (decelerating), or 0 (done).
  `getTimeToMotionEnd()` is the time left in seconds. `telemetry(telemetry)` writes debug info.
- `getTimeTo(position)` relies on internal inverse functions that look wrong, notably
  `sqrt(qb + qb − …)` in `getTime3`. Treat its output as unreliable.
- Typical use: `setMotion(...)` when the target changes. Then each loop, call `update()` and pass
  `profile.getPosition()` as the target of a `PDFSController`.

---

## 7. Follower and localization (`follower/`)

### `Pose(x, y, heading)`
All fields are `var`. The convention is **cm and degrees**, and the `Pose2D` constructor converts
to those units.

### `Localizer` (interface)
Extends `Updatable`. `init(hwMap)`, `update()`, `getPosition(): Pose` (cm, degrees), `getXVelocity()`,
`getYVelocity()`, `getAngularVelocity()`. With `@Localizer`, BrickOpMode creates, inits and updates it.

### `PinpointLocalizer` (`Localizer`, `open`)
- With `@Localizer`: extend it, override `init(hwMap)`, call `super.init(hwMap)`, then set the pod
  offsets and directions. It doesn't reset the pose by itself.
- By hand: `init(hwMap)`, or `setHardwareMap(hwMap)` (chainable) → `init()`. The device name is **hardcoded
  as `"pinpoint"`** and the pod type as `goBILDA_4_BAR_POD`.
- The Pinpoint must have `update()` called every loop, otherwise every getter returns stale
  data. Outside `@Localizer` it isn't registered automatically, so add it with
  `UpdatableManager.addUpdatable`.
- Units: cm and degrees. `getHeading()` is **unnormalized**, while the heading in `getPosition()` is
  within ±180° (`getX`, `getY` and `getHeading` take unit overrides). Velocities are in cm/s and deg/s.
- `setEncoderDirection(forwardPod, strafePod)`, in that order.
- `setOffsets` / `setEncoderOffsets` do the same thing. `setPosition(...)`, `reset()`.

### `Follower(hardwareMap)` (`Updatable`): holonomic point-to-point (mecanum)
- Required order: `setMotorNames(fl, fr, rl, rr)` and `setMotorDirections(...)` **before
  `init()`**. Then `init()`, which creates the PinpointLocalizer and initializes the motors itself
  (BRAKE, RUN_WITHOUT_ENCODER). Then `setEncoderDirections` / `setEncoderOffsets`, which must come
  **after `init()`** because the localizer is created there. Then `setTargetPose(pose)` before
  the first `update()`. It isn't registered automatically.
- Gains live in `companion` `@JvmStatic` vars (`xP`, `xD`, … `headingS`), which are global and
  shared by all instances. `update()` copies them into `xPDFS`, `yPDFS` and `headingPDFS` every
  loop.
- It uses three `PDFSController`s (see §6), rotates the X/Y output by the
  heading, and normalizes the mecanum mix.

⚠️ Known problems in the current `Follower`; it isn't usable as-is:
- **It never calls `pinpointLocalizer.update()`**, and the localizer is private. The pose never
  refreshes.
- **The heading is in degrees but goes into `cos`/`sin`, which expect radians.**
- **`setXConstants` and `setYConstants` assign `xP` / `yP` to all four gains** (copy-paste bug).
  `setHeadingConstants` is correct.
- The heading error isn't wrapped (no ±180° normalization).
- The axis convention in the mix (`rotY` drives forward, `rotX` strafes) should be checked against
  Pinpoint's X-forward frame.

---

## 8. Bindings and record/playback (`recordautonomous/`)

### `Bindings` (abstract)
- Override `update(gamepad1: Gamepad, gamepad2: Gamepad)`. BrickOpMode calls it once per main
  loop, after the infrastructure. **Use only the gamepads passed in**: in a `@Playback` OpMode they're
  the recorded ones.
- It is created by reflection and **needs a public no-arg constructor**. It can't receive the
  OpMode's objects, so it gets to subsystems through a static/singleton (the example uses
  `RobotHardware.getInstance()`). Creating it is also the first thing that runs in the OpMode,
  so whatever it touches gets registered in time for device init.
- Use the SDK edge detectors (`xWasPressed()`, `optionsWasPressed()` and so on) for one-shot
  actions.

### Recording (`@TeleOp` + `@Recording` + `@Localizer` + `@Bindings`)
- Releasing gamepad1 **share** starts a 30 s recording (`onRecordingStart()`). Releasing it again
  during the recording starts over.
- Each loop, right before the bindings, it stores `RobotState(timestamp, gamepad1/2 bytes, pose)`. The
  timestamp is in ns since the start.
- After 30 s it calls `onRecordingEnd()` once and rumbles both gamepads. Nothing is saved yet.
- Releasing gamepad1 **touchpad** after that saves to `/sdcard/FIRST/recordings/` on a separate
  thread. Presses during the recording are ignored. The result, or the error, shows in telemetry
  under `Last recording`.
- File names: `name.json`, then `name1.json`, `name2.json`… Existing files are never overwritten. A
  trailing `.json` in the annotation is ignored, and an empty name becomes `autonomous`.
- JSON format: an array of `{timestamp, gamepad1State (Base64), gamepad2State (Base64), x, y, heading}`.
- The SDK's `shareWasReleased()` and `touchpadWasReleased()` are consumed on gamepad1, so bindings
  can't use those.

### Playback (`@Autonomous` + `@Playback` + `@Bindings`)
- Reads the file on INIT and **throws if it's missing, malformed or empty**.
- After START, it loads every recorded state that is due into two persistent `Gamepad`s, then calls
  `bindings.update` with them. The `xWasPressed()` detectors therefore work, also when the loop is
  slower than during the recording. The real gamepads are ignored.
- When the recording ends, both gamepads are reset, so the bindings see released inputs.
- `playbackPose` is the recorded pose at this moment (null before the first and after the last state).
- ⚠️ **It's open loop.** It replays inputs and doesn't correct the position, so it drifts with wheel
  slip and battery voltage. `playbackPose` and `localizer` are there to build a correction on.
- Anything that reads the OpMode's own gamepads instead of the ones passed to `Bindings.update` isn't
  replayed. The example `MecanumDrive` does this (`robot.gamepad1`), so it can't be played back as-is.

---

## 9. Updatables (`updatable/`)

`Updatable { fun update() }`. Register with `UpdatableManager.addUpdatable(x)`; this is **not
done automatically**. Updatables run after commands and subsystems every loop, during both init
and run. The list is **cleared when the OpMode stops**, so register again in each OpMode's
`onInit`. `MotionProfile`, `PinpointLocalizer` and `Follower` are all Updatables.

---

## 10. Quick checklist for writing new code

1. Extend `BrickOpMode`. Add `@TeleOp`/`@Autonomous` **and** `@Bindings` (even an empty one).
   Override all four abstract methods.
2. Construct `Brick*` devices and `Subsystem`s **before `onInit()`**: as fields, in a singleton
   touched by the Bindings constructor, or similar. Device names must be unique and match the
   hardware config. Use one instance per subsystem class.
3. Put hardware I/O in `Subsystem.read()` / `write()` and logic in `compute()`. Never block.
4. Lower `setWriteDelta` on motors that need fine power changes.
5. Register `Updatable`s (profiles, localizers, follower) in `onInit` every run.
6. Declare `addConflictGroup` in `onInit` or later. Remember that
   `SleepCommand`/`WaitUntilCommand` take **ms** and `TimedCommand` **seconds**, and don't schedule from inside a command.
7. Don't rely on `Follower` before fixing the bugs listed in §7.
