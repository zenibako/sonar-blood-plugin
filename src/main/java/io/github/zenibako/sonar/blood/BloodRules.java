package io.github.zenibako.sonar.blood;

import org.sonar.api.issue.impact.Severity;
import org.sonar.api.issue.impact.SoftwareQuality;
import org.sonar.api.rule.RuleKey;
import org.sonar.api.rules.CleanCodeAttribute;
import org.sonar.api.rules.RuleType;
import org.sonar.api.server.rule.RulesDefinition;

/** Lists the compiler's rules on SonarQube's Rules page. */
public final class BloodRules implements RulesDefinition {

  static final String REPOSITORY = "blood";

  static RuleKey key(String rule) {
    return RuleKey.of(REPOSITORY, rule);
  }

  @Override
  public void define(Context context) {
    NewRepository repository = context.createRepository(REPOSITORY, BloodLanguage.KEY).setName("Blood");
    for (RuleInfo info : RuleInfo.all()) {
      boolean bug = "BUG".equals(info.type());
      repository.createRule(info.key())
          .setName(info.name())
          .setHtmlDescription("<p>" + info.description() + "</p><h2>How to fix it</h2><p>" + info.fix() + "</p>")
          .setType(bug ? RuleType.BUG : RuleType.CODE_SMELL)
          .setSeverity(switch (info.severity()) {
            case "error" -> org.sonar.api.rule.Severity.BLOCKER;
            case "warning" -> org.sonar.api.rule.Severity.MAJOR;
            default -> org.sonar.api.rule.Severity.MINOR;
          })
          .setCleanCodeAttribute(bug ? CleanCodeAttribute.LOGICAL : CleanCodeAttribute.CONVENTIONAL)
          .addDefaultImpact(
              bug ? SoftwareQuality.RELIABILITY : SoftwareQuality.MAINTAINABILITY,
              switch (info.severity()) {
                case "error" -> Severity.HIGH;
                case "warning" -> Severity.MEDIUM;
                default -> Severity.LOW;
              });
    }
    repository.done();
  }
}
