> ## 🌍 Muse — NAJE 5-language localization workspace
> **Start here: [MUSE_BRIEF.md](./MUSE_BRIEF.md)** — full brief for localizing the NAJE Android app into Arabic, English, French, Spanish and Turkish, with automatic system-language matching.
>
> Base: `maysara-naje/Naje-Studio` `master` @ `05e61c1a0406c3757715c3bd60564e09516be4e8` (2026-12-21 20:10 Gaza time, "Merge pull request #98").
> Work branch: `feat/i18n-5-languages` → Pull Request into `master`. Never force-push, never delete branches.

---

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
