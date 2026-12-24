package io.github.zenibako.sonar.blood;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.sonar.api.batch.fs.FileSystem;
import org.sonar.api.batch.fs.InputFile;

/**
 * Where each definition starts. Blood reports a finding about a whole definition by name only, such
 * as {@code demo.sum}, with no file or line.
 */
final class Definitions {

  record Place(InputFile file, int line) {}

  private static final Pattern NAMESPACE = Pattern.compile("^namespace\\s+([\\w.]+)");
  private static final Pattern DEFINITION = Pattern.compile(
      "^(?:@\\w+(?:\\([^)]*\\))?\\s+)*(?:(?:pub|priv|linear|shareable|extern)\\s+)*"
          + "(?:(?:fn|struct|enum|trait|const|static|type|layer|service)\\s+([A-Za-z_][\\w.]*)"
          + "|test\\s+\"((?:[^\"\\\\]|\\\\.)*)\")");

  private final Map<String, Place> places = new HashMap<>();

  Definitions(FileSystem fs) {
    for (InputFile file : fs.inputFiles(fs.predicates().hasLanguage(BloodLanguage.KEY))) {
      add(file);
    }
  }

  /** Returns null when the name is not defined in the analyzed files. */
  Place find(String name) {
    return places.get(name);
  }

  private void add(InputFile file) {
    List<String> lines;
    try {
      lines = file.contents().lines().toList();
    } catch (IOException e) {
      throw new UncheckedIOException("Cannot read " + file, e);
    }
    String namespace = "";
    for (int i = 0; i < lines.size(); i++) {
      Matcher header = NAMESPACE.matcher(lines.get(i));
      if (header.find()) {
        namespace = header.group(1) + ".";
        continue;
      }
      Matcher definition = DEFINITION.matcher(lines.get(i));
      if (definition.find()) {
        String name = definition.group(1) != null ? definition.group(1)
            : definition.group(2).replaceAll("\\\\(.)", "$1");
        Place place = new Place(file, i + 1);
        places.putIfAbsent(namespace + name, place);
        // A definition can also be written with its full name.
        places.putIfAbsent(name, place);
      }
    }
  }
}
