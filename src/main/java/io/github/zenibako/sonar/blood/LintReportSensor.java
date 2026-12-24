package io.github.zenibako.sonar.blood;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.sonar.api.batch.fs.FileSystem;
import org.sonar.api.batch.fs.InputFile;
import org.sonar.api.batch.rule.Severity;
import org.sonar.api.batch.sensor.Sensor;
import org.sonar.api.batch.sensor.SensorContext;
import org.sonar.api.batch.sensor.SensorDescriptor;
import org.sonar.api.batch.sensor.issue.NewExternalIssue;
import org.sonar.api.batch.sensor.issue.NewIssue;
import org.sonar.api.batch.sensor.issue.NewIssueLocation;
import org.sonar.api.issue.impact.SoftwareQuality;
import org.sonar.api.rules.RuleType;

/** Raises an issue for each finding in the reports of {@code blood --json lint}. */
public final class LintReportSensor implements Sensor {

  static final String REPORTS_KEY = "sonar.blood.lint.reportPaths";

  private static final Logger LOG = LoggerFactory.getLogger(LintReportSensor.class);

  private final Set<String> knownRules = RuleInfo.all().stream().map(RuleInfo::key).collect(Collectors.toSet());

  @Override
  public void describe(SensorDescriptor descriptor) {
    descriptor.name("Blood lint report").onlyWhenConfiguration(config -> config.hasKey(REPORTS_KEY));
  }

  @Override
  public void execute(SensorContext context) {
    Definitions definitions = new Definitions(context.fileSystem());
    for (String name : context.config().getStringArray(REPORTS_KEY)) {
      Path report = context.fileSystem().baseDir().toPath().resolve(name.strip());
      List<LintReport.Finding> findings = read(report);
      int raised = 0;
      for (LintReport.Finding finding : findings) {
        if (raise(context, definitions, report, finding)) {
          raised++;
        }
      }
      LOG.info(
          "{}: {} findings, {} raised as issues (the rest are for rules that are off, advice from unknown rules, or files not analyzed)",
          name, findings.size(), raised);
    }
  }

  /** A report that cannot be used stops the scan: skipping it would look like code with no findings. */
  private static List<LintReport.Finding> read(Path report) {
    try {
      return LintReport.parse(Files.readString(report, StandardCharsets.UTF_8));
    } catch (IOException e) {
      throw new IllegalStateException("Cannot read the Blood lint report " + report, e);
    } catch (LintReport.UnusableReportException e) {
      throw new IllegalStateException("Cannot use the Blood lint report " + report + ": " + e.getMessage(), e);
    }
  }

  private boolean raise(
      SensorContext context, Definitions definitions, Path report, LintReport.Finding finding) {
    InputFile file = find(context.fileSystem(), report, finding.file());
    int line = finding.line();
    Definitions.Place place = finding.file() == null ? definitions.find(finding.definition()) : null;
    if (place != null) {
      file = place.file();
      line = place.line();
    }
    // Code that does not compile matters wherever it is; other findings only in the analyzed files.
    if (file == null && !RuleInfo.COMPILE_ERROR.equals(finding.rule())) {
      LOG.debug("Skipped a finding outside this analysis: {}", finding.message());
      return false;
    }
    if (!knownRules.contains(finding.rule())) {
      // No profile can turn an unknown rule off, so its advice must not reach the quality gate.
      return !finding.advice() && raiseUnknown(context, file, line, finding);
    }
    if (context.activeRules().find(BloodRules.key(finding.rule())) == null) {
      return false;
    }
    NewIssue issue = context.newIssue().forRule(BloodRules.key(finding.rule()));
    issue.at(place(issue.newLocation(), context, file, line, finding)).save();
    return true;
  }

  /** A rule that is newer than this plugin goes in as an external issue, since it is not on the Rules page. */
  private static boolean raiseUnknown(
      SensorContext context, InputFile file, int line, LintReport.Finding finding) {
    NewExternalIssue issue = context.newExternalIssue()
        .engineId(BloodLanguage.KEY)
        .ruleId(finding.rule())
        .type(RuleType.CODE_SMELL)
        .severity(Severity.MINOR)
        .addImpact(SoftwareQuality.MAINTAINABILITY, org.sonar.api.issue.impact.Severity.LOW);
    issue.at(place(issue.newLocation(), context, file, line, finding)).save();
    return true;
  }

  private static NewIssueLocation place(
      NewIssueLocation location, SensorContext context, InputFile file, int line, LintReport.Finding finding) {
    if (file == null) {
      String prefix = finding.file() == null ? "" : finding.file() + ":" + finding.line() + ": ";
      return location.on(context.project()).message(prefix + finding.message());
    }
    location.on(file).message(finding.message());
    if (line >= 1 && line <= file.lines()) {
      location.at(file.selectLine(line));
    }
    return location;
  }

  /** Blood names files from the package's root, so the report is expected there; else try the base directory. */
  private static InputFile find(FileSystem fs, Path report, String name) {
    if (name == null) {
      return null;
    }
    InputFile beside = fs.inputFile(fs.predicates().is(report.resolveSibling(name).normalize().toFile()));
    return beside != null ? beside : fs.inputFile(fs.predicates().is(fs.baseDir().toPath().resolve(name).normalize().toFile()));
  }
}
