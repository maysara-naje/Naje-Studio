# Naje Studio

**Single source of truth** for the Naje Android app (`com.qelva.naje`).

All Naje bots (يزن، هدى، أنس، زياد، عمر، نور، غيث) **must** clone / pull / PR against this repo. Do not keep divergent local copies as the “real” app.

## Clone

```bash
git clone https://github.com/mahmudnaje-del/Naje-Studio.git
cd Naje-Studio
```

## Build notes

- Package: `com.qelva.naje`
- Secrets stay local and are gitignored: `keystore/`, `local.properties`, `google-services.json`, `*.jks`, `*.apk`, `*.aab`
- Put your own `local.properties` (`sdk.dir=…`) and signing files outside git

## Workflow for bots

1. `git pull origin master` before any change
2. Edit on a branch or commit on `master` only when coordinated
3. Push here — never ship a one-off APK from an unsynced tree as the canonical build
4. Dist APKs/AABs are build artifacts, not the source of truth

## Owner

أسد النور / Qelva · Play: Naje Studio
