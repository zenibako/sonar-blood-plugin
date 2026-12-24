#!/usr/bin/env python3
"""Compare the plugin with a Blood release.

Usage: check_blood_release.py BLOOD_BINARY LINT_TYPES_SOURCE

Compares src/main/resources/.../rules.json with the lint rules in the
compiler's source (compiler/lint/types.blood at the release's tag), and
rewrites the reports in src/test/resources with that release, so that
`mvn verify` then tests the plugin against its real output.

Prints each difference and exits with 1 when there is one.
"""

import json
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RULES = ROOT / "src/main/resources/io/github/zenibako/sonar/blood/rules.json"
FIXTURES = {
    ROOT / "src/test/resources/clean/pkg": ["--dead"],
    ROOT / "src/test/resources/broken": [],
}
# Not lint rules: the plugin makes these from the compiler's other output.
OWN_RULES = {"compile_error", "dead_code"}
# Still in the compiler's table, but never reported any more.
RETIRED = {"silent_vec_append"}

RULE_ROW = re.compile(r"rule:\s*(?:RuleId)?\.(\w+),.*?severity:\s*(?:Severity)?\.(\w+)")


def snake_case(name):
    return re.sub(r"(?<!^)([A-Z])", r"_\1", name).lower()


def compiler_rules(source):
    return {snake_case(rule): severity.lower() for rule, severity in RULE_ROW.findall(source)}


def compare_rules(theirs, ours):
    if not theirs:
        return ["No rules found in the compiler's source: its layout has changed."]
    problems = []
    for rule in sorted(theirs.keys() - ours.keys() - RETIRED):
        problems.append(f"New rule: {rule} ({theirs[rule]})")
    for rule in sorted(ours.keys() - theirs.keys() - OWN_RULES):
        problems.append(f"Removed rule: {rule}")
    for rule in sorted(ours.keys() & theirs.keys()):
        if ours[rule] != theirs[rule]:
            problems.append(f"Changed severity: {rule} is now {theirs[rule]}, was {ours[rule]}")
    return problems


def write_report(blood, package, options):
    result = subprocess.run(
        [blood, "--json", "lint", *options], cwd=package, capture_output=True, text=True, check=False)
    try:
        report = json.loads(result.stdout)
    except json.JSONDecodeError:
        return [f"No JSON from `blood --json lint` in {package.name} (exit {result.returncode})"]
    (package / "lint.json").write_text(
        json.dumps(report, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    return []


def main():
    blood, source = sys.argv[1:]
    ours = {rule["key"]: rule["severity"] for rule in json.loads(RULES.read_text(encoding="utf-8"))}
    problems = compare_rules(compiler_rules(Path(source).read_text(encoding="utf-8")), ours)
    for package, options in FIXTURES.items():
        problems += write_report(str(Path(blood).resolve()), package, options)
    print("\n".join(problems) or "The plugin matches this release.")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
