package io.github.zenibako.sonar.blood;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.sonar.api.batch.fs.internal.TestInputFileBuilder;
import org.sonar.api.batch.rule.internal.ActiveRulesBuilder;
import org.sonar.api.batch.rule.internal.NewActiveRule;
import org.sonar.api.batch.sensor.internal.SensorContextTester;
import org.sonar.api.batch.sensor.issue.Issue;
import org.sonar.api.measures.CoreMetrics;

/** Runs the sensors over the reports in src/test/resources, which Blood 0.0.22 wrote. */
class SensorsTest {

  private static final Path RESOURCES = Path.of("src/test/resources").toAbsolutePath();

  @TempDir
  Path temp;

  private SensorContextTester context;

  @BeforeEach
  void setUp() {
    context = SensorContextTester.create(RESOURCES);
  }

  @Test
  void countsLinesOfCodeAndComments() {
    addFile("clean/pkg/main.blood");
    new LinesSensor().execute(context);
    String key = "project:clean/pkg/main.blood";
    assertThat(context.measure(key, CoreMetrics.NCLOC).value()).isEqualTo(13);
    assertThat(context.measure(key, CoreMetrics.COMMENT_LINES).value()).isEqualTo(2);
  }

  @Test
  void raisesFindingsOfActiveRulesOnTheirLines() {
    addFile("clean/pkg/main.blood");
    activate("unused_local", "dead_code", "bool_param_flag");
    scan("clean/pkg/lint.json");
    assertThat(context.allIssues())
        .extracting(issue -> issue.ruleKey().rule() + ":" + issue.primaryLocation().textRange().start().line())
        .containsExactlyInAnyOrder("unused_local:7", "dead_code:12", "bool_param_flag:14");
    assertThat(context.allExternalIssues()).isEmpty();
  }

  @Test
  void raisesCompileErrors() {
    addFile("broken/main.blood");
    activate(RuleInfo.COMPILE_ERROR);
    scan("broken/lint.json");
    Issue issue = context.allIssues().iterator().next();
    assertThat(context.allIssues()).hasSize(1);
    assertThat(issue.primaryLocation().message()).contains("type_mismatch").doesNotContain("main.blood:");
    assertThat(issue.primaryLocation().textRange().start().line()).isEqualTo(12);
  }

  @Test
  void raisesACompileErrorOnTheProjectWhenItsFileIsNotAnalyzed() {
    activate(RuleInfo.COMPILE_ERROR);
    scan("broken/lint.json");
    Issue issue = context.allIssues().iterator().next();
    assertThat(issue.primaryLocation().inputComponent()).isEqualTo(context.project());
    assertThat(issue.primaryLocation().message()).startsWith("main.blood:12: ");
  }

  @Test
  void findsFilesFromTheBaseDirectoryWhenTheReportIsElsewhere() throws IOException {
    addFile("clean/pkg/main.blood");
    activate("unused_local");
    scan(write("""
        {"findings": [
          {"rule": "unused_local", "message": "m", "span": {"file": "clean/pkg/main.blood", "line": 7}},
          {"rule": "unused_local", "message": "m", "span": {"file": "not/analyzed.blood", "line": 1}}]}"""));
    assertThat(context.allIssues()).hasSize(1);
  }

  @Test
  void findsDefinitionsByName() {
    context.fileSystem().add(TestInputFileBuilder.create("project", "a.blood").setLanguage(BloodLanguage.KEY).setContents("""
        namespace demo.inner

        @derive(Copy) pub struct Pt { x: u64 }
        @inline
        priv fn Pt.zero() -> Pt { Pt { x: 0 } }
        test "says \\"hi\\"" { assert true }
        // fn commented() {}
        pub fn demo.inner.full() {}
        """).build());
    Definitions definitions = new Definitions(context.fileSystem());
    assertThat(definitions.find("demo.inner.Pt").line()).isEqualTo(3);
    assertThat(definitions.find("demo.inner.Pt.zero").line()).isEqualTo(5);
    assertThat(definitions.find("demo.inner.says \"hi\"").line()).isEqualTo(6);
    assertThat(definitions.find("demo.inner.full").line()).isEqualTo(8);
    assertThat(definitions.find("demo.inner.commented")).isNull();
    assertThat(definitions.find(null)).isNull();
  }

  @Test
  void keepsWarningsButNotAdviceOfRulesItDoesNotKnow() throws IOException {
    addFile("clean/pkg/main.blood");
    scan(write("""
        {"findings": [
          {"rule": "from_the_future", "message": "m", "span": {"file": "clean/pkg/main.blood", "line": 7}},
          {"rule": "future_advice", "severity": "advice", "message": "m", "span": {"file": "clean/pkg/main.blood", "line": 7}},
          {"rule": "from_the_future", "message": "m", "span": null}]}"""));
    assertThat(context.allIssues()).isEmpty();
    assertThat(context.allExternalIssues()).singleElement()
        .satisfies(issue -> assertThat(issue.ruleId()).isEqualTo("from_the_future"));
  }

  @Test
  void stopsOnAMissingOrUnusableReport() throws IOException {
    assertThatThrownBy(() -> scan("missing.json"))
        .isInstanceOf(IllegalStateException.class).hasMessageContaining("missing.json");
    String refused = write("{\"ok\":false,\"error\":\"no_project\"}");
    assertThatThrownBy(() -> scan(refused))
        .isInstanceOf(IllegalStateException.class).hasMessageContaining("no_project");
  }

  private void addFile(String path) {
    try {
      context.fileSystem().add(TestInputFileBuilder.create("project", RESOURCES.toFile(), RESOURCES.resolve(path).toFile())
          .setLanguage(BloodLanguage.KEY)
          .setContents(Files.readString(RESOURCES.resolve(path)))
          .build());
    } catch (IOException e) {
      throw new AssertionError(e);
    }
  }

  private void activate(String... rules) {
    ActiveRulesBuilder active = new ActiveRulesBuilder();
    for (String rule : List.of(rules)) {
      active.addRule(new NewActiveRule.Builder().setRuleKey(BloodRules.key(rule)).build());
    }
    context.setActiveRules(active.build());
  }

  private String write(String report) throws IOException {
    return Files.writeString(temp.resolve("lint.json"), report).toString();
  }

  private void scan(String report) {
    context.settings().setProperty(LintReportSensor.REPORTS_KEY, report);
    new LintReportSensor().execute(context);
  }
}
