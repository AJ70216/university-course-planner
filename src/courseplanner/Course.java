package courseplanner;

import java.util.Locale;

/** Stable course identity. Two courses may have the same title. */
public final class Course {
    private final String code;
    private final String title;

    public Course(String code, String title) {
        this.code = normalize(code);
        if (title == null || title.isBlank() || title.matches("(?s).*[\\t\\r\\n].*")) {
            throw new IllegalArgumentException("Enter a nonblank title without tabs or line breaks.");
        }
        this.title = title.strip();
    }

    static String normalize(String input) {
        if (input == null || !input.strip().matches("[A-Za-z0-9][A-Za-z0-9-]{0,19}")) {
            throw new IllegalArgumentException("Use 1-20 letters, digits or hyphens. Start with a letter or digit.");
        }
        return input.strip().toUpperCase(Locale.ROOT);
    }

    public String getCode() { return code; }
    public String getTitle() { return title; }

    @Override
    public String toString() { return code + " (" + title + ")"; }
}
