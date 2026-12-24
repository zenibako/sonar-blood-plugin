package io.github.zenibako.sonar.blood;

import java.util.Arrays;
import org.sonar.api.config.Configuration;
import org.sonar.api.resources.AbstractLanguage;

/** Tells SonarQube which files are Blood. */
public final class BloodLanguage extends AbstractLanguage {

  static final String KEY = "blood";
  static final String SUFFIXES_KEY = "sonar.blood.file.suffixes";
  static final String DEFAULT_SUFFIX = ".blood";

  private final Configuration config;

  public BloodLanguage(Configuration config) {
    super(KEY, "Blood");
    this.config = config;
  }

  @Override
  public String[] getFileSuffixes() {
    String[] suffixes = Arrays.stream(config.getStringArray(SUFFIXES_KEY))
        .filter(suffix -> !suffix.isBlank())
        .toArray(String[]::new);
    return suffixes.length == 0 ? new String[] {DEFAULT_SUFFIX} : suffixes;
  }

  // AbstractLanguage compares by key alone; the configuration is not part of a language's identity.
  @Override
  public boolean equals(Object other) {
    return super.equals(other);
  }

  @Override
  public int hashCode() {
    return super.hashCode();
  }
}
