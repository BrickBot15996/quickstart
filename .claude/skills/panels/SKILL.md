---
name: panels
description: Panels (FTControl dashboard by bylazar) reference for this codebase — Gradle setup, @Configurable tunable constants, Panels telemetry, field drawing with the Pedro preset, and disabling it for competitions. Use whenever adding or changing tunable constants classes, dashboard telemetry or field drawing, or enabling/configuring Panels.
---

# Panels

Researched 2026-11-22. The docs site (panels.bylazar.com) didn't render through the fetcher, so
**most API facts come from the source** at github.com/ftcontrol/ftcontrol-panels (`main`) and the
official Panels Kotlin quickstart. Items marked *(unverified)* should be checked against the docs
or a build before relying on them.

⚠️ **Competition rule R704.D bans streaming dashboards (Panels, FTC Dashboard) at events.**
Every OpMode must work identically with Panels disconnected or disabled (§6).

## 1. Gradle setup

Currently commented out (`fullpanels:1.0.12` and its maven repo) in `build.dependencies.gradle`.
Enable it with:

```groovy
repositories {
    maven { url = "https://mymaven.bylazar.com/releases" }
    maven { url = "https://repo.dairy.foundation/releases" }   // also required, already present
}
dependencies {
    implementation "com.bylazar:fullpanels:1.0.20"   // bundle with all plugins
}
```

- Latest version shown on panels.bylazar.com: **v1.0.20**. Built against FTC SDK 12.0 (matches
  this project).
- Individual plugin artifacts exist (`com.bylazar:configurables`, `telemetry`, `field`,
  `graph`, `gamepad`, …), but their versions weren't confirmed. Use `fullpanels`.
- Kotlin users need kotlin-gradle-plugin **2.4.10 or newer** (Panels docs changelog). This
  project has `kotlin_version = '2.3.21'`, which **must be bumped** before enabling Panels. (Update 2026-11-22: it compiled fine on 2.3.21 here with `fullpanels:1.0.20`; bump only if a build error appears.)
- The docs warn about people skipping parts of the install guide. If a build or runtime problem
  appears, read the official install page in full.

## 2. Opening the dashboard

The web UI is served on **port 8001** (websocket 8002) from the robot. With a Control Hub
access point that's **http://192.168.43.1:8001** *(the IP is the standard Control Hub address,
unverified for Panels docs)*.

## 3. Configurables (tunable constants), our main use

ROBOT.md §5: every value that will be tuned on the real robot lives in constants classes
visible in Panels.

```java
import com.bylazar.configurables.annotations.Configurable;
import com.bylazar.configurables.annotations.IgnoreConfigurable;
import com.bylazar.configurables.annotations.Sorter;

@Configurable
public final class TurretConstants {
    private TurretConstants() {}
    @Sorter(sort = 0) public static double centerPosition = 0.5;   // servo position
    @Sorter(sort = 1) public static double minAngleDeg = -135;      // deg from center (rear)
    @Sorter(sort = 2) public static double maxAngleDeg = 135;
    public static double rightOffsetDeg = 0;                        // backlash offset, tuned by the team
    @IgnoreConfigurable public static double internalOnly = 0;      // hidden from Panels
}
```

Rules (from the scanner source `ConfigurablesPlugin.kt`):
- The **class** needs `@Configurable` (and not `@IgnoreConfigurable`).
- A **field** shows up only if it's **`static` and not `final`**. Visibility isn't checked, but
  use `public static`.
- **Nested classes: give each nested class its own `@Configurable`** (the scanner handles each
  annotated class; nested discovery is unverified). One top-level class per mechanism is the
  safest option.
- Kotlin: fields in an `object` need `@JvmField` to be real static fields *(unverified)*.
- `@Sorter(sort = n)` orders fields (unannotated ones go last). `@IgnoreConfigurable` hides a
  class, field or property.
- Supported field types: primitives/strings at least. The full list (enums, arrays, custom
  objects) is unverified, so stick to `double`, `int`, `boolean`, `String`.
- **Live updates write the static field directly.** Code must **read the static field every time
  it's used** (e.g. in `compute()`).
  - ❌ Don't copy it into another field at construction. The example `MecanumDrive` does
    `public static double kP = Constants.MecanumDriveConstants.kP;`, so Panels edits never reach
    the controller.
  - ✅ Pass it fresh each loop: `controller.setConstants(LiftConstants.kP, ...)`.
- `PanelsConfigurables.refreshClass(SomeConstants.class)` re-reads a class *(behaviour
  unverified)*.
- Values edited in Panels are **not saved to the code**. After tuning, copy the final values into
  the source file.

## 4. Telemetry

```java
import com.bylazar.telemetry.PanelsTelemetry;
import com.bylazar.telemetry.TelemetryManager;

TelemetryManager panels = PanelsTelemetry.INSTANCE.getTelemetry();   // Kotlin object, accessed from Java
panels.addData("Flywheel ticks/s", velocity);
panels.addLine("...");
panels.debug("a", "b");
panels.update();                 // sends to Panels only
// panels.update(telemetry);     // copies the lines into SDK telemetry AND calls telemetry.update()
```

- `PanelsTelemetry.ftcTelemetry` is a wrapper that implements the SDK `Telemetry` interface.
- **BrickOpMode already calls `telemetry.update()` every loop.** So **don't** use
  `panels.update(telemetry)` (that would update the SDK telemetry twice per loop). Call
  `panels.update()` (no argument) once per loop, and keep driver-station telemetry on
  `telemetry.addData`.
- `setUpdateInterval(ms)` limits the send rate. Too much telemetry hurts loop time.

## 5. Field drawing (Pedro preset)

```java
import com.bylazar.field.PanelsField;
import com.bylazar.field.FieldManager;

FieldManager field = PanelsField.INSTANCE.getField();
field.setOffsets(PanelsField.INSTANCE.getPresets().getPEDRO_PATHING());   // set once
// each loop:
field.setStyle(PanelsField.BLUE, PanelsField.BLACK, 1.0);   // fill, outline, width (constant names per source)
field.moveCursor(pose.getX(), pose.getY());
field.circle(9);                                             // robot marker
field.update();                                              // sends, then clears and resets the cursor to (0,0)
```

- Drawing is cursor-based: `moveCursor(x, y)` then `circle(r)`, `rect(w, h)`, `line(x2, y2)`
  (from the cursor), `img(w, h, id)`. Also `setFill`, `setOutline`, `setStyle`, `clearStyle`.
- Presets: `PEDRO_PATHING` (origin offset −72/−72, flipped Y, rotated 90°), `PANELS`,
  `DEFAULT_FTC`, `ROAD_RUNNER`. The Pedro preset assumes Pedro's corner-origin field. **Our
  frame's origin is our GARDEN corner, so the drawing appears rotated 180° when we're blue.**
  The coordinates are still correct. Units are presumably inches *(unverified)*.
- Java access to Kotlin objects is via `INSTANCE` and getters (`getField()`, `getPresets()`,
  `getPEDRO_PATHING()`) *(unverified exact getter names; let the compiler confirm)*.

## 6. Disabling Panels (competitions)

- Config class: subclass `com.bylazar.panels.PanelsConfig` and override `isDisabled`. Panels
  finds the first subclass on the classpath at startup *(mechanism from source; the file
  location is up to us)*:
  ```kotlin
  class BrickPanelsConfig : PanelsConfig() {
      override var isDisabled: Boolean = false   // set to true for competition builds
  }
  ```
- At runtime: `Panels.disable()`, `Panels.enable()`, `Panels.toggle()` (the state is
  persisted). `disable()` stops the web and socket servers.
- Whatever the switch, **no OpMode may depend on Panels being connected**. Configurable fields
  keep their code defaults when nobody edits them, which is the intended competition behaviour.

## 7. Other plugins (exist, APIs not researched)

Graph, Gamepad (drive from the browser), OpMode Control, Capture (record/replay), Battery,
Pinger, Lights, Limelight proxy, Camera stream, Themes, offline Docs. Research before use.

## 8. Pitfalls checklist

- Fields must be `static` and non-`final`, with the class annotated `@Configurable`.
- Read constants fresh every loop. Never cache them at construction.
- One `telemetry.update()` per loop: BrickOpMode does it, so use `panels.update()` without the
  argument.
- Bump the Kotlin Gradle plugin to ≥ 2.4.10 when enabling it.
- Copy tuned values back into the code. Panels doesn't save them.
- Banned at competitions (R704.D): disable it for event builds.
