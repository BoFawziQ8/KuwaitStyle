package org.schabi.newpipe.extractor.stream;

import java.io.Serializable;
import java.util.Objects;

/** Java 8 form of the upstream record (minSdk 16 cannot use D8 record desugaring). */
public final class Description implements Serializable {
    private static final long serialVersionUID = 1L;

    public static final Description EMPTY_DESCRIPTION = new Description("", Type.PLAIN_TEXT);

    public enum Type {
        HTML, MARKDOWN, PLAIN_TEXT
    }

    private final String content;
    private final Type type;

    public Description(final String content, final Type type) {
        this.content = content;
        this.type = type;
    }

    public static Description of(final String content, final Type type) {
        if (content == null || content.isEmpty()) {
            return EMPTY_DESCRIPTION;
        }
        return new Description(content, type);
    }

    public String content() {
        return content;
    }

    public Type type() {
        return type;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (!(o instanceof Description)) return false;
        final Description other = (Description) o;
        return Objects.equals(content, other.content) && Objects.equals(type, other.type);
    }

    @Override
    public int hashCode() {
        return Objects.hash(content, type);
    }

    @Override
    public String toString() {
        return "Description[content=" + content + ", type=" + type + "]";
    }
}
