#!/usr/bin/env python3
"""i18n coverage guard for NAJE Android.

Fails when:
- a language resource set misses/extra keys, placeholders differ, values empty,
  or Arabic UI text appears in an LTR language set;
- locales_config.xml does not list exactly LANGUAGES;
- an inline English source string (Loc.pick/helper/catalog pair) has no
  dictionary entry in any dictionary language, or an Arabic-only Loc.ar string has no English
  entry, or an English-only Loc.en string has no Arabic entry;
- an Arabic literal in Kotlin is neither paired with English, nor in the
  Arabic dictionary, nor matched by tools/i18n_allowlist.txt (documented
  non-UI categories: model prompts, Arabic text processing, comparisons,
  logs, content-language document text).

Adding a language later: add its code to LANGUAGES, values-<code> resources,
locales_config entry, and I18nDict<Code>.kt tables; this guard then covers it.
"""
import glob
import os
import re
import sys
import xml.etree.ElementTree as ET

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
LANGUAGES = ["ar", "en", "fr", "es", "tr", "pt", "de", "zh", "ja", "hi"]
# Resource folder / locales_config tag per code (zh = Simplified Chinese).
FOLDERS = {c: f"values-{c}" for c in LANGUAGES}
FOLDERS["zh"] = "values-b+zh+Hans"
LOCALE_TAGS = {c: c for c in LANGUAGES}
LOCALE_TAGS["zh"] = "zh-Hans"
DICT_LANGS = ["fr", "es", "tr", "pt", "de", "zh", "ja", "hi"]  # dictionary languages
AR = re.compile(r"[\u0600-\u06FF]")
LIT = re.compile(r'"(?:\\.|[^"\\])*"')
errors = []


def unq(raw):
    s = raw[1:-1]
    out, i = "", 0
    while i < len(s):
        c = s[i]
        if c == "\\" and i + 1 < len(s):
            n = s[i + 1]
            out += {"n": "\n", "t": "\t", "r": "\r", '"': '"', "\\": "\\", "$": "$"}.get(n, n)
            i += 2
        else:
            out += c
            i += 1
    return out


def load_strings(folder):
    out = {}
    for f in sorted(glob.glob(os.path.join(ROOT, "app/src/main/res", folder, "strings*.xml"))):
        for el in ET.parse(f).getroot():
            if el.tag == "string":
                out[el.get("name")] = "".join(el.itertext())
    return out


def check_resources():
    base = load_strings("values")
    ph = lambda s: sorted(re.findall(r"%\d+\$[sd]|%[sd]", s))
    for code in LANGUAGES:
        m = base if code == "en" else load_strings(FOLDERS[code])
        if set(base) - set(m):
            errors.append(f"{code}: missing keys {sorted(set(base)-set(m))[:10]}")
        if set(m) - set(base):
            errors.append(f"{code}: extra keys {sorted(set(m)-set(base))[:10]}")
        for k, v in m.items():
            if not v.strip():
                errors.append(f"{code}/{k}: empty")
            if k in base and ph(base[k]) != ph(v):
                errors.append(f"{code}/{k}: placeholders differ")
            if code != "ar" and k != "lang_ar" and AR.search(v):
                errors.append(f"{code}/{k}: Arabic value in LTR set")
    print(f"resources: {len(base)} keys x {len(LANGUAGES)} languages")


def check_locales_config():
    f = os.path.join(ROOT, "app/src/main/res/xml/locales_config.xml")
    names = [el.get("{http://schemas.android.com/apk/res/android}name")
             for el in ET.parse(f).getroot() if el.tag == "locale"]
    expected = sorted(LOCALE_TAGS[c] for c in LANGUAGES)
    if sorted(names) != expected:
        errors.append(f"locales_config {names} != {expected}")
    print(f"locales_config: {names}")


def kt_files():
    return glob.glob(os.path.join(ROOT, "app/src/main/java/com/qelva/naje/**/*.kt"), recursive=True)


def dict_keys(map_name):
    keys = set()
    for f in kt_files():
        t = open(f, encoding="utf-8").read()
        if map_name not in t:
            continue
        # Chunked tables: private object <MAP>_C<n> { val map = mapOf(...) }
        for m in re.finditer(re.escape(map_name) + r"_C\d+\s*\{\s*val map[^=]*=\s*mapOf\((.*?)\n\s*\)", t, re.S):
            for lit in re.finditer(r'("(?:\\.|[^"\\])*")\s+to\s+"', m.group(1)):
                keys.add(unq(lit.group(1)))
    return keys


def extract_sources():
    en_sources, ar_paired, loc_ar, loc_en, arabic_literals = set(), set(), set(), set(), {}
    for f in kt_files():
        if os.path.basename(f).startswith("I18nDict"):
            continue
        t = open(f, encoding="utf-8").read()
        toks = [(m.start(), m.end(), unq(m.group(0))) for m in LIT.finditer(t)]
        lines = t.splitlines()
        for pos, _, s in toks:
            if AR.search(s):
                line = lines[t.count("\n", 0, pos)] if lines else ""
                arabic_literals.setdefault(s, []).append((os.path.basename(f), line))
        for (s1, e1, a), (s2, e2, b) in zip(toks, toks[1:]):
            if re.fullmatch(r"\s*(,|to)\s*", t[e1:s2]) and AR.search(a) and not AR.search(b) and b.strip():
                ar_paired.add(a)
                en_sources.add(b)
        for m in re.finditer(r"Loc\.ar\(\s*(\"(?:\\.|[^\"\\])*\")", t):
            loc_ar.add(unq(m.group(1)))
        for m in re.finditer(r"Loc\.en\(\s*(\"(?:\\.|[^\"\\])*\")", t):
            loc_en.add(unq(m.group(1)))
    return en_sources, ar_paired, loc_ar, loc_en, arabic_literals


def check_dictionaries():
    en_sources, ar_paired, loc_ar, loc_en, arabic_literals = extract_sources()
    en_sources = {s for s in en_sources if re.search(r"[A-Za-z]", s) and s.strip() != "to"}
    for code in DICT_LANGS:
        keys = dict_keys(f"I18N_{code.upper()}_FROM_EN")
        missing = en_sources - keys
        print(f"dict {code}: {len(keys)} entries, {len(missing)} missing inline sources")
        if missing:
            errors.append(f"dict {code} missing {len(missing)} e.g. {sorted(missing)[:5]}")
    en_from_ar = dict_keys("I18N_EN_FROM_AR")
    missing = loc_ar - en_from_ar
    print(f"dict en-from-ar: {len(en_from_ar)} entries, {len(missing)} missing Loc.ar")
    if missing:
        errors.append(f"en-from-ar missing {len(missing)} e.g. {sorted(missing)[:5]}")
    ar_from_en = dict_keys("I18N_AR_FROM_EN")
    missing = {s for s in loc_en if re.search(r"[A-Za-z]", s)} - ar_from_en
    print(f"dict ar-from-en: {len(ar_from_en)} entries, {len(missing)} missing Loc.en")
    if missing:
        errors.append(f"ar-from-en missing {len(missing)} e.g. {sorted(missing)[:5]}")

    nonui = set()
    nonui_path = os.path.join(ROOT, "tools/i18n_nonui_ar.json")
    if os.path.exists(nonui_path):
        import json as _json
        nonui = {i["text"] for i in _json.load(open(nonui_path, encoding="utf-8"))["items"]}
    allow = []
    allow_path = os.path.join(ROOT, "tools/i18n_allowlist.txt")
    if os.path.exists(allow_path):
        for line in open(allow_path, encoding="utf-8"):
            line = line.strip()
            if line and not line.startswith("#"):
                allow.append(re.compile(line))
    non_ui_line = re.compile(
        r"Regex\(|\.contains\(|startsWith\(|endsWith\(|Log\.|println|dlog|"
        r"containsMatchIn|\.replace\(|optString\(|getString\(|put\(\"|"
        r"when \(|->\s*\"|==\s*\"|!=\s*\""
    )
    uncovered = []
    for s, occs in arabic_literals.items():
        if s in ar_paired or s in en_from_ar or s in loc_ar or s in nonui:
            continue
        if all(non_ui_line.search(line) for _, line in occs):
            continue
        if any(p.search(s) or any(p.search(f) for f, _ in occs) for p in allow):
            continue
        uncovered.append((occs[0][0], s))
    print(f"arabic literals: {len(arabic_literals)} unique, {len(uncovered)} uncovered")
    if uncovered:
        errors.append(f"{len(uncovered)} uncovered Arabic literals e.g. {uncovered[:5]}")


def main():
    check_resources()
    check_locales_config()
    check_dictionaries()
    if errors:
        print("\ni18n coverage FAILED:")
        for e in errors:
            print(" -", e)
        return 1
    print("\ni18n coverage PASSED")
    return 0


if __name__ == "__main__":
    sys.exit(main())
