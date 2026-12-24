package io.github.zenibako.sonar.blood;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.zenibako.sonar.blood.LintReport.Finding;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LintReportTest {

  @Test
  void readsAFindingWithoutAPlaceOrASuggestion() {
    List<Finding> findings = LintReport.parse("""
        {"findings": [{"rule": "unused_local", "message": "m", "def_name": "a.b", "span": null, "suggestion": null}]}""");
    assertThat(findings).containsExactly(new Finding("unused_local", "m", null, 0, "a.b", false));
  }

  @Test
  void readsCompilerDiagnosticsWithAndWithoutAPlace() {
    List<Finding> findings = LintReport.parse("""
        {"ok": false, "diagnostics": [
          "[load] rejected old_syntax: write `let` (a.blood) at dir/a.blood:5:9\\n --> dir/a.blood:5:9\\n  |\\n5 | x",
          "[lower] unsupported construct: callee_facts"]}""");
    assertThat(findings).containsExactly(
        new Finding("compile_error", "[load] rejected old_syntax: write `let` (a.blood)", "dir/a.blood", 5, null, false),
        new Finding("compile_error", "[lower] unsupported construct: callee_facts", null, 0, null, false));
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
      {"ok":false,"error":"no_project","message":"no package here"} | Blood could not lint: no package here
      {"ok":false,"error":"bad manifest"}                           | Blood could not lint: bad manifest
      {"ok":true,"diagnostics":[]}                                  | another command
      {}                                                            | does not come from
      [1]                                                           | not a JSON object
      nonsense                                                      | not a JSON object
      ``                                                            | empty
      """)
  void refusesAReportWithNoResult(String text, String reason) {
    assertThatThrownBy(() -> LintReport.parse(text))
        .isInstanceOf(LintReport.UnusableReportException.class)
        .hasMessageContaining(reason);
  }
}
