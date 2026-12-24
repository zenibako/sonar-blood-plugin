package io.github.zenibako.sonar.blood;

import org.sonar.api.Plugin;
import org.sonar.api.config.PropertyDefinition;

/** Entry point that SonarQube loads. */
public final class BloodPlugin implements Plugin {

  static final String CATEGORY = "Blood";

  @Override
  public void define(Context context) {
    context.addExtensions(
        BloodLanguage.class,
        BloodRules.class,
        BloodProfiles.class,
        LinesSensor.class,
        LintReportSensor.class,
        PropertyDefinition.builder(BloodLanguage.SUFFIXES_KEY)
            .name("File suffixes")
            .description("Suffixes of the files to analyze as Blood.")
            .category(CATEGORY)
            .defaultValue(BloodLanguage.DEFAULT_SUFFIX)
            .multiValues(true)
            .onConfigScopes(PropertyDefinition.ConfigScope.PROJECT)
            .build(),
        PropertyDefinition.builder(LintReportSensor.REPORTS_KEY)
            .name("Lint reports")
            .description("Files holding the output of <code>blood --json lint</code>, "
                + "relative to the project's base directory.")
            .category(CATEGORY)
            .multiValues(true)
            .onConfigScopes(PropertyDefinition.ConfigScope.PROJECT)
            .build());
  }
}
