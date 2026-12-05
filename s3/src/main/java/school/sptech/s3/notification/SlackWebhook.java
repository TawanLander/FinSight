package school.sptech.s3.notification;

import java.util.regex.Pattern;

public final class SlackWebhook {
    private static final int MAX_LENGTH = 300;
    private static final Pattern VALID =
            Pattern.compile("^https://hooks\\.slack\\.com/services/[A-Za-z0-9_-]+(/[A-Za-z0-9_-]+)+$");

    private SlackWebhook() {}

    public static boolean isValid(String url) {
        return url != null && url.length() <= MAX_LENGTH && VALID.matcher(url).matches();
    }

    public static String mask(String url) {
        if (!isValid(url)) {
            return "";
        }
        return "hooks.slack.com/services/…" + url.substring(url.length() - 4);
    }
}
