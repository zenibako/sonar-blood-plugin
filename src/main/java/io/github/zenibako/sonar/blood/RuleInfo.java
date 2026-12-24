package io.github.zenibako.sonar.blood;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * One row of {@code rules.json}. The severity is Blood's own word for it: {@code error} for code
 * that does not compile, {@code warning} for what fails {@code blood lint}, {@code advice} for what
 * does not.
 */
record RuleInfo(String key, String name, String type, String severity, String description, String fix) {

  static final String COMPILE_ERROR = "compile_error";
  static final String DEAD_CODE = "dead_code";

  static List<RuleInfo> all() {
    try (InputStream in = RuleInfo.class.getResourceAsStream("rules.json")) {
      return new Gson().fromJson(
          new InputStreamReader(in, StandardCharsets.UTF_8), new TypeToken<List<RuleInfo>>() {});
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  boolean isAdvice() {
    return "advice".equals(severity);
  }
}
