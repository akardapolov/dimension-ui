package ru.dimension.ui.helper;

import java.util.regex.Pattern;
import lombok.extern.log4j.Log4j2;

@Log4j2
public final class FileNameSanitizer {

  private static final Pattern INVALID_CHARS = Pattern.compile("[\\\\/:*?\"<>|{}]");

  private static final int MAX_FILENAME_LENGTH = 200;

  private FileNameSanitizer() {}

  public static String sanitize(String fileName) {
    if (fileName == null || fileName.isBlank()) {
      return "unnamed";
    }

    String sanitized = fileName.trim();

    // {key="value",key2="value2"} -> _key_value_key2_value2
    sanitized = sanitized
        .replace("{", "_")
        .replace("}", "")
        .replace("=\"", "_")
        .replace("\",", "_")
        .replace("\"", "")
        .replace("\\", "_")
        .replace(";", "_")
        .replace("=", "_");

    sanitized = INVALID_CHARS.matcher(sanitized).replaceAll("_");

    sanitized = sanitized.replaceAll("_+", "_");

    sanitized = sanitized.replaceAll("^_+|_+$", "");

    sanitized = sanitized.toLowerCase().replace(" ", "_");

    if (sanitized.length() > MAX_FILENAME_LENGTH) {
      String hash = String.format("%08x", fileName.hashCode());
      int prefixLen = MAX_FILENAME_LENGTH - hash.length() - 1;
      sanitized = sanitized.substring(0, prefixLen) + "_" + hash;
    }

    if (sanitized.isBlank()) {
      sanitized = "metric_" + String.format("%08x", fileName.hashCode());
    }

    return sanitized;
  }

  public static String sanitizePath(String filePath) {
    if (filePath == null || filePath.isBlank()) {
      return filePath;
    }

    int lastSeparator = Math.max(filePath.lastIndexOf('/'), filePath.lastIndexOf('\\'));
    int lastDot = filePath.lastIndexOf('.');

    if (lastSeparator < 0) {
      if (lastDot > 0) {
        String name = filePath.substring(0, lastDot);
        String ext = filePath.substring(lastDot);
        return sanitize(name) + ext;
      }
      return sanitize(filePath);
    }

    String dir = filePath.substring(0, lastSeparator + 1);
    String fileNameWithExt = filePath.substring(lastSeparator + 1);

    if (lastDot > lastSeparator) {
      String name = fileNameWithExt.substring(0, fileNameWithExt.lastIndexOf('.'));
      String ext = fileNameWithExt.substring(fileNameWithExt.lastIndexOf('.'));
      return dir + sanitize(name) + ext;
    }

    return dir + sanitize(fileNameWithExt);
  }
}