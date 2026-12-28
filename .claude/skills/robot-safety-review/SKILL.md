---
name: robot-safety-review
description: Review robot code changes for anything that could damage the robot, hurt someone, or make the robot behave unexpectedly on the field. Use after writing or changing subsystem/OpMode/bindings/control code, before the user deploys, or when the user asks for a safety review or check.
---

# Robot safety review

Code is deployed straight to a physical robot with no simulator, so this review is the last check
before motors move. Review only; **don't change code unless the user asks**.

## 1. Scope and context

1. What to review: the files the user names, or else the uncommitted changes
   (`git diff HEAD` plus untracked files from `git status`). If that's empty, ask.
2. Read the whole of every changed file, not just the diff hunks, plus the subsystems, Bindings
   and OpModes the changes call into.
3. Load `references/ROBOT.md` (limits, mechanisms, interactions) and
   `references/QUICKSTART.md` (framework bugs and quirks).
4. List every actuator the change can command (motor, servo, CR servo) and, for each, the code
   path that sets it.

## 2. Checklist

For each item, either find concrete evidence it's fine or report a finding.

### A. Physical limits
- Every actuator output is **clamped to the ROBOT.md limit in the last step before
  `write()`**, not only in a setter or binding.
- The limit units match the units used in code (encoder ticks vs cm vs degrees vs servo position
  0–1). Check every conversion factor.
- The encoder zero is meaningful. `STOP_AND_RESET_ENCODER` at INIT makes "wherever the mechanism
  was" equal zero. Is the mechanism required to start at a known position, and is that written
  in ROBOT.md?
- Servos are never commanded near the ends of their range when ROBOT.md says they can overshoot
  and wrap around (the Axon turret servos). Check the safety margin is applied after every other
  clamp.
- **A limit that isn't documented in ROBOT.md is a BLOCKER.** Ask the user for it and add the
  answer to ROBOT.md.

### B. Direction and sign
- Positive power moves the encoder in the positive direction (motor `Direction` vs encoder).
  If they disagree, a closed loop runs away into the hard stop.
- Controller error is `target − current` and the output sign drives *toward* the target.
- The feedforward sign is correct (gravity direction, `setFeedforwardMultiplier` sign).
- Paired actuators (two servos/motors on one mechanism) are commanded consistently: same or
  mirrored positions/directions, never fighting each other.

### C. INIT behaviour
- Subsystem `write()` runs **during the init loop**. List everything that moves when INIT is
  pressed (any non-zero initial power, every `BrickServo`, whose first `setPosition` is always
  sent).
- Initial subsystem states are safe (idle/hold), and nothing drives the robot during init.

### D. Runaway and stall
- Closed loops have no path to unbounded output, and the output is clipped to a sane max power.
- At a limit, the code doesn't push continuously into a hard stop (stall → burned motor or
  stripped gears). Check the feedforward and kStatic contributions at the end positions.
- Every `WaitUntilCommand`/`TimedCommand` waiting on hardware has a **finite timeout**
  (`WaitUntilCommand` in ms, `TimedCommand` in **seconds**).
- Sensor failure or disconnection (e.g. distance sensor returns 0 or max) doesn't command full
  power.

### E. Mechanism interactions
- Mechanisms that can collide (per ROBOT.md) are interlocked: a mechanism moves only when the
  other is in a safe state.
- One button or command doesn't drive two mechanisms in conflicting ways. Conflicting commands
  are in a `CommandScheduler` conflict group.
- Bindings don't reuse a button already used for something else (check every Bindings class
  used by the OpMode).

### F. Loop timing and blocking
- There is no `sleep()`, busy `while`, file I/O or long computation in OpMode methods,
  subsystems, commands or bindings. A blocked loop means stale bulk-cached sensors and actuators
  stuck at their last command.

### G. Quickstart pitfalls (QUICKSTART.md)
- **Duplicate device names** (`grep -rn 'new Brick[A-Za-z]*("' TeamCode/src/main`): two wrappers
  of the same type with the same name means only one is initialized. (A `BrickEncoder` sharing
  a `BrickMotor`'s name is fine and intended.)
- Devices/subsystems constructed after init (in `onInit` or later, or lazily) are never
  initialized.
- Small power changes swallowed by `writeDelta` (default 0.05) on closed-loop motors.
- `schedule`/`remove` called from inside a running command.
- `PDFSController.compute()` called more or less than once per loop (it skews the D term's `dt`).
- Reliance on the `Follower` without the documented bugs fixed.
- `@Playback` treated as position-accurate: it replays inputs open loop and drifts.
- `MotionProfile`, or a localizer not passed through `@Localizer`, used without `update()` every loop.
- Degrees passed to `Math.sin/cos` (they expect radians); heading error not wrapped to ±180°.
- `@Bindings` missing on any OpMode.

## 3. Report

Rank the findings by severity:

- **BLOCKER**: can damage the robot or hurt someone, or a limit is unknown. Must be fixed or
  answered before running.
- **WARNING**: can make the robot behave unexpectedly or fail in a match.
- **NOTE**: worth knowing, not dangerous.

For each finding: `file:line`, what's wrong, **a concrete scenario** ("pressing dpad-up while the
lift is at the top drives the motor into the hard stop at 0.6 power indefinitely"), and the
suggested fix.

If there are no findings in a category, don't list it. If everything checks out, say so plainly.

Then end with an **on-robot test plan** for the change:
1. What moves when INIT is pressed.
2. Each mechanism and direction to test, in order, first **at reduced power / with the robot on
   a stand**, one hand on STOP.
3. What to watch for each step (direction, stopping at the limit, telemetry values).
4. What to do if it goes wrong (press STOP; the SDK zeroes all motors on stop).
