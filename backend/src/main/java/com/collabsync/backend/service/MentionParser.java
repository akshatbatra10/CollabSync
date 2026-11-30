package com.collabsync.backend.service;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Extracts {@code @username} mentions from comment text. */
public final class MentionParser {

    // Not preceded by a word character, so "mail@example.com" is not a mention.
    private static final Pattern MENTION = Pattern.compile("(?<![\\w@])@([A-Za-z0-9_.-]{3,50})");

    private MentionParser() {
    }

    /** Lower-cased, de-duplicated usernames in order of first appearance. */
    public static Set<String> usernames(String text) {
        Set<String> result = new LinkedHashSet<>();
        if (text == null) {
            return result;
        }
        Matcher matcher = MENTION.matcher(text);
        while (matcher.find()) {
            String name = matcher.group(1).replaceAll("[.\\-]+$", "");
            if (name.length() >= 3) {
                result.add(name.toLowerCase(Locale.ROOT));
            }
        }
        return result;
    }
}
