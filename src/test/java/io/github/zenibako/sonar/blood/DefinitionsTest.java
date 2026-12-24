package io.github.zenibako.sonar.blood;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.sonar.api.Plugin;
import org.sonar.api.SonarEdition;
import org.sonar.api.SonarQubeSide;
import org.sonar.api.config.internal.MapSettings;
import org.sonar.api.internal.SonarRuntimeImpl;
import org.sonar.api.server.profile.BuiltInQualityProfilesDefinition;
import org.sonar.api.server.rule.RulesDefinition;
import org.sonar.api.utils.Version;

class DefinitionsTest {

  @Test
  void registersItsExtensions() {
    Plugin.Context context = new Plugin.Context(
        SonarRuntimeImpl.forSonarQube(Version.create(10, 14), SonarQubeSide.SERVER, SonarEdition.COMMUNITY));
    new BloodPlugin().define(context);
    assertThat(context.getExtensions()).hasSize(7);
  }

  @Test
  void usesTheDefaultSuffixUnlessOneIsSet() {
    MapSettings settings = new MapSettings();
    BloodLanguage language = new BloodLanguage(settings.asConfig());
    assertThat(language.getFileSuffixes()).containsExactly(".blood");
    settings.setProperty(BloodLanguage.SUFFIXES_KEY, ".bl,.blood");
    assertThat(language.getFileSuffixes()).containsExactly(".bl", ".blood");
  }

  @Test
  void everyRuleIsDefinedAndInTheAdviceProfile() {
    RulesDefinition.Context rules = new RulesDefinition.Context();
    new BloodRules().define(rules);
    int count = RuleInfo.all().size();
    assertThat(rules.repository(BloodRules.REPOSITORY).rules()).hasSize(count);

    BuiltInQualityProfilesDefinition.Context profiles = new BuiltInQualityProfilesDefinition.Context();
    new BloodProfiles().define(profiles);
    var normal = profiles.profile(BloodLanguage.KEY, BloodProfiles.DEFAULT);
    var advice = profiles.profile(BloodLanguage.KEY, BloodProfiles.WITH_ADVICE);
    assertThat(normal.isDefault()).isTrue();
    assertThat(normal.rule(BloodRules.key("unused_local"))).isNotNull();
    assertThat(normal.rule(BloodRules.key("bool_param_flag"))).isNull();
    assertThat(advice.isDefault()).isFalse();
    assertThat(advice.rules()).hasSize(count);
  }
}
