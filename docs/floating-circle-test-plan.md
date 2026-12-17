# Floating circle: hand test plan

Phone: Honor Magic V5 (folded and unfolded). Install the debug build, set 8VIM as the
keyboard, load your layout (Canumeral), then Settings › Floating circle › Keyboard mode ›
Floating circle. Tick each line when it passes; note the Android version.

## 1. Before anything: old behaviour

- [ ] Keyboard mode Classic: the keyboard looks and types exactly as before.
- [ ] Keyboard mode Floating window: as before.

## 1b. Navigation bar and floating window (fixes)

- [ ] Classic mode: the bottom row of letters, the number pad, symbols and selection keys
      sit above the gesture bar and can be tapped.
- [ ] Floating circle mode, number field (with "Use the circle in number fields" off): the
      number pad sits above the gesture bar.
- [ ] Floating window mode, unfolded: drag a corner; the window can be made small
      (down to about 180 dp). The reset button gives a medium size.

## 2. Messaging app (for example Messages or WhatsApp)

- [ ] The circle appears docked at the bottom centre; the message box sits just above it.
- [ ] Letters, space (centre tap), backspace and enter type as on the classic keyboard.
- [ ] The conversation above the circle scrolls and its buttons can be tapped.
- [ ] Tap the send button / attachment button when it is next to the circle: it works in
      CIRCLE ONLY.

## 3. Browser (Chrome)

- [ ] Type in the address bar; the page below stays usable.
- [ ] Tap a link right next to the circle in CIRCLE ONLY: the link opens, nothing is typed.
- [ ] Back-swipe from the screen edge still works when the circle is not at that edge.

## 4. Handedness and placement

- [ ] Docked side Right hand / Left hand / Centre move the circle.
- [ ] Distance from the edge changes the gap.
- [ ] Long-press the centre › Edit position, drag, Done: the circle stays there after
      closing and reopening the keyboard.
- [ ] After Edit position (low on the screen), the message box still moves above the
      circle. With "Keep the text field above the circle" off, the circle floats over it.
- [ ] Long-press › Reset position: back to docked.
- [ ] Settings › Reset all positions: same, for every screen shape.
- [ ] The circle cannot be dragged under the status bar, the cutout or the gesture edges.

## 5. Fold, unfold, rotate, split

- [ ] Put the circle somewhere free while folded; unfold: it has its own (docked) position
      unfolded; fold again: the folded position is back.
- [ ] Rotate to landscape and back: same idea, positions are kept per shape.
- [ ] Unfolded, half-open (tent / laptop posture): the circle is not on the crease.
- [ ] Split-screen with two apps: the circle stays inside the screen and types.

## 6. Zone switch

- [ ] Double-tap the centre: the small dot appears (EXTENDED), with a short vibration;
      nothing is typed.
- [ ] Double-tap again: the dot disappears (CIRCLE ONLY); nothing is typed.
- [ ] A single centre tap still types one space (a moment later).
- [ ] Centre tap then a letter stroke straight away: space then letter, in that order.
- [ ] With "Always start in CIRCLE ONLY", a new text field starts without the dot.
- [ ] With "Turn the zone off when idle" at 5 s, the dot goes away after 5 s.
- [ ] Zone switch turned off: two centre taps type two spaces.

## 7. Numbers from outside the circle (EXTENDED)

Set Touch zone size 1.5× (default). Turn on EXTENDED.

- [ ] Digits 1, 2, 3 started from the left side of the circle type 1, 2, 3.
- [ ] Digit 5 started from the right side types 5.
- [ ] Digits 0, 4, 6, 7, 8, 9 type correctly.
- [ ] In CIRCLE ONLY the same outside starts type nothing, and touch the app instead.
- [ ] If a start is just out of reach, raise the extra reach on that side and retry.

## 8. Password field (any login page)

- [ ] The circle types into the password field.
- [ ] (Phase 2 will add: no suggestions and no learning here.)

## 9. Settings and menu

- [ ] Long-press › Settings opens the Floating circle settings screen directly.
- [ ] Long-press › Switch keyboard shows the keyboard picker.
- [ ] Opacity presets (Black, Mid, Transparent) and the slider change the circle.
- [ ] Tick marks on/off, length and colour change; ticks sit where sectors change.
- [ ] Changing zone size or reach shows the zone outline for a moment.
- [ ] Number fields: with "Use the circle in number fields" off, the number pad appears
      docked at the bottom and the app above stays usable.

## Notes

Write down any touch that went to the wrong place (app vs keyboard) with where it was and
which mode was on; that points at risk 1 in `floating-circle.md`.
