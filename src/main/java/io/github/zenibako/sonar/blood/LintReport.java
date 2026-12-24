package io.github.zenibako.sonar.blood;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The output of {@code blood --json lint}. It has one of three shapes: lint findings; the compiler's
 * diagnostics, when the code does not compile and so was not linted; or a refusal to run at all.
 */
final class LintReport {

  /**
   * A finding. {@code file} is null, and {@code line} is 0, when Blood gave no place for it. It may
   * still name the {@code definition}, which is otherwise null. {@code advice} is what does not fail
   * {@code blood lint}.
   */
  record Finding(String rule, String message, String file, int line, String definition, boolean advice) {}

  /** The report holds no result to import. */
  static final class UnusableReportException extends RuntimeException {
    UnusableReportException(String message) {
      super(message);
    }
  }

  private static final Pattern PLACE = Pattern.compile("(?m)^\\s*--> (.+):(\\d+):(\\d+)\\s*$");

  private LintReport() {}

  static List<Finding> parse(String text) {
    JsonObject report;
    try {
      report = new Gson().fromJson(text, JsonObject.class);
    } catch (JsonParseException e) {
      throw new UnusableReportException("it is not a JSON object");
    }
    if (report == null) {
      throw new UnusableReportException("it is empty");
    }
    List<Finding> findings = new ArrayList<>();
    if (report.has("findings")) {
      for (JsonElement item : report.getAsJsonArray("findings")) {
        findings.add(lintFinding(item.getAsJsonObject()));
      }
      addDeadCode(report, findings);
    } else if (report.has("diagnostics")) {
      for (JsonElement item : report.getAsJsonArray("diagnostics")) {
        findings.add(compileError(item.getAsString()));
      }
      if (findings.isEmpty()) {
        // `blood --json check` on clean code looks like this, and would hide every lint finding.
        throw new UnusableReportException("it comes from another command than `blood --json lint`");
      }
    } else {
      String reason = string(report, "message");
      if (reason == null) {
        reason = string(report, "error");
      }
      throw new UnusableReportException(
          reason == null ? "it does not come from `blood --json lint`" : "Blood could not lint: " + reason);
    }
    return findings;
  }

  private static Finding lintFinding(JsonObject item) {
    String message = string(item, "message");
    String suggestion = string(item, "suggestion");
    if (suggestion != null) {
      message += " (" + suggestion + ")";
    }
    boolean advice = "advice".equals(string(item, "severity"));
    JsonElement span = item.get("span");
    if (span == null || !span.isJsonObject()) {
      return new Finding(string(item, "rule"), message, null, 0, string(item, "def_name"), advice);
    }
    JsonObject place = span.getAsJsonObject();
    return new Finding(
        string(item, "rule"), message, string(place, "file"), place.get("line").getAsInt(), null, advice);
  }

  private static void addDeadCode(JsonObject report, List<Finding> findings) {
    JsonElement dead = report.get("dead");
    if (dead == null || !dead.isJsonObject()) {
      return;
    }
    for (JsonElement item : dead.getAsJsonObject().getAsJsonArray("dead")) {
      JsonObject definition = item.getAsJsonObject();
      findings.add(new Finding(
          RuleInfo.DEAD_CODE,
          "nothing reaches `" + string(definition, "name") + "`",
          string(definition, "file"),
          definition.get("line").getAsInt(),
          null,
          false));
    }
  }

  /**
   * Compiler diagnostics come rendered as text: {@code [check] rejected type_mismatch: ... at
   * main.blood:12:8}, then a {@code --> main.blood:12:8} line and the source.
   */
  private static Finding compileError(String rendered) {
    String message = rendered.lines().findFirst().orElse("").strip();
    Matcher place = PLACE.matcher(rendered);
    if (!place.find()) {
      return new Finding(RuleInfo.COMPILE_ERROR, message, null, 0, null, false);
    }
    String file = place.group(1);
    int at = message.lastIndexOf(" at " + file + ":");
    if (at > 0) {
      message = message.substring(0, at);
    }
    return new Finding(RuleInfo.COMPILE_ERROR, message, file, Integer.parseInt(place.group(2)), null, false);
  }

  private static String string(JsonObject object, String key) {
    JsonElement value = object.get(key);
    return value == null || value.isJsonNull() ? null : value.getAsString();
  }
}
