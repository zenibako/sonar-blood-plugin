package io.github.zenibako.sonar.blood;

import java.io.IOException;
import java.io.UncheckedIOException;
import org.sonar.api.batch.fs.FileSystem;
import org.sonar.api.batch.fs.InputFile;
import org.sonar.api.batch.sensor.Sensor;
import org.sonar.api.batch.sensor.SensorContext;
import org.sonar.api.batch.sensor.SensorDescriptor;
import org.sonar.api.measures.CoreMetrics;

/** Counts the lines of code and comments, which is what makes Blood show in a project's languages. */
public final class LinesSensor implements Sensor {

  @Override
  public void describe(SensorDescriptor descriptor) {
    descriptor.name("Blood lines").onlyOnLanguage(BloodLanguage.KEY);
  }

  @Override
  public void execute(SensorContext context) {
    FileSystem fs = context.fileSystem();
    for (InputFile file : fs.inputFiles(fs.predicates().hasLanguage(BloodLanguage.KEY))) {
      int code = 0;
      int comments = 0;
      for (String line : contents(file).lines().toList()) {
        // Blood has no block comments, so a line is a comment only when it starts with one.
        if (line.stripLeading().startsWith("//")) {
          comments++;
        } else if (!line.isBlank()) {
          code++;
        }
      }
      context.<Integer>newMeasure().on(file).forMetric(CoreMetrics.NCLOC).withValue(code).save();
      context.<Integer>newMeasure().on(file).forMetric(CoreMetrics.COMMENT_LINES).withValue(comments).save();
    }
  }

  private static String contents(InputFile file) {
    try {
      return file.contents();
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot read " + file, e);
    }
  }
}
