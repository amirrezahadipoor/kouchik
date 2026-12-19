#!/usr/bin/env python3
"""
Kuchik strict auditor.

Runs in CI before every release build. Every rule here exists because it has caught
a real defect in this project (or in the Android world generally), and every rule
fails the build instead of printing a friendly note.

Exit code 1 on the first rule with findings.
"""
import os
import re
import sys
import xml.etree.ElementTree as ET

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
os.chdir(ROOT)

FAIL = []
def fail(rule, detail):
    FAIL.append((rule, detail))

def kt_files():
    for base, dirs, files in os.walk('.'):
        if 'build' in base.split(os.sep) or '.git' in base.split(os.sep):
            continue
        for f in files:
            if f.endswith('.kt'):
                yield os.path.join(base, f)

def rel(p):
    return p[2:] if p.startswith('./') else p

# ---------------------------------------------------------------- strings parity
def rule_strings():
    def keys(path):
        try:
            tree = ET.parse(path)
        except Exception as e:
            fail('strings-parse', f'{path}: {e}')
            return {}
        out = {}
        for node in tree.getroot():
            if node.tag == 'string' and node.get('name'):
                out[node.get('name')] = ''.join(node.itertext()).strip()
        return out

    modules = {}
    for base, dirs, files in os.walk('.'):
        parts = base.split(os.sep)
        if 'build' in parts or '.git' in parts or 'res' not in parts:
            continue
        if os.path.basename(base) == 'values':
            mod = os.path.dirname(os.path.dirname(base))
            modules.setdefault(mod, {'en': {}, 'fa': {}})['en'] = keys(os.path.join(base, 'strings.xml'))
        elif os.path.basename(base) == 'values-fa':
            mod = os.path.dirname(os.path.dirname(base))
            modules.setdefault(mod, {'en': {}, 'fa': {}})['fa'] = keys(os.path.join(base, 'strings.xml'))

    total = 0
    for mod, langs in modules.items():
        en, fa = langs['en'], langs['fa']
        total += len(en)
        missing = sorted(set(en) - set(fa))
        extra = sorted(set(fa) - set(en))
        if missing:
            fail('strings-missing-fa', f'{mod}: {missing[:8]}')
        if extra:
            fail('strings-orphan-fa', f'{mod}: {extra[:8]}')
        for k, v in en.items():
            if not v:
                fail('strings-empty', f'{mod}: {k}')
            # a format arg count mismatch between languages crashes at runtime
            en_args = len(re.findall(r'%[0-9]*\$?[sd]', v))
            fa_v = fa.get(k)
            if fa_v is not None:
                fa_args = len(re.findall(r'%[0-9]*\$?[sd]', fa_v))
                if en_args != fa_args:
                    fail('strings-format-args', f'{mod}: {k} en={en_args} fa={fa_args}')
    if total < 150:
        fail('strings-count', f'only {total} strings — did resources get dropped?')
    print(f'  strings: {total} keys across {len(modules)} modules')

# ------------------------------------------------- duplicate ids across modules
def rule_duplicate_ids():
    seen = {}
    for base, dirs, files in os.walk('.'):
        parts = base.split(os.sep)
        if 'build' in parts or os.path.basename(base) != 'values':
            continue
        for node in ET.parse(os.path.join(base, 'strings.xml')).getroot():
            if node.tag != 'string' or not node.get('name'):
                continue
            name = node.get('name')
            text = ''.join(node.itertext()).strip()
            seen.setdefault(name, set()).add(text)
    for name, values in seen.items():
        if len(values) > 1:
            fail('strings-conflict', f'{name}: {sorted(values)[:3]}')

# ------------------------------------------------------ hard-coded UI copy in code
PERSIAN = re.compile(r'[\u0600-\u06FF]')
ALLOW = re.compile(r'("[\u0600-\u06FF][^"]*"\s*(,|\))|//.*|@.*)')
def rule_hardcoded_text():
    for path in kt_files():
        if '/src/test/' in path or '/build/' in path:
            continue
        for i, line in enumerate(open(path, encoding='utf-8').read().split('\n'), 1):
            stripped = line.strip()
            if stripped.startswith('//') or stripped.startswith('*') or stripped.startswith('/*'):
                continue
            if '/*' in stripped and '*/' in stripped:
                continue
            m = re.search(r'(text|label|title|body|message|description|contentDescription)\s*=\s*"([^"]*[\u0600-\u06FF][^"]*)"', line)
            if m:
                fail('hardcoded-persian', f'{rel(path)}:{i} {m.group(0)[:60]}')
            m2 = re.search(r'Text\(\s*"([^"]*[\u0600-\u06FF])', line)
            if m2:
                fail('hardcoded-persian', f'{rel(path)}:{i}')

# ------------------------------------------------------------ forbidden constructs
def rule_forbidden():
    patterns = {
        'not-null-bang': r'\w!!',
        'globalscope': r'GlobalScope',
        'runblocking': r'\brunBlocking\b',
        'thread-sleep': r'Thread\.sleep',
        'print': r'\bprintln\(',
        'todo': r'\bTODO\(',
    }
    for path in kt_files():
        text = open(path, encoding='utf-8').read()
        for name, pat in patterns.items():
            for m in re.finditer(pat, text):
                line = text[:m.start()].count('\n') + 1
                fail(name, f'{rel(path)}:{line}')
        if 'fallbackToDestructiveMigration(' in text:
            fail('destructive-migration', rel(path))

# --------------------------------------------------------------- manifest sanity
def rule_manifest():
    path = 'app/src/main/AndroidManifest.xml'
    text = open(path, encoding='utf-8').read()
    perms = re.findall(r'<uses-permission[^>]*android:name="android\.permission\.([A-Z_]+)"[^>]*>', text)
    allowed = {
        'POST_NOTIFICATIONS', 'FOREGROUND_SERVICE', 'FOREGROUND_SERVICE_MEDIA_PROCESSING',
        'FOREGROUND_SERVICE_DATA_SYNC', 'RECEIVE_BOOT_COMPLETED', 'WAKE_LOCK',
        'INTERNET', 'ACCESS_NETWORK_STATE',
        # Android 8/9 only, capped with maxSdkVersion="28" (P0-12).
        'WRITE_EXTERNAL_STORAGE',
    }
    for p in perms:
        if p not in allowed:
            fail('unexpected-permission', p)
    if 'android:allowBackup="false"' not in text:
        fail('allowBackup', 'must stay false')
    if 'android:usesCleartextTraffic="false"' not in text:
        fail('cleartext', 'must stay false')
    if 'android:supportsRtl="true"' not in text:
        fail('rtl', 'supportsRtl must be true')
    if 'launchMode="singleTask"' not in text:
        fail('launch-mode', 'share flow needs singleTask')

# ------------------------------------------------------------------ locale setup
def rule_locale():
    settings = open('core/model/src/main/kotlin/ir/kuchik/core/model/Settings.kt', encoding='utf-8').read()
    if 'val language: AppLanguage = AppLanguage.PERSIAN' not in settings:
        fail('default-language', 'Persian must be the default language')
    if 'persianDigits: Boolean = true' not in settings:
        fail('default-digits', 'Persian digits must be the default')

# ------------------------------------------------------------- room migrations
def rule_migrations():
    db = open('core/data/src/main/kotlin/ir/kuchik/core/data/db/KuchikDatabase.kt', encoding='utf-8').read()
    m = re.search(r'version\s*=\s*(\d+)', db)
    if not m:
        fail('db-version', 'cannot read database version')
        return
    version = int(m.group(1))
    mig = open('core/data/src/main/kotlin/ir/kuchik/core/data/db/KuchikMigrations.kt', encoding='utf-8').read()
    pairs = {int(a): int(b) for a, b in re.findall(r'Migration\((\d+),\s*(\d+)\)', mig)}
    for v in range(1, version):
        if pairs.get(v) != v + 1:
            fail('migration-missing', f'no Migration({v}, {v + 1}) for database version {version}')
    if 'addMigrations(*KuchikMigrations.ALL)' not in db:
        fail('migration-registered', 'ALL must be installed on the builder')

# ------------------------------------------------------------- layout hard limits
def rule_layout():
    for path in kt_files():
        if '/src/test/' in path or '/design/' in path:
            continue
        for i, line in enumerate(open(path, encoding='utf-8').read().split('\n'), 1):
            m = re.search(r'\.(width|height|size)\((\d{3,})\.dp\)', line)
            if m and int(m.group(2)) >= 100:
                fail('fixed-size', f'{rel(path)}:{i} {m.group(0)} — use a fraction of the window')

# --------------------------------------------------------------- color contrast
def _rgb(h):
    h = h[-6:]
    return tuple(int(h[i:i + 2], 16) / 255 for i in (0, 2, 4))

def _lum(c):
    f = lambda x: x / 12.92 if x <= 0.03928 else ((x + 0.055) / 1.055) ** 2.4
    r, g, b = (f(v) for v in c)
    return 0.2126 * r + 0.7152 * g + 0.0722 * b

def _contrast(a, b):
    la, lb = _lum(_rgb(a)), _lum(_rgb(b))
    hi, lo = max(la, lb), min(la, lb)
    return (hi + 0.05) / (lo + 0.05)

def rule_contrast():
    src = open('design/src/main/kotlin/ir/kuchik/design/Theme.kt', encoding='utf-8').read()

    def block(name):
        i = src.index(name)
        j = src.index('\n)', i)
        return dict(re.findall(r'(\w+) = Color\(0x([0-9A-Fa-f]{8})\)', src[i:j]))

    # Roles that are built from named brand constants rather than a hex literal.
    named = {
        'primary': {'light': 'FF5A34D6', 'dark': 'FFCEBCFF'},
        'onPrimary': {'light': 'FFFFFFFF', 'dark': 'FF2A1173'},
        'tertiary': {'light': 'FF7F5C12', 'dark': 'FFE8C87E'},
    }
    light = {'light': block('val KuchikLightScheme')}
    dark = {'dark': block('val KuchikDarkScheme')}
    cards = {'light': 'FFFFFFFF', 'dark': 'FF1C1922'}

    def value(theme, role, tokens):
        if role in tokens:
            return tokens[role]
        return named.get(role, {}).get(theme)

    for theme, holder, pairs in (
        ('light', light, [('onSurface', 'surface'), ('onSurface', 'card'),
                          ('onSurfaceVariant', 'surface'), ('onSurfaceVariant', 'card'),
                          ('onPrimary', 'primary'), ('onTertiaryContainer', 'tertiaryContainer'),
                          ('error', 'surface'), ('tertiary', 'surface')]),
        ('dark', dark, [('onSurface', 'surface'), ('onSurface', 'card'),
                        ('onSurfaceVariant', 'surface'), ('onSurfaceVariant', 'card'),
                        ('onPrimary', 'primary'), ('onTertiaryContainer', 'tertiaryContainer'),
                        ('error', 'surface'), ('tertiary', 'surface')]),
    ):
        tokens = holder[theme]
        for fg_role, bg_role in pairs:
            fg = value(theme, fg_role, tokens)
            bg = cards[theme] if bg_role == 'card' else value(theme, bg_role, tokens)
            if not fg or not bg:
                fail('contrast', f'{theme}: cannot resolve {fg_role} on {bg_role}')
                continue
            ratio = _contrast(fg, bg)
            if ratio < 4.5:
                fail('contrast', f'{theme}: {fg_role} on {bg_role} = {ratio:.2f} (< 4.5)')

# ------------------------------------------------------------------------- run
RULES = [
    rule_strings, rule_duplicate_ids, rule_hardcoded_text, rule_forbidden,
    rule_manifest, rule_locale, rule_migrations, rule_layout, rule_contrast,
]

def main():
    print('Kuchik strict audit')
    for rule in RULES:
        before = len(FAIL)
        try:
            rule()
        except Exception as e:  # a broken rule must not look like a pass
            fail(rule.__name__, f'rule crashed: {e}')
        found = len(FAIL) - before
        print(f'  {"FAIL" if found else "ok  "} {rule.__name__[5:]:16s} ({found} findings)')

    if FAIL:
        print('\nStrict audit failed:')
        for rule, detail in FAIL:
            print(f'  [{rule}] {detail}')
        return 1
    print('\nAll strict rules passed.')
    return 0

if __name__ == '__main__':
    sys.exit(main())
