package com.shanbase.adminutilz.core;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Markdown {
    private static final Pattern ESCAPED_TAG = Pattern.compile("<\\/?[a-zA-Z_][a-zA-Z0-9_]*(?::[^>]*)?>|</?[a-zA-Z_][a-zA-Z0-9_]*>");
    private static final Pattern BOLD = Pattern.compile("\\*\\*([^*]+)\\*\\*");
    private static final Pattern UNDERLINE = Pattern.compile("__([^_]+)__");
    private static final Pattern STRIKE = Pattern.compile("~~([^~]+)~~");
    private static final Pattern ITALIC = Pattern.compile("(?<![\\w*])\\*([^*\\n]+)\\*(?![\\w*])");
    private static final Pattern CODE = Pattern.compile("`([^`\\n]+)`");
    private static final Pattern LINK = Pattern.compile("\\[([^\\]\\n]+)\\]\\(([^)\\s]+)\\)");

    private Markdown() {
    }

    public static String toMiniMessage(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder(input.length() + 32);
        int i = 0;
        int n = input.length();
        while (i < n) {
            char c = input.charAt(i);
            if (c == '<') {
                Matcher m = ESCAPED_TAG.matcher(input).region(i, n);
                if (m.lookingAt()) {
                    out.append(m.group());
                    i = m.end();
                    continue;
                }
                out.append("\\<");
                i++;
                continue;
            }
            out.append(c);
            i++;
        }
        String s = out.toString();
        s = LINK.matcher(s).replaceAll(m -> "<click:open_url:'" + escapeTag(m.group(2)) + "'><u>"
                + m.group(1) + "</u></click>");
        s = BOLD.matcher(s).replaceAll("<bold>$1</bold>");
        s = UNDERLINE.matcher(s).replaceAll("<underlined>$1</underlined>");
        s = STRIKE.matcher(s).replaceAll("<strikethrough>$1</strikethrough>");
        s = ITALIC.matcher(s).replaceAll("<italic>$1</italic>");
        s = CODE.matcher(s).replaceAll("<gray>$1</gray>");
        return s;
    }

    private static String escapeTag(String url) {
        return url.replace("'", "");
    }
}
