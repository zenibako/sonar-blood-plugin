package io.github.zenibako.sonar.blood;

import org.sonar.api.server.profile.BuiltInQualityProfilesDefinition;

/**
 * Two built-in profiles. The default one agrees with {@code blood lint}, which fails on warnings and
 * passes on advice; the other one turns on the advice too.
 */
public final class BloodProfiles implements BuiltInQualityProfilesDefinition {

  static final String DEFAULT = "Blood way";
  static final String WITH_ADVICE = "Blood way with advice";

  @Override
  public void define(Context context) {
    define(context, DEFAULT, false);
    define(context, WITH_ADVICE, true);
  }

  private static void define(Context context, String name, boolean advice) {
    NewBuiltInQualityProfile profile = context.createBuiltInQualityProfile(name, BloodLanguage.KEY);
    profile.setDefault(!advice);
    for (RuleInfo info : RuleInfo.all()) {
      if (advice || !info.isAdvice()) {
        profile.activateRule(BloodRules.REPOSITORY, info.key());
      }
    }
    profile.done();
  }
}
