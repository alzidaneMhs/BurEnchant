package io.github.azenenen.burenchant.core;

import java.util.Objects;

/**
 * A problem found while reading a configuration file.
 *
 * @param path the YAML path of the offending value, or an empty string when the whole file is affected
 */
public record ConfigIssue(Severity severity, String file, String path, String reason) {

    public enum Severity {
        /** The value was ignored or replaced; the file is still usable. */
        WARNING,
        /** The file cannot be used. */
        ERROR
    }

    public ConfigIssue {
        Objects.requireNonNull(severity, "severity");
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(reason, "reason");
    }

    public static ConfigIssue warning(String file, String path, String reason) {
        return new ConfigIssue(Severity.WARNING, file, path, reason);
    }

    public static ConfigIssue error(String file, String path, String reason) {
        return new ConfigIssue(Severity.ERROR, file, path, reason);
    }

    public boolean isError() {
        return severity == Severity.ERROR;
    }

    public String location() {
        return path.isEmpty() ? file : file + " -> " + path;
    }

    @Override
    public String toString() {
        return location() + ": " + reason;
    }
}
