# Floating circle

The floating circle is an opt-in keyboard mode (Settings › Floating circle › Keyboard mode ›
Floating circle). Instead of a keyboard panel, 8VIM shows only a black circle, and the app
keeps the rest of the screen. The other keyboard modes are unchanged; with the mode left at
Classic or Floating window, 8VIM behaves exactly as before.

## How it works

| Part | Where | What it does |
|------|-------|--------------|
| Window | `Vim8ImeService` | In CIRCLE mode the IME window, its input area and the content view are made full height and drawn transparent. Fullscreen (extract) mode is always off in this mode. |
| Touch region | `Vim8ImeService.onComputeInsets` | Reports `TOUCHABLE_INSETS_REGION`. The region is the circle, plus the touch zone in EXTENDED mode, plus the menu while it is open; the whole window only while editing the position. Every other touch goes to the app. |
| Content insets | `CirclePlan.contentTop` | The app is told the keyboard starts just above the circle, so it moves its text field above it. Free placement does the same while "Keep the text field above the circle" is on (default), unless the circle is in the top part of the screen (the app would keep less than 40%); then, or with the setting off, the circle overlays the app. |
| Gate | `CircleTouchGate` | A second line of defence inside the view: the touch is decided on DOWN (inside the circle, or inside the zone in EXTENDED mode), then followed until UP or CANCEL. |
| Gestures | `KeyboardController` | The normal 8VIM controller and layout. Sectors depend only on the angle, so strokes that start outside the circle type the same as on the classic keyboard. |
| Zone switch | `CentreTapDetector` | Double (or triple) tap in the centre switches CIRCLE ONLY ⇄ EXTENDED. Long press in the centre opens the menu. |
| Placement | `CirclePlan`, `CirclePositions` | Docked (centre, left or right hand) or free. Free positions are stored as window fractions, one per screen shape (`compact-portrait`, `expanded-landscape`, …), and clamped to the safe area (system bars, cutouts and system-gesture edges). |
| Folds | `TrackHinges` | Uses androidx.window `WindowInfoTracker`; a separating fold (half-open, or a hinge that hides content) pushes the circle to the side it is on. |
| Settings | `FloatingCircleScreen` | Every setting; opened from Home or from the circle's menu (`MainActivity.EXTRA_ROUTE`). |

### Modes

* **CIRCLE ONLY** (default): only strokes that **start inside the circle** are typed. A touch
  that starts anywhere else, even right next to the circle, belongs to the app.
* **EXTENDED**: strokes may also start in the touch zone around the circle (1.0–3.0× the
  diameter, default 1.5×, plus extra reach per side). The app cannot be touched in the zone.
  This is for number gestures that start outside the circle. The centre shows a small dot.

### The centre tap and the zone switch

In 8VIM a tap in the centre types a space. A double tap cannot be told apart from two taps
until the second tap comes or does not come. So **while the zone switch is turned on**:

* a single centre tap types its space after the tap timeout (250 ms by default), or straight
  away when the next stroke starts, so the order of typed text never changes;
* two (or three) quick centre taps switch the zone and type nothing.

The cost: typing two spaces quickly with two centre taps switches the zone instead. Turn the
switch off (or use the triple tap) if that matters; the menu can switch the zone too.
The long press (600 ms) is not offered when the layout maps its own centre long press.

## Not done, and why

* **SYSTEM_ALERT_WINDOW overlay**: not used. The IME window with a touchable region does the
  job without an extra permission. Trade-offs, if it is ever needed: a "draw over other
  apps" permission the user must grant by hand, the overlay is not tied to the input
  connection (it must be shown and hidden manually), and Android 12+ blocks touches through
  untrusted overlays above 80% opacity.
* **Number gestures from very far away**: no limit is needed beyond the largest zone, because
  the sector depends only on angle.

## Risks to check on a real phone

1. Some OEM builds apply a new touchable region late. The region is recomputed on every
   change (`requestLayout`), and the in-view gate stops wrong typing, but a touch in the
   first frame after a move may go to the wrong place.
2. Gesture exclusion (to keep back-swipe from stealing strokes) is capped by Android at
   200 dp per screen edge, and is ignored for the bottom home gesture. That is why free
   positions are kept away from the system-gesture edges.
3. FoldingFeature might not be reported to an input method on some Android or OEM versions.
   The circle then ignores the fold (it still keeps per-shape positions).
4. Edge-to-edge on Android 15: the bars are drawn transparent; check that nothing of the
   keyboard window shows as a coloured band.
5. Number fields switch to text mode when "Use the circle in number fields" is on, so the
   app may get letters if the layout types them. Turn it off to get the number pad.

## Four-colour look (optional)

Settings › Keyboard › Display has a line style option. **Four colours** draws each
sector line in its own colour (blue top-left, red top-right, green bottom-left, yellow
bottom-right by default, each changeable) from the circle to the edge of the keyboard,
like 8pen-style keyboards. Line and ring thickness are separate sliders. "Use the
four-colour look" applies the style with thick lines in one tap, and "Back to the plain
look" undoes it. The floating circle's ticks use the same four colours. Pick a light theme
for a white background. Only drawing changes: gestures and letter positions stay as they
are.

## Coloured sectors on the rim (optional)

Settings › Floating circle › Coloured sectors on the rim draws a coloured arc over each
sector of the circle: blue top, red right, yellow bottom, green left by default (each
changeable, thickness 2–16 dp, default 8). This makes it easy to see which way to move
for each letter group. Small gaps are left at the four boundaries. "Use the four-colour
look" in the Keyboard settings turns it on as well.
