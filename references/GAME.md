# Game Reference: BIOBUZZ presented by RTX, FTC 2026–2027

The current season's field, game elements, scoring, and the rules that constrain code. Used to
compute robot positions, aiming targets and autonomous routines.

**How to read and update this file (agents):**
- `?` means **unknown**. Never guess field data: ask the user, then fill it in.
- All positions use the code frame in §2.2: **inches and degrees**, origin at **our** GARDEN
  corner, so they're identical for red and blue.
- Give the source for every number (game manual section, field drawing, measured on our
  practice field). The official game manual overrides everything here. "§x.y" and rule IDs
  (G304, R105…) below refer to the manual.
- The manual says its dimensions are **nominal, ±1 in (2.5 cm)** (§9.1). The official 3D CAD model and
  the Field Setup Guide are the precise sources, and fields vary between events, so code should
  tolerate that.

Summarized from the official BIOBUZZ Competition Manual (Team Update 10) and the Event Field
Setup Guide V1.0. Those documents aren't kept in the repo; the citations (§, Fig., rule IDs)
are for looking things up in the official copies. Last updated: 2026-11-22 by Claude.

---

## 1. Match structure

The field timer counts down from 2:30 (§9.11, Table 9‑1).

| Period | Duration | Field timer | Notes |
|---|---|---|---|
| Autonomous (AUTO) | 30 s | 2:30 → 2:00 | No driver input (G401). The AUTO OpMode must be selected with the **30 s timer enabled** (G305). |
| Transition | 8 s | — | **No powered movement at all** (G403). If our TeleOp INIT moves or twitches anything, the team must wait until TeleOp starts before pressing INIT. |
| TeleOp | 2:00 | 2:00 → 0:00 | — |
| Last 60 s | 60 s | 1:00 → 0:00 | NECTAR may enter FLOWERS (G410) and all remaining NECTAR may be entered by humans (G426). There's a chime at 1:00. |
| Final 20 s | 20 s | 0:20 → 0:00 | Train whistle (no rule change). |
| After the end | — | 0:00 | No powered movement until the referee signals (G404). |

---

## 2. Field layout and coordinate frame

### 2.1 Field facts (from the documents)

- Field: 144 × 144 in (365.75 cm) inside the walls (§9.2). It's a 6 × 6 grid of tiles with a
  **24 in pitch**.
- **Tile grid** (Setup Guide Fig. 6‑2, as seen from the audience): columns **A → F run left to
  right**, rows **1 → 6 run from the audience wall to the far wall**. The vertical seams between
  columns are named V, W, X, Y, Z; the horizontal seams between rows are numbered 1–5.
- **Red** alliance area is outside the **left** wall (next to column A) and **blue** is outside
  the **right** wall (next to column F). Each spans seam 1 to seam 5 and is 54 in deep.
- The red side is columns A–C and the blue side is columns D–F (G304, G402).
- The red GARDEN is in tile A1 (audience wall) and the blue GARDEN in F6 (far wall). The red
  LOADING ZONE is A5 and the blue one F2.
- The field is **180° rotationally symmetric** about its center. Every red element maps to the
  matching blue element by a half-turn.

### 2.2 Code frame (decided by the user, 2026-11-22)

**Units: inches and degrees.** Autonomous coordinates (Pedro Pathing) and shooting distances use
inches. Pedro Pathing's `Pose` takes the heading in **radians**, so convert the degrees in this
file with `Math.toRadians`. The quickstart `Pose` class (cm) isn't used for field positions.

The code uses an **alliance-relative frame with the origin at our own GARDEN corner**. Because
the field is 180° symmetric, **every coordinate in this file is the same for red and blue**, and
one set of autonomous paths works for both alliances.

| Property | Value |
|---|---|
| Origin (0, 0) | The field corner at **our GARDEN**: red = A1 corner (audience wall / red wall). Blue = F6 corner (far wall / blue wall). z = 0 is the tile surface. |
| +X | Along the origin wall (the wall with our GARDEN), **from our alliance wall toward the opponent's** |
| +Y | Into the field, away from the origin wall |
| Heading | 0° = facing +X, **counter-clockwise positive** seen from above |
| Field extent | x, y ∈ [0, 144] |
| Our alliance wall | x = 0. **Our side of the field: x < 72** (the center line is x = 72). |
| Seams | x or y = 24, 48, 72 (center), 96, 120 |
| Tile centers | x or y = 12, 36, 60, 84, 108, 132 |

Mapping to the real field:

| | Red alliance | Blue alliance |
|---|---|---|
| Origin wall (y = 0) | Audience wall | Far wall |
| x = 0 wall | Red wall | Blue wall |
| Tile (x, y) = (12, 12) | A1 | F6 |

All positions below are **nominal (±1 in, more at worn fields)** and are computed from documented
dimensions.

```
                          opposite wall                          y = 144
          +------------------------------------------------------+
          |              ⚘ far-wall FLOWER (48, 144−d)    |==OPP GARDEN==|
          |                                                       |
  OUR     |OUR LZ                                                 |
  ALLIANCE| (0–11, 96–120)                                        |  OPPONENT
  WALL    |                                                       ⚘ opp-wall FLOWER (144−d, 96)
  x = 0   |                 [our far CELL ][opp CELL]             |  ALLIANCE
          |                ======= HIVE frame (center) =====      |  WALL
          |                 [our near CELL][opp CELL]             |  x = 144
          ⚘ our-wall FLOWER (d, 48)                         OPP LZ|
          |                                        (133–144,      |
          |                                         24–48)        |
          |==OUR GARDEN==            ⚘ origin-wall FLOWER (96, d)
          +------------------------------------------------------+
        (0,0)          origin wall (our GARDEN's wall)           y = 0
                           x →
```

---

## 3. Starting positions

A legal start (G304) must be:
- fully on our side: **x ≤ 72**, within the perimeter, not overhanging it;
- **touching the perimeter wall**;
- not in the LOADING ZONE, and not touching or inside a FLOWER's scoring volume;
- inside the 18 in cube STARTING CONFIGURATION (R102);
- touching exactly 4 pre-loaded POLLEN;
- **fully motionless once INIT has finished**.

| Name | x (in) | y (in) | heading (deg) | Notes |
|---|---|---|---|---|
| Auto start (chosen by Claude at the user's request, 2026-11-22) | 40 | 6.69 | 0 | Robot side touching the origin wall (y = 0), parallel to it, intake toward +X. Body x ∈ [33.3, 49.6], y ∈ [0, 13.4]: inside our half (x ≤ 72), outside the GARDEN/LOADING ZONE/FLOWERS, fits the 18 in cube. |
| Park pose (auto end) | 14 | 104 | 90 | Intake toward +Y. Body x ∈ [7.3, 20.7], y ∈ [97.3, 113.6]: partly inside our LOADING ZONE (x 0–11, y 96–120) for PARK. |

**Autonomous plan (v1):** shoot the 4 preloads from the start pose (distance to our near CELL ≈ 55 in, target 70° off the intake direction, so the turret reaches it), then drive off the wall (LEAVE) to the park pose via (20, 40), staying well clear of the HIVE footprint (x ≥ 47.3) and our-wall FLOWER (x ≤ 5).

**TeleOp pose-reset spot** (not a match start position): the robot is backed into the
**origin corner**, **parallel to the origin wall** (audience wall for red, far wall for blue),
with the **intake pointing into the corner**. The intake tip touches our alliance wall (x = 0)
and the robot's side touches the origin wall (y = 0). With the robot's dimensions (ROBOT.md §1),
its center is at **(9.55, 6.69) in, heading 180°**. The robot covers x ∈ [0, 16.24],
y ∈ [0, 13.39], which includes our GARDEN, so any POLLEN still there will get in the way.

---

## 4. Game elements

| Element | Dimensions | Mass | Count | Starting locations | Notes |
|---|---|---|---|---|---|
| POLLEN | ~2.8 in ball with holes, yellow, polyethylene (am-5851) | ? | 40 | 4 in each of the 4 FLOWERS (16), 4 in each GARDEN (8), 4 pre-loaded per robot (16) | Our GARDEN's 4 POLLEN sit in a line against the origin wall, starting at the origin corner (centers ≈ x 1.4, 4.2, 7.0, 9.8; y ≈ 1.4). The opponent's mirror that at the opposite corner. Either alliance can use them. |
| NECTAR | ~3.6 in ball with holes, red or blue | ? | 8 red + 8 blue | 3 in each upward-facing CELL of matching color (6), 5 in each alliance area (10) | **Our robot only handles POLLEN** (ROBOT.md). Never CONTROL the opponent's NECTAR (G408). Humans enter our NECTAR only into our LOADING ZONE (G426, G427). |

**Preloads:** exactly 4 POLLEN in or on the robot, or on the tiles touching it (§10.3.4).

**Possession limit:** at most **4 scoring elements at once** (G407).

---

## 5. Scoring targets and zones

### 5.1 HIVE structure (center of the field)

Sources: §9.6, Figs. 9‑8 to 9‑11, Setup Guide §9.

| Item | Value |
|---|---|
| Frame footprint | **x ∈ [47.3, 96.7], y ∈ [52.5, 91.5]** (49.46 in along X × 38.95 in along Y, centered on the field) |
| Pivot axis | Parallel to X, at **y = 72, z = 43.95** |
| HIVE centers | **Our HIVE at x = 59.25**, opponent's at x = 84.75 (25.5 in apart). Each CELL opening is 20 in wide along X. |
| CELLS | Each HIVE has a **near CELL** (toward the origin wall, y < 72) and a **far CELL** (y > 72). A HIVE rests tilted 30°, with one CELL up. Each TIP swaps them. |
| Upward CELL opening | Bottom edge **53.5 in**, top edge **65.6 in** above the tiles. Opening 20 wide × 14 tall × 12 deep. |
| Downward CELL | Its lowest point is 30.6 in above the tiles |
| **Start state** | **Our near CELL is up** (this holds for both alliances). The far CELL is down. |

**Aim points** (center of the upward CELL opening; computed, approximate, check against CAD):

| Target | x | y | z |
|---|---|---|---|
| Our near CELL | 59.25 | ≈ 58.6 | ≈ 59.55 |
| Our far CELL | 59.25 | ≈ 85.4 | ≈ 59.55 |

(y = 72 ∓ 15.44 in × cos 30°, where 15.44 in is the CELL center's distance from the pivot.
z = middle of the 53.5–65.6 in opening.)

Scoring: TIP = **20 points** in AUTO or TeleOp. Each element left in the upward CELL at the end
= 2. Affect the HIVE **only by launching into the upward-facing CELL** (G417). Don't launch at a
CELL while it's tipping. Number of elements needed to tip: ? (the manual only says "enough").

### 5.2 AprilTags (under the CELLS)

36h11 family, 3.25 in square, 4 per CELL on its **bottom face, facing down** (§9.9).

| CELL (code frame) | Red alliance IDs | Blue alliance IDs |
|---|---|---|
| Our near CELL (x ≈ 59.25, y < 72) | 34–37 | 42–45 |
| Our far CELL (x ≈ 59.25, y > 72) | 30–33 | 38–41 |
| Opponent near CELL (x ≈ 84.75, y < 72) | 38–41 | 30–33 |
| Opponent far CELL (x ≈ 84.75, y > 72) | 42–45 | 34–37 |

Cluster geometry (Fig. 9‑15): the tag centers are at ±2.75 in and ±6.5 in from the cluster center
along the cluster, and 2.75 in from the reference-hole line, which is 9.94 in from the front of
the CELL. ⚠️ **The tags move with the HIVE** (their pose flips on every TIP). Exact 3D poses: ?
(official CAD).

### 5.3 FLOWERS (×4, on the walls)

| FLOWER | Wall | Approx. center (x, y) |
|---|---|---|
| Our-wall FLOWER | Our alliance wall | (d, 48) ≈ (2.56, 48) |
| Origin-wall FLOWER | Origin wall | (96, d) ≈ (96, 2.56) |
| Far-wall FLOWER | Wall opposite the origin | (48, 144 − d) ≈ (48, 141.44) |
| Opponent-wall FLOWER | Opponent's alliance wall | (144 − d, 96) ≈ (141.44, 96) |

**FLOWERS stick out 4.955 in from the perimeter wall** (user's measurement, 2026-11-22).
`d` = distance from the inside face of the wall to the center of the top opening **≈ 2.56 in**.
That's 4.955 in minus the 2.40 in from the opening center to the ring's field-side edge
(manual Fig. 9‑12). It's derived, so put `d` in a tunable constant and check it on the field.

| Feature | Value |
|---|---|
| Top opening | 4.0 in diameter, **21.5 in above the tiles**, 1.25 in backstop |
| Scoring volume | Between the top ring and the middle ring |
| Retrieval opening (bottom) | 3.55 in tall × 3.57 in deep. POLLEN sit in a 2.79 in hole in the 0.43 in bottom ring. |
| Start | 4 POLLEN in each (our robot collects them with the flower ramp, ROBOT.md §3.5) |

Scoring: bottom NECTAR bonus = 5. Every element in a FLOWER you own = 2 (assessed at the end).
Enter **only from the top**, remove **only POLLEN, only from the bottom** (G418). NECTAR only in
the last 60 s (G410).

### 5.4 Zones

| Zone | Bounds (in) | Points / use |
|---|---|---|
| Our LOADING ZONE | x ∈ [0, 11], y ∈ [96, 120] | PARK (partly inside): 5 at the end of AUTO, 5 at the end of the match. Our NECTAR enters here. Robots may not start in it. |
| Opponent LOADING ZONE | x ∈ [133, 144], y ∈ [24, 48] | — |
| Our GARDEN | x ∈ [0, 24], y ∈ [0, 2] | 1 per element for us (whoever placed it), assessed at the end. Not protected. |
| Opponent GARDEN | x ∈ [120, 144], y ∈ [142, 144] | 1 per element for the opponent |
| LEAVE | — | 3 (AUTO only): stop touching the perimeter wall |

**Ranking points** (Table 10‑3, regular and regional events): SWARM (LEAVE + PARK ≥ 16 points),
POLLINATOR 1 (≥ 4 TIPS), POLLINATOR 2 (≥ 7 TIPS). Win = 3 RP, tie = 1 RP.

**Fouls:** MINOR = 5 points to the opponent, MAJOR = 20.

### 5.5 Obstacles and no-go areas

| Area | Bounds (in) | Why to avoid |
|---|---|---|
| HIVE frame legs and foot bars | x ∈ [47.3, 96.7], y ∈ [52.5, 91.5] (the legs slope inward toward the crossbar) | Contact that can affect the HIVE is a violation (G417) |
| Under the HIVE | About the frame footprint. The downward CELL hangs to 30.6 in. | No catching falling elements (G409). Don't wait here. |
| Opponent side during AUTO | x > 72 | AUTO interference: MAJOR FOUL (G402) |
| FLOWERS (sides) | Each FLOWER occupies up to 4.955 in out from its wall, around the positions in §5.3 | Top entry / bottom POLLEN removal only (G418). Robots may not start touching them. |

---

## 6. Rules that constrain code

| Rule ID | Summary | Effect on code |
|---|---|---|
| G304.H, R103 | Robot must be fully motionless after INIT. INIT may hold motors/servos still to keep the starting configuration. | INIT may move mechanisms into the starting configuration, but everything must **settle and stay still**. Don't stall motors against hard stops while waiting (it can be minutes). |
| G305 | An OpMode must be selected and INITed every match. AUTO needs the 30 s timer. | Always have an AUTO OpMode (it can do nothing) that preselects the TeleOp (`preselectTeleOp`). |
| G401 | No driver input during AUTO. | AUTO must be fully autonomous. |
| G402 | Don't disrupt the opponent during AUTO. | AUTO paths stay on our side (red A–C / blue D–F). |
| G403 | No powered movement during the 8 s transition. | TeleOp INIT must not move or twitch any actuator, or the drivers have to wait for TeleOp to start before INIT. Note that BrickOpMode runs subsystem `write()` during the init loop. |
| G404 | No powered movement after the match ends. | Nothing may keep moving on its own after STOP or after the time runs out. |
| G405 | Don't deliberately eject elements from the field. | Limit launcher speed/aim so missed shots stay in the field where possible. |
| G407 | Control at most 4 elements at once. | Intake logic should stop or refuse intaking once it holds 4 (count with sensors). |
| G408 | Don't CONTROL opponent NECTAR. | If the intake can pick up NECTAR, detect its color and avoid or reject the opponent's. |
| G409 | Don't catch elements falling from a TIP. | Don't park or wait under the HIVE in autonomous routines. |
| G410 | NECTAR into FLOWERS only in the last 60 s. | Gate FLOWER-scoring actions for NECTAR on match time (TeleOp time ≤ 60 s left), or leave it to the driver. |
| G412 | The robot must be under control and not dangerous. | Clamp outputs, add timeouts, and handle a lost sensor safely. |
| G416, R105 | Max size 18 × 24 × 29 in (tall), enforced **mechanically**. | Software limits are not enough for inspection, but still clamp to stay inside the mechanical range. |
| G417 | Affect the HIVE only by launching into the upward CELL. | Don't drive into the HIVE frame. Aim only at the upward-facing CELL. |
| G418 | FLOWER: enter from the top only, remove only POLLEN from the bottom. | Auto-scoring and retrieval routines must follow this. |
| G421 | Pins longer than 3 s are penalized. | Defensive or automated pushing routines must break contact within 3 s. |
| R704.D | No streaming tools on the robot network at events. FTC Dashboard, FTControl Panels and video streams are prohibited. Telemetry only through the Driver Station app. | Debugging tools like Panels must be disabled or removed for competition builds. |
| R503, R701 | At most 8 motors and 8 servos. One Control Hub plus at most one Expansion Hub. | The hardware configuration can't exceed this. |
