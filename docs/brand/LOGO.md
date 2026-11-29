# Cadence logo

Files: `cadence-mark-on-dusk.svg` (app icon look), `cadence-mark.svg` (colour mark for light backgrounds), `cadence-mark-mono.svg` (one colour). Android: `res/drawable/ic_launcher_foreground.xml`, `ic_launcher_background.xml`, `ic_launcher_monochrome.xml` (themed icons, Android 13+), `ic_cadence_mark.xml` (24dp in-app mark).

## How it was designed

**1. Product.** Cadence turns speech into text inside any app. It is a keyboard: it lives at the edge of other apps, quietly, and wins by being fast and trustworthy (passwords never leave the phone, no tracking).

**2. People and moments.** One hand, phone up, in WhatsApp, Notes, mail or a browser. They glance at the icon in the keyboard picker and app drawer, at 24–48dp, often next to Gboard and SwiftKey.

**3. What the mark must say.** Voice becomes text. Calm, not loud. Recognisable at 24dp and in one colour. Not a microphone (every voice app is a microphone) and not Google's colours.

**4. Concepts explored.**
- *Rhythm bars* — sound bars settling into a text line. Clear story, but generic (looks like any audio app) and muddy at 24dp.
- *Ripple dot* — a voice dot with rings. Pretty, but says "audio", not "typing", and reads like a radio/cast icon.
- *Open C + cursor* (chosen) — a ring of voice energy, open like the letter C, that closes into a text cursor. It says *Cadence*, *voice* (the ring is a sound wave seen end-on) and *typing* (the cursor) in two shapes.

**5. Checks.**
- Power-button test: an earlier version put the cursor in the centre of the ring and looked like a power symbol. The cursor now sits *in the opening*, aligned with the ring, so it reads "C|".
- 24dp, one colour, light and dark backgrounds, circle / squircle masks: all legible.
- Gradient follows the design system: bright, sharp leading edge at the cursor; soft tail fading into the night background.

## Spec

- Ring: radius 22, stroke 8.5, round caps, open 100° on the right (108-unit adaptive grid, centre 50,54).
- Cursor: 7.5 × 21, fully rounded, centred on the ring's radius in the opening.
- Ring gradient (sweep): `#F4F0FF` at the head → `#C9B6FF` → `#7C5CFA` → `#3B45C4` at 60% at the tail.
- Background: `#0E0E13` → `#171A4A` → `#2B2F86` (diagonal).
- Clear space: one cursor width on every side. Minimum size: 16dp.
