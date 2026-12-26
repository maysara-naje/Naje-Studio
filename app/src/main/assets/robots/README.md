# Animated WebP «مساعدك» previews

All 20 files are here (delivered 2026-12-25, each verified: 512x512, 24 frames,
alpha, infinite loop). `AssistantRobotWebP.assetPath()` builds the name, so any
replacement must match exactly:

```
musaidak-idle-<theme>-<colour>.webp
```

- `<theme>`: `white` or `black`. The white-theme robot is shown in the app's dark
  mode and the black-theme robot in light mode (the owner's mapping).
- `<colour>`: `gold`, `green`, `purple`, `blue`, `pink`, `red`, `orange`, `cyan`,
  `yellow`, `teal` - the same ids as `ASSISTANT_ACCENTS` and the GLB body
  variants.
- Format: 512x512, transparent RGBA, 2s seamless loop at 12fps (24 frames).

That is 20 files, 10 colours x 2 themes. Until a file is present the UI falls
back to the existing static face, so a missing asset is a graceful fallback and
never a blank slot.

## Expressions (owner spec, 2026-12-25)

The robot carries exactly 50 expressions, one baked shape key each, named
exactly as the guide lists them, in this order:

GazeLeft, GazeRight, GazeUp, GazeDown, ReadRTLStart, ReadRTLEnd, Blink, Focus,
Thinking, Happy, Sad, Angry, Affection, Surprise, Playful, Hearts, BrokenHeart,
Tears, TearWell, StarEyes, Sparkle, XEyes, Dizzy, Confusion, Curious, Sleepy,
Asleep, WinkLeft, WinkRight, Squint, Laughing, Crying, Shocked, Scared,
Determined, Smug, Bored, Relieved, Nervous, Embarrassed, Disappointed,
Suspicious, Excited, Melting, Flame, Swirl, Annoyed, Grateful, HeartWink,
Loading.

Contract for the export:
- One shape key per expression, exactly the name above (case matters in the GLB;
  the app matches case-insensitively and ignores unknown names).
- Single control: the chosen key is set to 1 and every other expression key is
  0. There are no combinable pills.
- The 20 body variants stay as the GLB's KHR_materials_variants named
  "BODY white-<colour>" / "BODY black-<colour>", colours gold, green, purple,
  blue, pink, red, orange, cyan, yellow, teal.

App side, when the keys land:
- the server writes `task.expression = { key, at, source }` on the turn (fast
  classifier first, the model's own tagged expression as the later, winning
  write);
- the robot scene reads that key, resolves it against its target list and drives
  the single weight; a key it does not know leaves the current face untouched.
