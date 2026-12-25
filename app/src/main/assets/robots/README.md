# Animated WebP «مساعدك» previews

Drop the rendered files here. `AssistantRobotWebP.assetPath()` builds the name,
so the files must match exactly:

```
musaidak-idle-<theme>-<colour>.webp
```

- `<theme>`: `white` or `black`. The white-theme robot is shown in the app's dark
  mode and the black-theme robot in light mode (the owner's mapping).
- `<colour>`: `gold`, `green`, `purple`, `blue`, `pink`, `red`, `orange`, `cyan`,
  `yellow`, `teal` - the same ids as `ASSISTANT_ACCENTS` and the GLB body
  variants.
- Format: 512x512, transparent RGBA, 2.5s seamless loop at 24fps.

That is 20 files, 10 colours x 2 themes. Until a file is present the UI falls
back to the existing static face, so a missing asset is a graceful fallback and
never a blank slot.
