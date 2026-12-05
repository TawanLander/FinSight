package school.sptech.s3.notification.model;

import school.sptech.s3.notification.SlackWebhook;
import school.sptech.s3.notification.enums.NotificationEvent;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

public class NotificationPreferences {
    private final boolean notificationsEnabled;
    private final boolean slackEnabled;
    private final Set<NotificationEvent> events;
    private final String slackWebhookUrl;

    public NotificationPreferences(boolean notificationsEnabled, boolean slackEnabled,
                                   Collection<NotificationEvent> events, String slackWebhookUrl) {
        this.notificationsEnabled = notificationsEnabled;
        this.slackEnabled = slackEnabled;
        this.events = (events == null || events.isEmpty())
                ? EnumSet.noneOf(NotificationEvent.class)
                : EnumSet.copyOf(events);
        this.slackWebhookUrl = slackWebhookUrl == null ? "" : slackWebhookUrl.trim();
    }

    public static NotificationPreferences defaults() {
        return new NotificationPreferences(true, true, EnumSet.allOf(NotificationEvent.class), "");
    }

    public boolean allows(NotificationEvent event) {
        return notificationsEnabled && events.contains(event);
    }

    public boolean hasSlackWebhook() {
        return SlackWebhook.isValid(slackWebhookUrl);
    }

    public boolean isNotificationsEnabled() { return notificationsEnabled; }
    public boolean isSlackEnabled() { return slackEnabled; }
    public Set<NotificationEvent> getEvents() { return Collections.unmodifiableSet(events); }
    public String getSlackWebhookUrl() { return slackWebhookUrl; }
}
