# Robot Reference: <ROBOT NAME>, BIOBUZZ 2026–2027

What the robot physically is and what it can safely do. Code must never command anything
outside the limits written here.

⚠️ **Status (2026-11-22): the robot exists only in CAD.** It isn't built or wired yet, so every
servo position, limit and direction is untuned. Code must read them from tunable constants (see
§5), never hard-code them.

**How to read and update this file (agents):**
- `?` means **unknown**. Ask the user before writing code that depends on it, then replace the `?`
  with the answer and add a line to the [Q&A log](#qa-log).
- Every number needs a **unit** and, for limits, **how it was measured** (e.g. "encoder ticks
  from the INIT position", "servo position 0–1", "measured with calipers").
- When hardware changes, update the affected section and the device table **in the same
  change** as the code.

Last updated: 2026-11-22 by Claude (from the user's description)

---

## 1. Overview

| Property | Value |
|---|---|
| Drivetrain | 4-wheel mecanum. goBILDA GripForce 104 mm wheels. goBILDA 5000 series motors with an external **108:9 (12:1) spur reduction**, giving **500 RPM at the wheel** (§3.1). |
| Mechanisms | Intake with indexer (§3.2), turret (§3.3), flywheel shooter with hood and stopper (§3.4), flower ramp (§3.5) |
| Front of the robot | **The intake side** |
| Dimensions | **16.24 in long including the intake**, which sticks out **2.86 in** at the front, so the chassis is **13.38 × 13.39 in**. **Drivetrain (rotation) center: 9.55 in from the intake tip, 6.69 in from the back, centered side to side (6.69 in from each side).** Pedro's pose refers to this point. |
| Size in starting configuration | Must fit the 18 in cube (R102). **The flower ramp breaks this when down**, so it must be **up at INIT**. Other dimensions: ? |
| Maximum extended size | Must fit 18 × 24 × 29 in tall (R105). The ramp stays inside the horizontal limit when down. |
| Mass | ? kg (no weight limit, R104) |
| Hubs | Control Hub + 1 Expansion Hub. **Everything that is read (encoders, sensors) is wired to the Control Hub**, so only the Control Hub needs bulk reads. The Expansion Hub only gets writes. |
| Motor / servo count | **8 motors** (4 drive, 2 intake, 2 shooter): **at the legal maximum** (R503), so no motor can be added. **6 servos**: 2 turret, hood, stopper, dropdown, flower ramp (legal maximum 8). |
| Localization | **Pedro Pathing 3** with an **OctoQuad** (`octoquad`) reading **2 goBILDA 4-bar odometry pods**, heading from the **OctoQuad's built-in IMU**. Pod offsets and directions are found by Pedro's tuners once the robot is built. The quickstart `Follower` / `PinpointLocalizer` are **not used** for driving. **TeleOp pose:** the final autonomous pose is **carried over** into TeleOp, **and** a driver button **resets the pose** at a known field spot: backed into the origin corner, intake into the corner, **pose (9.55, 6.69) in, heading 180°** (GAME.md §3). |
| Sensors | 4 IR break-beam pairs in the intake (`sensor1`–`sensor4`). The robot **only handles POLLEN**: no NECTAR intake, no color sensor. |
| Tuning | All positions and gains live in tunable constants classes shown in **Panels** (§5) |

---

## 2. Devices

The quickstart device wrappers only need the **configuration name**; `DeviceManager` handles
initialization. Each name must be constructed **exactly once** in the code.

| Config name | Wrapper | Mechanism | Notes |
|---|---|---|---|
| `frontLeft` | `BrickMotor` | Drive | goBILDA 5000 series, 12:1 external |
| `frontRight` | `BrickMotor` | Drive | |
| `rearLeft` | `BrickMotor` | Drive | |
| `rearRight` | `BrickMotor` | Drive | |
| `intake` | `BrickMotor` | Intake: roller rows 1–2 (from the opening) | |
| `transfer` | `BrickMotor` | Intake: roller rows 3 to the top | |
| `shooter1` | `BrickMotor` | Flywheel | goBILDA 5000 series, 1:1 to the flywheel. No encoder. |
| `shooter2` | `BrickMotor` | Flywheel | goBILDA 5000 series, 1:1. No encoder. Spin direction relative to `shooter1`: ? |
| `<SHOOTER_ENCODER>` (placeholder) | `BrickEncoder` | Flywheel velocity | The flywheel encoder is plugged into the **encoder port of one of the drive motors' Control Hub ports**. ⚠️ See §6, note 1: the name collides with that drive motor. 28 ticks per flywheel revolution (1:1). |
| `turretLeft` | `BrickServo` | Turret | Axon MAX+, servo mode |
| `turretRight` | `BrickServo` | Turret | Axon MAX+, servo mode. Same position as `turretLeft` plus a tunable offset. |
| `hood` | `BrickServo` | Shooter hood | |
| `stopper` | `BrickServo` | Shooter stopper | |
| `dropdown` | `BrickServo` | Intake: raises/lowers roller row 1 | |
| `flowerRamp` | `BrickServo` | Flower ramp | |
| `sensor1` … `sensor4` | Digital (break beam) | Intake ball slots | **`sensor1` is at the intake entrance, `sensor4` at the top.** Which logic level means "beam broken": ? There's no quickstart wrapper for digital sensors (§6, note 3). |
| `octoquad` | OctoQuad (via Pedro Pathing) | Localization | |

---

## 3. Mechanisms

### 3.1 Drivetrain

**Purpose:** move the robot. Driven through Pedro Pathing in autonomous. TeleOp drive mode: **field-centric**

| Property | Value |
|---|---|
| Wheels | goBILDA GripForce mecanum, 104 mm |
| Motors | goBILDA 5000 series (6000 RPM bare) |
| External reduction | 108:9 = 12:1 (spur gears) |
| Wheel speed | 500 RPM free (≈ 272 cm/s theoretical) |
| Zero power behaviour | ? |

### 3.2 Intake (with indexer)

**Purpose:** collect POLLEN from the tiles (and from FLOWERS with the ramp) and hold up to 4.

**Devices:** `intake` (rows 1–2), `transfer` (rows 3+), `dropdown` (lifts row 1),
`sensor1`–`sensor4` (one per ball slot, counting from the entrance).

**Required behaviour** (from the user, implement exactly):
1. **Driver-controlled.** The intake runs only when the driver turns it on with a button
   (toggle). It **never restarts automatically**.
2. **There is a reverse function** (button) to push balls back out. It runs **both `intake` and
   `transfer` backwards**, with the **`dropdown` down**.
3. **`sensor4` broken (a ball at the top) → stop `transfer`**, so it doesn't stall against the
   held ball. **`intake` keeps running** (fewer than 4 balls).
4. **While the intake is running, all 4 sensors broken (4 balls) → stop the intake** (both
   motors) **and raise `dropdown`** slightly, so row 1 no longer touches balls on the field
   (prevents over-possession, G407). This **only triggers while intaking**: 4 preloads at INIT
   must not raise it.
5. **`dropdown` lowers again during the shooting sequence, once 4 balls are no longer detected**
   (§3.4). It doesn't lower when the count drops at any other time.
6. During the shooting sequence, `intake` and `transfer` run to feed the shooter, overriding
   rule 3 (`transfer` must keep running even with `sensor4` broken).
7. Turning the intake on while 4 balls are already held is allowed to stop it immediately and
   raise the dropdown (rule 4). That's intended.

Tunable constants: `dropdown` down/up positions, intake/transfer powers (intake, reverse),
sensor debounce: ?.

### 3.3 Turret

**Purpose:** rotate the shooter to aim at the upward CELL, independently of the drivetrain.

**Devices:** `turretLeft`, `turretRight`: 2 × **Axon MAX+** in **servo mode** (355° range),
both driving the turret gear.

| Property | Value |
|---|---|
| Ratio | Servo : turret = **1 : 1.33** |
| Theoretical turret range | ≈ 461–472° (355° × 1.3–1.33). **Not a usable limit:** the real limit is the wiring. |
| **Center position** | **Servo position 0.5 = turret center = facing the REAR of the robot** (opposite the intake). Assumed until tuned. |
| **Limits (initial, conservative)** | **270° total: ±135° from center.** At 355° × 1.33 per full servo range, that's about ±0.286 of servo position, i.e. **≈ 0.214 to 0.786**, assuming the servo is linear. Tune with the real robot. |
| Two servos | **Same position**, plus a tunable **offset between them** to take up gear backlash. The user plans ~2°; **the initial offset is 0°**. |
| Increasing position turns the turret | ? (clockwise or counter-clockwise from above; found when tuning) |

⚠️ **Servo range-end rule (Axon servos in servo mode):** never command an Axon servo close to the
ends of its range. It can overshoot past the limit and **try to wrap around the long way**, which
would spin the turret through its wiring. Keep the turret **as close to its center as
possible**: clamp to the turret limits above, and never let the offset push either servo beyond
them.

**Aiming** (user's spec):
- **Target = center of the upward-facing opening of our CELL on the robot's half of the field**
  (GAME.md §5.1 aim points). Robot at y < 72 aims at our near CELL; at y > 72, our far
  CELL. You can't shoot at the CELL on the other half, so whether it's up isn't tracked.
- **Deadzone (hysteresis) around the center line** y = 72. The target only switches once
  the robot is past the center line by more than a tunable distance, so it doesn't flip back and
  forth between the CELLS near the middle.
- **Shot origin = the turret's rotation axis, not the robot center.** The turret is offset from
  the robot's rotation center **only along the robot's forward/back axis** (no sideways offset),
  by a tunable distance (`turretOffset`, **inches**, initial 0). Turret angle and shooting distance
  are computed from that point.
- **Shooting distance = horizontal distance in inches** from the turret axis to the aim point,
  in the field frame (GAME.md §2.2).
- Angle chain: field angle to the target − robot heading − 180° (turret center faces the rear)
  = turret angle, then turret angle → servo position via the center and degrees-per-position
  constants.

**Wraparound** (user's spec): when the target passes a turret limit, the turret must wrap
around to reach it from the other side instead of staying pinned at the limit.
- With limits wider than 360°, choose, among the equivalent angles (θ + k·360°) that are within
  the limits, the one nearest the current turret angle. Swing across only when the current one
  leaves the range.
- With the current ±135° limits, every reachable angle has only one representation. The front
  90° (±45° around the intake direction) can't be reached at all. **While the target is in that
  blind zone, the turret holds at the nearer limit**, and swings across when the target becomes
  reachable from the other side. No driver feedback.

### 3.4 Flywheel shooter (with hood and stopper)

**Purpose:** launch POLLEN into the upward-facing HIVE CELL.

**Devices:** `shooter1`, `shooter2` (flywheel, 1:1), `<SHOOTER_ENCODER>` (velocity), `hood`,
`stopper`.

| Property | Value |
|---|---|
| Motors | 2 × goBILDA 5000 series, 1:1 to the flywheel |
| Velocity measurement | `getVelocity()` (ticks/s) on the encoder. 28 ticks per flywheel revolution, if RPM is needed. |
| Control | **Closed-loop velocity PID** holding the target speed. Both motors get the same command (mirrored if they're mounted opposite). |
| Flywheel | **Always running at the target speed, never turned off** during the match (after START) |
| Target speed | **`speedForDistance(distanceInches)`** returns the target in **ticks/s** (the units of `getVelocity()`). It **keeps following the distance continuously** as the robot drives, not only during a shot. The team fills in the body with a regression fitted to measured data. Until then it returns a tunable placeholder. |
| Hood | Launch angle **10° to 32.5°**. **`hoodForDistance(distanceInches)`** returns the **launch angle in degrees**, and the code converts it to a servo position (clamped to the hood limits), with the body filled in by the team's regression like the speed. Until then it returns a tunable placeholder **near the middle** of the hood range. |
| Stopper | Blocks balls from entering the flywheel. It **opens as part of the shooting sequence**, not based on flywheel speed. Positions: tunable. |

**Shooting sequence (TeleOp)**, a **toggle** on one button:
1. **Press → stopper opens.**
2. **After a short tunable delay** (`feedDelay`), `intake` and `transfer` turn on to feed. If the
   motors start before the stopper is out of the way, the balls lose their momentum.
3. **Once 4 balls are no longer detected**, `dropdown` lowers (§3.2).
4. The motors keep running until the button is **pressed again**, which closes the stopper and
   stops `intake`/`transfer` **at the same time**.
   - **While the sequence is on, `intake` and `transfer` run regardless of the intake toggle.**
   - **When the sequence ends, the intake is off**, whatever its toggle state was before.
5. **Minimum on-time** (`minShootTime`, tunable): presses before it has passed are ignored, so
   the sequence can't be cancelled before 4 balls have left the robot. This is **time-based, not
   sensor-based**, because the driver may keep intaking while shooting.

**Autonomous shooting:** after START the flywheel spins up to speed, then `intake` and
`transfer` turn on to launch (the stopper is already open from INIT). "At speed" means
|target − velocity| ≤ **`speedTolerance` = 50 ticks/s** (tunable). No timeout: the spin-up is
consistent.

**Flywheel control:** velocity PID on the encoder velocity, **except** when the velocity is more
than **`bangBangThreshold`** (tunable) below the target. Then both motors get **power 1.0**,
bypassing the PID. This happens while spinning up and when the flywheel loses speed during
launches.

### 3.5 Flower ramp

**Purpose:** comes **down** to intake POLLEN from the bottom of a FLOWER. Used mainly in
autonomous for the 4 POLLEN in each FLOWER, possibly in TeleOp.

**Device:** `flowerRamp`.

- When down it **breaks the 18 in starting cube**, so it **must be up at INIT**. It stays
  inside the horizontal match limit.
- Up/down positions: unknown, tunable. Keep commands near the middle of the servo range until
  tuned.

---

### 3.6 Controls (gamepad layout)

**Pending: the team is consulting the driver.** Don't invent a layout; leave the bindings
unassigned or ask. Needed: drive, intake toggle, reverse (held or toggled: ?), shooting-sequence
toggle, pose reset, and field- or robot-centric driving.

---

## 4. Robot-wide safety rules

- **Untuned robot:** all servo positions and limits are placeholders. The first runs must be
  with conservative values.
- **Axon servos (turret):** stay well inside their range (§3.3).
- **INIT / START states** (user's spec). All motors are off until START.
  | Phase | Stopper | Hood, turret | Dropdown | Flower ramp | Motors |
  |---|---|---|---|---|---|
  | **AUTO INIT** | **Open** | Aimed from the robot's field position | Down (intaking) | Up | All off |
  | **AUTO START** | Open | Aimed | Down | Up | Flywheel spins up, then `intake` + `transfer` launch the preloads |
  | **TeleOp INIT** | **Nothing moves**: no servo or motor is commanded (G403, pressed during the transition) | | | | All off |
  | **TeleOp START** | **Closed** | Aimed | Down | Up | Flywheel at target speed |
  - Game rules: AUTO INIT may move mechanisms and hold them (R103), but the robot must then be
    **fully motionless** (G304.H), so aiming during INIT must settle and stop.
  - ⚠️ BrickOpMode runs subsystem `write()` during the init loop, and a `BrickServo` sends its
    first position immediately. The TeleOp code must not set any servo position before START.
  - Holding may last minutes (inspection, queueing): never stall a motor against a hard stop
    (R103).
- **STOP:** the SDK zeroes all motors. Servos hold their last position. No powered movement
  after the match ends (G404).
- **Size:** the ramp must be up whenever the robot must be inside the 18 in cube (INIT). Other
  mechanisms that could exceed the limits: ?
- **Possession:** at most 4 elements (G407). Counted with `sensor1`–`sensor4`. At 4, the intake
  stops and the dropdown lifts (§3.2).
- **No spare motor ports** (8 of 8 used).

---

## 5. Tunable constants (Panels)

Every value that will be tuned on the robot (servo positions, limits, offsets, powers, gains,
the speed regression placeholder) goes in **constants classes** made of `public static` fields,
one nested class per mechanism. They're annotated so they're **visible and editable in the Panels
dashboard**. Panels is currently commented out in `build.dependencies.gradle` and must be enabled
for this.

⚠️ **Panels (and any streaming dashboard) is prohibited at competitions** (manual R704.D). Every
OpMode must work identically with Panels disconnected, and competition builds must not stream.

**General rule (user, 2026-11-22):** any value that depends on the real robot (wiring limits,
servo limits, mechanical offsets, positions, delays) gets a tunable constant with a
conservative placeholder, and the team tunes it. Agents don't need to ask for these, but must
list the placeholders they add.

Values to expose (initial value → meaning):
- Turret: center position (0.5), min/max angle (−135°/+135°), degrees per servo position,
  left/right offset (0°), `turretOffset` from the robot's rotation center along forward/back
  (0 in).
- Aiming: center-line deadzone (in), aim point coordinates (from GAME.md §5.1).
- Hood: min/max positions (for 10° and 32.5°), placeholder near the middle, regression
  placeholder for `hoodForDistance`.
- Stopper: open / closed.
- Dropdown: down / up.
- Flower ramp: up / down.
- Intake: intake power, transfer power, reverse power, sensor debounce.
- Shooting sequence: `feedDelay` (stopper → motors), `minShootTime`.
- Shooter: velocity PID gains, placeholder target speed for `speedForDistance`,
  `speedTolerance` (50 ticks/s), `bangBangThreshold` (full power below target − threshold),
  encoder name placeholder and `setReversed` flag.

---

## 6. Notes for agents (open technical issues)

1. **The shooter encoder shares a drive motor's port.** Resolved in the quickstart
   (2026-11-22). The `BrickEncoder` is created with **the configuration name of the drive motor
   on that port**. `DeviceManager` allows a `BrickEncoder` and a `BrickMotor` to share a name,
   and `BrickEncoder` now has `getVelocity()` (ticks/s), a software `reset()` and `setReversed()`,
   none of which touch the drive motor. Until the robot is wired, the name stays a placeholder
   constant. Pedro Pathing may create the drive motors itself, which is also fine.
2. **Velocity control:** `PDFSController` is a position controller. The flywheel needs a velocity
   loop (feedforward + P on the velocity error, or similar).
3. **Break beams:** the quickstart has no wrapper for digital sensors. They need one (or an SDK
   `DigitalChannel` read in the subsystem's `read()`).
4. **INIT movement:** resolved. AUTO INIT moves into the INIT state, TeleOp INIT moves nothing,
   and TeleOp moves on START (§4).
5. **Pedro Pathing 3** handles path following and localization (OctoQuad). It's commented out in
   `build.dependencies.gradle` and must be enabled. The quickstart's `Follower`/`Localizer` aren't
   used for driving.

---

## Q&A log

Answers the user gave to agents, newest first. Also update the section the answer belongs to.

| Date | Question | Answer | Updated section |
|---|---|---|---|
| 2026-11-22 | Code-writing round answers | Shooter encoder name: the user edits `DeviceNames.SHOOTER_ENCODER` manually. Break beams read **high** when broken (wired correctly). `shooter2` spins **opposite** to `shooter1` (`shooter2Reversed = true`). Hood/turret directions, flywheel max ticks/s: unknown until the robot exists (tuned). **Max flywheel power 1.0.** Reverse and intake toggle must be **ignored while the shooting sequence is on**. TeleOp drive: **field-centric**; reverse is **held**. Autonomous start poses/paths: Claude chooses (GAME.md §3). Pedro hardware values come from the tuners. No over-current/jam protection wanted. Examples stay `@Disabled`. **Claude never makes git commits.** | §3.4, §3.6, GAME.md §3 |
| 2026-11-22 | Dimensions, pose reset spot | 16.24 in long incl. 2.86 in intake, 13.39 in wide. Center 9.55 in from the front (intake), 6.69 in from the side. Reset: in the origin corner, parallel to the origin wall, intake into the corner → (9.55, 6.69, 180°). | §1, GAME.md §3 |
| 2026-11-22 | TeleOp pose, reverse, units, flywheel target | Carry the auto pose over **and** add a pose-reset button. Reverse runs both motors with the dropdown down. Intake on with 4 balls → immediate stop + lift is fine. `speedForDistance` → ticks/s, `hoodForDistance` → degrees. Distances and autonomous coordinates in **inches**. The flywheel target follows the distance continuously. Gamepad layout: pending (driver). | §1, §3.2–3.4, GAME.md §2.2 |
| 2026-11-22 | Turret blind zone, offset, shooting details, flywheel control | Hold at the nearer limit in the blind zone, no feedback. Offset only forward/back. Stopper closes and motors stop together. Sequence overrides the intake toggle, and the intake is off after it. Speed tolerance 50. Full power when far below target. Quickstart encoder fix approved. | §3.3, §3.4, §5, §6 |
| 2026-11-22 | INIT/START, shooting, aiming | AUTO INIT: stopper open, aimed, dropdown down, ramp up, motors off. TeleOp INIT: nothing moves. TeleOp START: same but stopper closed. Flywheel always on. Shooting = toggle with feed delay and minimum time. Dropdown lowers once 4 balls are gone during shooting. Auto-lift only while intaking. Hood = regression function. Aim at our CELL on the robot's half with a deadzone. Turret wraparound. Turret offset constant. | §3.2–3.4, §4, §5 |
| 2026-11-22 | Device names | 4 drive motors, `intake`, `transfer`, `shooter1/2`, shooter `BrickEncoder` (placeholder name, on a drive motor port on the Control Hub), `sensor1–4` from the entrance, `octoquad`, servos `turretLeft/Right`, `flowerRamp`, `dropdown`, `stopper`, `hood` | §2 |
| 2026-11-22 | Drivetrain | goBILDA 5000 series, 108:9 external, 104 mm GripForce, 500 RPM | §3.1 |
| 2026-11-22 | Odometry details | Not built yet. Pedro Pathing 3 tuners will find offsets and directions. | §1 |
| 2026-11-22 | Intake logic | Toggle by button, never auto-restart, reverse function, `transfer` stops at `sensor4`, stop + dropdown up at 4, dropdown down at the end of the shooting sequence. POLLEN only. | §3.2 |
| 2026-11-22 | Turret | Initial limit ±135°, center 0.5 facing the rear, same position for both servos with a tunable offset (0° initially) | §3.3 |
| 2026-11-22 | Shooter | 5000 series 1:1, 28 ticks/rev, `getVelocity`, velocity PID, distance→speed regression function, stopper opens in the shooting sequence | §3.4 |
| 2026-11-22 | Positions | Unknown (CAD only). Use tunable constants in Panels and keep servos near the middle. | §5 |
| 2026-11-22 | INIT state | Stopper open, hood and turret aimed, dropdown down, ramp up | §4 |
| 2026-11-22 | Mechanisms and hardware overview | Mecanum, 2-motor intake with 4 break beams and a dropdown servo, 2 × Axon MAX+ turret 1:1.33, 2-motor flywheel with hood (10–32.5°) and stopper, flower ramp | §1, §3 |
| 2026-11-22 | Hubs | Control Hub + Expansion Hub. Read devices on the Control Hub only. | §1 |
| 2026-11-22 | Axon servo behaviour | Don't command near the range ends; they can overshoot and wrap around | §3.3, §4 |
