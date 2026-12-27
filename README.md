# Blood for SonarQube

A SonarQube plugin for the [Blood](https://github.com/anomalyco/blood) programming language. It makes SonarQube recognize
`.blood` files and show what `blood lint` finds in them, on the right lines and with each rule on the Rules page. The
issues count toward the quality gate.

The plugin does not parse Blood itself. The Blood compiler does the checking, and the plugin reads its report. This is
an unofficial project, not made by the Blood team or by Sonar.

## Install

1. Download the jar from the [latest release](https://github.com/zenibako/sonar-blood-plugin/releases/latest).
2. Put it in SonarQube's `extensions/plugins` folder.
3. Restart SonarQube.

It needs a SonarQube with plugin API 10.14 or later. It has been tested on Community Build 26.11, with reports from
Blood 0.0.19, 0.0.22 and 0.0.25.

## Use

Make the report in the folder that holds `package.blood`, before the scan:

```sh
blood --json lint > blood-lint-report.json || true
```

`blood lint` exits with 1 when it finds a warning. The `|| true` lets the scan run anyway, so that SonarQube can show
the findings and its quality gate can decide.

Then tell the scanner where the report is, in `sonar-project.properties`:

```properties
sonar.blood.lint.reportPaths=blood-lint-report.json
```

For several packages, list several reports, separated by commas. Keep each report in its package's folder, because
Blood names files from there.

If a report is missing, or if Blood refused to lint, the scan fails and says why. Otherwise the project would look as
if it had no problems.

To report unused definitions too, run `blood --json lint --dead`.

### GitLab CI

```yaml
blood-lint:
  script:
    - blood --json lint > blood-lint-report.json || true
  artifacts:
    paths: [blood-lint-report.json]

sonar:
  needs: [blood-lint]
  script:
    - sonar-scanner
```

## Rules

There are two built-in quality profiles:

- **Blood way**, the default, has the rules that Blood calls warnings, plus code that does not compile. These are what
  makes `blood lint` fail.
- **Blood way with advice** adds the rules that Blood calls advice.

A warning from a rule that is newer than the plugin still shows, as an external issue. Advice from such a rule does not,
because no quality profile could turn it off.

## Limits

- There is no duplication, complexity, coverage or syntax highlighting for Blood.
- Blood reports some findings by definition name, without a line. The plugin looks the name up in the analyzed files. It
  skips the finding if it can't find the definition there.
- Tests in Blood often sit next to the code. To count `*_tests.blood` files as tests, set `sonar.tests`,
  `sonar.test.inclusions` and `sonar.exclusions`.

## Build

```sh
mvn verify
```

The jar is written to `target/`. To release, push a tag such as `v0.1.0`.

## New Blood releases

Every Monday, a workflow tests the plugin with the latest Blood release. It opens an issue when a lint rule was added,
removed or changed, or when the plugin can't read that release's reports. To bring the plugin up to date, change
`rules.json` and release a new version.

To run the same check by hand, with that release's `compiler/lint/types.blood` from the Blood repository:

```sh
python3 scripts/check_blood_release.py path/to/blood path/to/types.blood && mvn verify
```
