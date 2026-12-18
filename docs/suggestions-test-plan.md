# Suggestions: hand test plan

Install the debug build, then open Settings › Suggestions and turn on Show suggestions.
Tick each line when it passes, and note the Android version.

## 1. Defaults and old behaviour

- [ ] A fresh install has suggestions **off**, and nothing appears while typing.
- [ ] With suggestions off, typing in Classic and Floating circle modes behaves exactly
      as before.
- [ ] The Keyboard settings page no longer has its own Word prediction switch.

## 2. Suggestions (Classic mode, a messaging app)

- [ ] Type `I want ` and "to" appears among the suggestions.
- [ ] Type `Thank ` and "you" appears.
- [ ] Type `goo`: the suggestions start with "goo".
- [ ] Tap a suggestion: the half-typed word is replaced by the suggestion plus a space.
- [ ] At the start of a message, suggestions start with a capital letter.
- [ ] Type `HELLO WO`: the suggestions are in capitals.

## 3. Learning

- [ ] Type `pineapple pizza ` three times. Then type `pineapple `: "pizza" comes first.
- [ ] Type `iPhone ` a few times. Then type `ip`: the suggestion is "iPhone".
- [ ] Turn off Learn from my typing, then type a new word pair several times: it is not
      suggested.
- [ ] Turn off the English list and turn on Spanish. Type `Vamos a `: Spanish words
      appear.

## 4. Privacy

- [ ] In a password field (for example an app's login screen), no suggestions appear.
      Type `secretword ` several times, then type `secretw` in a normal field: nothing
      is suggested.
- [ ] In a Chrome incognito tab's address bar or a page field, no suggestions appear and
      nothing is learned.
- [ ] In a number field (phone or PIN), no suggestions appear.
- [ ] Clear learned data › Delete shows "Learned data deleted". After that, the
      `pineapple pizza` pair from step 3 is gone.
- [ ] Clear learned data › Cancel deletes nothing.
- [ ] Settings › Apps › 8VIM › Permissions: no network permission is listed.

## 5. Floating circle

- [ ] In Floating circle mode, suggestions appear as chips above the circle.
- [ ] Settings › Where suggestions appear › Left / Right moves them. With the circle
      docked at the right edge, Right flips them to the left.
- [ ] With the circle near the top, Above shows the chips below the circle.
- [ ] Tapping a chip commits the word.
- [ ] After 4 s idle the chips fade out. Then the app under where they were can be
      tapped.
- [ ] With Fade set to Never, the chips stay while there are suggestions.
- [ ] During Edit position, no chips are shown.
- [ ] Unfolded (Magic V5): the chips stay on screen and away from the hinge.
