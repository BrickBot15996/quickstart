# FTC Team 15996 BrickBot: Robot Codebase

Android/FTC SDK 12.0 project for FTC team 15996 BrickBot. The robot code runs on a REV Control Hub.

## Reference files (read before writing robot code)

@references/QUICKSTART.md
How the team's framework works: `BrickOpMode`, commands, subsystems, device wrappers, control
algorithms, follower, bindings. It also lists **known bugs and quirks**. Check it before you use
any `brickbot.quickstart` class, and work around or fix the listed bugs instead of assuming the
code behaves as its name suggests.

@references/ROBOT.md
The robot's physical mechanisms: what each one does, which devices drive it, and its limits
(travel/rotation ranges, encoder limits, safe speeds, collision risks between mechanisms).
Use it to judge what the robot can physically do.

@references/GAME.md
The current season's game (**BIOBUZZ, 2026–2027**): scoring elements, scoring zones, field
dimensions and positions, and the game rules that constrain code. Use it to work out robot
positions, aiming targets and autonomous paths.

GAME.md is the only game reference in the repo. If it doesn't answer a question, ask the user
(rule 2).

## Rules

1. **Never guess a physical limit.** If code could drive a mechanism past a limit that isn't
   written in `references/ROBOT.md` (turret rotation, slide extension, arm angle, servo range,
   max power), don't invent a number:
   - If the value depends on the real robot (wiring, servo limits, mechanical offsets,
     positions) and a **conservative** placeholder is obvious, put it in a tunable constant
     (ROBOT.md §5) and list it in your summary. The team tunes these.
   - Otherwise **stop and ask the user**, then record the answer in `references/ROBOT.md`
     (mechanism, limit, units, how it's measured) so the next agent doesn't have to ask.
2. **Never invent field data.** If a dimension or position isn't in `references/GAME.md`, ask
   the user and add the answer there. Field coordinates use the code frame in GAME.md §2.2:
   **inches and degrees**, origin at our GARDEN corner (the same numbers for both alliances).
   Pedro Pathing takes headings in radians, so convert.
3. **Keep the reference files current.** If you change the behaviour of anything in
   `TeamCode/src/main/kotlin/brickbot/quickstart/`, including fixing a bug listed there, update
   `references/QUICKSTART.md` in the same change.
4. **The quickstart is shared infrastructure.** Season-specific code (subsystems, OpModes,
   bindings, constants) goes in `TeamCode/src/main/java/org/brickbot/ftc/`, not in the quickstart
   package. Only edit the quickstart for generic fixes or features, and say so explicitly in your
   summary.
5. **Code must not block.** Never write `sleep()` or busy `while` loops in OpModes, subsystems
   or commands. Use commands (`SleepCommand`, `WaitUntilCommand`, …) and subsystem state instead.
   The reason is in QUICKSTART.md §2.

## Where things are

| Path | Contents |
|---|---|
| `TeamCode/src/main/kotlin/brickbot/quickstart/` | The team framework (Kotlin) |
| `TeamCode/src/main/java/org/brickbot/ftc/` | Season code (Java). `examplecode/` shows the intended usage patterns. |
| `FtcRobotController/` | The stock FTC SDK app. Don't modify it. |
| `references/` | The reference files above |

## Building and verifying

- Compile check: `./gradlew :TeamCode:assembleDebug`. This is the **only** check you can run.
  There are no unit tests or simulator, and you can't run code on the robot.
- Because nothing can be tested on hardware, end every change with a short **on-robot test
  plan**: which OpMode to run, what to watch, and what could move unexpectedly. Then the user
  can check it safely.
- Language level: Java 8 / Kotlin `jvmTarget 1.8` (`minSdk 24`). Don't use Java 9+ APIs.
- External libraries: the team uses **Pedro Pathing 3** (path following and OctoQuad
  localization) and **Panels** (live tuning of constants). Both are enabled in
  `build.dependencies.gradle` (`com.pedropathing:revhub:3.0.2`, `com.pedropathing:tuning:1.0.3`,
  `com.bylazar:fullpanels:1.0.20`). Streaming tools like
  Panels and FTC Dashboard are **prohibited at competitions** (manual R704.D), so a competition
  OpMode must work identically with Panels disconnected.
- Tunable values (servo positions, limits, gains) never go hard-coded into subsystems. They go
  in constants classes exposed in Panels (ROBOT.md §5).
