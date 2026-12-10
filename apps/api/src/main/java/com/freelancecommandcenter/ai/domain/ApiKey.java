package com.freelancecommandcenter.ai.domain;

import com.freelancecommandcenter.shared.error.DomainException;
import com.freelancecommandcenter.shared.error.ErrorKind;
import java.util.regex.Pattern;

/** A user's Anthropic API key. Its text never appears in logs: {@link #toString} shows only the hint. */
public record ApiKey(String value) {

    private static final Pattern FORMAT = Pattern.compile("sk-ant-[A-Za-z0-9_-]{16,250}");

    public ApiKey {
        value = value == null ? "" : value.strip();
        if (!FORMAT.matcher(value).matches()) {
            throw new DomainException(ErrorKind.INVALID, "ai.key_invalid", "Not an Anthropic API key");
        }
    }

    /** The last characters, enough for the user to recognize the key. */
    public String hint() {
        return value.substring(value.length() - 4);
    }

    @Override
    public String toString() {
        return "ApiKey[…" + hint() + "]";
    }
}
