#!/usr/bin/env python3
"""
Naje Android Vendor / Model Strings Guard (P12-10).

Fails if any user-visible Android string resource (res/values*/strings*.xml) or
non-admin Kotlin Compose UI string literal mentions an AI model or vendor name
(Gemini, Google AI/Cloud/Grounding/ADK, OpenAI, ChatGPT, GPT, Claude, Anthropic,
Grok, Veo, Imagen, Flux, ElevenLabs, Vertex, Llama, Mistral, DeepSeek, Sora,
Midjourney, DALL-E, Qwen, Perplexity, Cohere, Arabic equivalents, etc.).

Allowlists:
  - Admin-only screens (Admin*.kt) and admin_* XML string keys.
  - Explicit inline marker `vendor-guard-allow: admin` for admin-only UI blocks.
  - Platform store, OAuth sign-in, and user Workspace connector labels
    (`Google Play`, `Google Workspace`, `Google Drive/Docs/Sheets/Slides/Forms/Keep`,
    `Google OAuth`, `Continue with Google`, `No Google account`, `حساب Google`)
    that name a user-facing platform/connector rather than an underlying AI model.
  - Internal scrubber regex definitions (L10n.kt, BotEvents.kt, Dictation.kt,
    AiStudio.kt, Campaign.kt) and internal wire IDs (`"veo"`, `"veo-pro"`,
    `"veo-ultra"`, `"veo-lite"`, `"google"` connector key).

Usage:
  python3 scripts/check_vendor_strings.py
  python3 scripts/check_vendor_strings.py --res-dir path/to/res --kotlin-dir path/to/kt
  python3 scripts/check_vendor_strings.py --self-test
"""

from __future__ import annotations

import argparse
import re
import sys
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path

BANNED_VENDOR_RE = re.compile(
    r"(?:"
    r"\b(?:gemini|gpt(?:-\d[\w.-]*)?|openai|chatgpt|claude|anthropic|llama|mistral|"
    r"deepseek|grok|imagen|veo|flux|elevenlabs|vertex(?:\s+ai)?|palm|bard|"
    r"perplexity|cohere|midjourney|sora|dall-?e|qwen|sonnet|opus|haiku|"
    r"google\s+ai(?:\s+studio)?|google\s+cloud|google\s+grounding|google\s+adk|google)\b"
    r"|جيميني|جيمناي|أوبن\s*إيه\s*آي|كلود|غروك|جروك|شات\s*جي\s*بي\s*تي|"
    r"محرك\s*بحث\s*جوجل|جوجل\s*كلاود|جوجل\s*إيه\s*آي"
    r")",
    re.IGNORECASE,
)

# Platform store, OAuth login, and user Workspace connector phrases (not AI models/vendors).
ALLOWED_PLATFORM_GOOGLE_RE = re.compile(
    r"(?:Google\s+Play|Google\s+Workspace|Google\s+Drive|Google\s+Docs|Google\s+Sheets|"
    r"Google\s+Slides|Google\s+Forms|Google\s+Keep(?:/Note)?|Google\s+OAuth|"
    r"Google\s+Connectors?|Google\s*/\s*Drive|Open\s+in\s+Google|"
    r"Continue\s+with\s+Google|No\s+Google\s+account|Connect\s+your\s+Google\s+account|"
    r"موصلات\s+Google|فتح\s+في\s+Google|حساب\s+Google|باستخدام\s+Google|مع\s+Google)",
    re.IGNORECASE,
)

# Admin-only screens are allowed to show model/vendor diagnostics.
ADMIN_FILE_RE = re.compile(r"^Admin.*\.kt$")

# Files whose scrubber regex tables intentionally list vendor names to remove them.
SCRUBBER_FILES = {
    "L10n.kt",
    "BotEvents.kt",
    "Dictation.kt",
    "AiStudio.kt",
    "Campaign.kt",
    "BrandKits.kt",
    "Creatively.kt",
    "Polish.kt",
}

# Exact internal wire IDs (never user-facing text).
INTERNAL_WIRE_IDS = {
    "veo",
    "veo-lite",
    "veo-pro",
    "veo-ultra",
    "veo-3.1",
    "veo-3.1-lite",
    "gemini-2.5",
    "google",
    "google-workspace",
    "google_workspace",
}

# Narrow per-file non-AI UI allowlist (SEO preview / UI auth form example).
ALLOWED_KOTLIN_LITERALS_BY_FILE = {
    "BuildSettingsSeo.kt": {
        "Google search preview",
        "معاينة نتيجة جوجل",
        "Optimize appearance in Google and social media",
    },
    "WebChat.kt": {
        "An auth form with a Google button.",
    },
}

# Internal filter/host tables that must name vendors to do their job
# (cost-label denylist, scrubber regex, grounding-host validators).
# Never user-visible: checked only for exact-literal membership.
INTERNAL_TABLE_LITERALS_BY_FILE = {
    "CostSheet.kt": {
        "gemini", "google", "vertex", "openai", "chatgpt", "claude",
        "anthropic", "deepseek", "nvidia", "veo", "omni", "imagen",
        "lyria", "nano banana", "nano-banana", "chirp", "gemma", "llama",
        "mistral", "qwen", "sora", "whisper", "gpt-", "argon", "carbon",
        "neon", "hydrogen", "جوجل", "جيميناي", "جيميني", "فيرتكس",
    },
    "SearchSourcesUi.kt": {
        "vertexaisearch.cloud.google.com",
        "grounding-api-redirect.googleusercontent.com",
        r"(?:\\b(?:gemini|google|openai|chatgpt|claude|anthropic|veo|vertex\\s*ai|vertexaisearch)\\b|جيميني|جيمناي)",
        ".cloud.google.com",
        ".googleusercontent.com",
    },
}

STRING_LIT_RE = re.compile(r'"([^"\\]*(?:\\.[^"\\]*)*)"')
DEBUG_LOG_LINE_RE = re.compile(r'\b(?:Log\.[dvie]|dlog|println)\s*\(')
RAW_STR_RE = re.compile(r'"""(.*?)"""', re.DOTALL)


def strip_allowed_platform_google(text: str) -> str:
    return ALLOWED_PLATFORM_GOOGLE_RE.sub("", text)


def find_banned_match(text: str) -> str | None:
    cleaned = strip_allowed_platform_google(text)
    m = BANNED_VENDOR_RE.search(cleaned)
    return m.group(0) if m else None


def check_xml_dir(res_dir: Path) -> list[str]:
    violations: list[str] = []
    if not res_dir.is_dir():
        return violations
    xml_files = sorted(p for p in res_dir.rglob("strings*.xml") if p.is_file())
    for xml_path in xml_files:
        try:
            tree = ET.parse(xml_path)
        except ET.ParseError as exc:
            violations.append(f"{xml_path}: XML parse error: {exc}")
            continue
        root = tree.getroot()
        for elem in root:
            name = (elem.attrib.get("name") or "").strip()
            if name.startswith("admin_"):
                continue
            if elem.tag == "string":
                text = "".join(elem.itertext())
                hit = find_banned_match(text)
                if hit:
                    violations.append(
                        f"{xml_path.parent.name}/{xml_path.name} <string name=\"{name}\">: "
                        f"banned vendor/model term '{hit}' in \"{text.strip()[:100]}\""
                    )
            elif elem.tag in ("string-array", "plurals"):
                for item in elem.findall("item"):
                    text = "".join(item.itertext())
                    hit = find_banned_match(text)
                    if hit:
                        violations.append(
                            f"{xml_path.parent.name}/{xml_path.name} <{elem.tag} name=\"{name}\">: "
                            f"banned vendor/model term '{hit}' in \"{text.strip()[:100]}\""
                        )
    return violations


def is_scrubber_line(filename: str, line: str) -> bool:
    if filename not in SCRUBBER_FILES:
        return False
    stripped = line.strip()
    return any(
        tok in stripped
        for tok in (
            "Regex(",
            'to "Naje',
            'to "ناجي"',
            "SCRUB",
            "BRAND",
            "(?i)",
            "(?:",
            "naje_adk_computer_agent",
            "speech\\.googleapis",
        )
    )


def mask_raw_strings(src: str) -> str:
    """Blank out triple-quoted raw-string blocks (keeping newlines) so the
    line-based literal pass neither double-reports raw-string hits nor
    trips over comment-looking text inside prompts/samples."""

    def blank(m: re.Match[str]) -> str:
        return re.sub(r"[^\n]", " ", m.group(0))

    return RAW_STR_RE.sub(blank, src)


def check_raw_blocks(fname: str, src: str, file_allowed: set[str]) -> list[str]:
    """Scan triple-quoted raw-string blocks as a unit: the line-based pass
    only sees quoted text on a single line, so a vendor/model name on its
    own line inside a prompt or sample would otherwise pass unseen."""
    violations: list[str] = []
    for m in RAW_STR_RE.finditer(src):
        lineno = src.count("\n", 0, m.start()) + 1
        opener = src[: m.start()].rsplit("\n", 1)[-1]
        if "vendor-guard-allow: admin" in opener:
            continue
        if DEBUG_LOG_LINE_RE.search(opener):
            continue
        body = m.group(1)
        if fname in SCRUBBER_FILES:
            body = "\n".join(
                line for line in body.split("\n") if not is_scrubber_line(fname, line)
            )
        if not body.strip():
            continue
        if body.strip() in file_allowed:
            continue
        if body.strip().lower() in INTERNAL_WIRE_IDS:
            continue
        hit = find_banned_match(body)
        if hit:
            violations.append(
                f'{fname}:{lineno}: banned vendor/model term \'{hit}\' in raw string "{body.strip()[:100]}"'
            )
    return violations


def check_kotlin_dir(kotlin_dir: Path) -> list[str]:
    violations: list[str] = []
    if not kotlin_dir.is_dir():
        return violations
    for kt_path in sorted(kotlin_dir.rglob("*.kt")):
        if not kt_path.is_file():
            continue
        fname = kt_path.name
        if ADMIN_FILE_RE.match(fname):
            continue
        in_block_comment = False
        file_allowed = ALLOWED_KOTLIN_LITERALS_BY_FILE.get(fname, set())
        table_allowed = INTERNAL_TABLE_LITERALS_BY_FILE.get(fname, set())
        src = kt_path.read_text(encoding="utf-8")
        violations.extend(check_raw_blocks(fname, src, file_allowed))
        for lineno, raw_line in enumerate(mask_raw_strings(src).splitlines(), 1):
            line = raw_line
            if "vendor-guard-allow: admin" in line:
                continue
            if in_block_comment:
                if "*/" in line:
                    line = line.split("*/", 1)[1]
                    in_block_comment = False
                else:
                    continue
            while "/*" in line:
                before, rest = line.split("/*", 1)
                if "*/" in rest:
                    line = before + rest.split("*/", 1)[1]
                else:
                    line = before
                    in_block_comment = True
                    break
            code = re.sub(r'(?<!:)//.*$', '', line)
            if is_scrubber_line(fname, code):
                continue
            if DEBUG_LOG_LINE_RE.search(code):
                continue
            for lit in STRING_LIT_RE.findall(code):
                if lit in file_allowed or lit in table_allowed:
                    continue
                if lit.lower() in INTERNAL_WIRE_IDS:
                    continue
                if "http://" in lit or "https://" in lit or lit.startswith("/api/"):
                    continue
                if any(
                    tok in lit
                    for tok in (
                        "com.google.",
                        "googleapis.com",
                        "play-services",
                        "android.permission.",
                    )
                ):
                    continue
                hit = find_banned_match(lit)
                if hit:
                    violations.append(
                        f"{fname}:{lineno}: banned vendor/model term '{hit}' in \"{lit[:100]}\""
                    )
    return violations


def run_self_test(repo_root: Path) -> int:
    res_dir = repo_root / "app" / "src" / "main" / "res"
    kt_dir = repo_root / "app" / "src" / "main" / "java" / "com" / "qelva" / "naje"
    real_violations = check_xml_dir(res_dir) + check_kotlin_dir(kt_dir)
    if real_violations:
        print("SELF-TEST FAIL: repository currently has vendor-string violations:", file=sys.stderr)
        for v in real_violations:
            print(f"  - {v}", file=sys.stderr)
        return 1

    with tempfile.TemporaryDirectory(prefix="naje-vendor-guard-") as tmp:
        tmp_path = Path(tmp)

        bad_res = tmp_path / "bad_res" / "values"
        bad_res.mkdir(parents=True)
        (bad_res / "strings_bad.xml").write_text(
            '<?xml version="1.0" encoding="utf-8"?>\n'
            "<resources>\n"
            '  <string name="user_hint">Powered by Gemini and Claude</string>\n'
            '  <string name="user_ar">يعمل بنموذج جيميني</string>\n'
            '  <string name="user_google_ai">Google AI Studio response</string>\n'
            '  <string name="admin_debug_model">Admin diagnostic: Gemini / OpenAI / Veo</string>\n'
            "</resources>\n",
            encoding="utf-8",
        )
        xml_hits = check_xml_dir(tmp_path / "bad_res")
        if len(xml_hits) != 3:
            print(
                f"SELF-TEST FAIL: expected 3 XML violations (admin_ allowlisted), got {len(xml_hits)}: {xml_hits}",
                file=sys.stderr,
            )
            return 1

        kt_tmp = tmp_path / "kt"
        kt_tmp.mkdir()
        (kt_tmp / "BotSampleUi.kt").write_text(
            'package com.qelva.naje\n'
            'fun demo() { val s = "مدعوم بواسطة OpenAI" }\n',
            encoding="utf-8",
        )
        (kt_tmp / "AdminDiagnostics.kt").write_text(
            'package com.qelva.naje\n'
            'fun adminInfo() { val s = "Upstream: Gemini / Claude / Veo" }\n',
            encoding="utf-8",
        )
        # Raw `"""..."""` block with the vendor name on its own quoteless
        # line: invisible to the old line-based literal pass.
        (kt_tmp / "RawPrompt.kt").write_text(
            'package com.qelva.naje\n'
            'val sys = """You are a helpful assistant.\n'
            'Powered by Claude for reasoning tasks."""\n',
            encoding="utf-8",
        )
        # Scrubber regex tables intentionally list vendor names, even inside
        # raw strings: must stay silent.
        (kt_tmp / "Dictation.kt").write_text(
            'package com.qelva.naje\n'
            'private val RE = Regex(\n'
            '    """(?i)\\b(gemini|claude)\\b""",\n'
            ')\n',
            encoding="utf-8",
        )
        kt_hits = check_kotlin_dir(kt_tmp)
        raw_hits = [h for h in kt_hits if "RawPrompt.kt" in h and "raw string" in h]
        if len(kt_hits) != 2 or not raw_hits or "BotSampleUi.kt" not in kt_hits[0]:
            print(
                "SELF-TEST FAIL: expected 2 Kotlin violations "
                f"(BotSampleUi.kt literal + RawPrompt.kt raw string, Admin/scrubber allowlisted), got: {kt_hits}",
                file=sys.stderr,
            )
            return 1

    print(
        "SELF-TEST OK: repo clean, non-admin XML/Kotlin vendor strings rejected, "
        "admin screens & admin_* keys allowlisted."
    )
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description="Naje Android vendor/model strings guard (P12-10).")
    parser.add_argument("--res-dir", help="Override Android res directory to scan.")
    parser.add_argument("--kotlin-dir", help="Override Kotlin source directory to scan.")
    parser.add_argument("--self-test", action="store_true", help="Run positive and negative guard self-tests.")
    args = parser.parse_args()

    repo_root = Path(__file__).resolve().parent.parent

    if args.self_test:
        return run_self_test(repo_root)

    res_dir = Path(args.res_dir) if args.res_dir else repo_root / "app" / "src" / "main" / "res"
    kt_dir = Path(args.kotlin_dir) if args.kotlin_dir else repo_root / "app" / "src" / "main" / "java" / "com" / "qelva" / "naje"

    violations = check_xml_dir(res_dir) + check_kotlin_dir(kt_dir)
    if violations:
        print("Vendor/model strings guard FAILED (P12-10):", file=sys.stderr)
        for v in violations:
            print(f"  - {v}", file=sys.stderr)
        return 1

    print("Vendor/model strings guard PASSED (user-visible strings & non-admin Kotlin UI clean).")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
