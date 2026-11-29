package school.sptech.s3.notification.model;

import school.sptech.s3.notification.enums.NotificationEvent;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/** Configuração da central de notificações de um usuário (imutável). */
public class NotificationPreferences {
    private final boolean notificationsEnabled; // gera notificações?
    private final boolean slackEnabled;         // canal Slack ativo?
    private final Set<NotificationEvent> events; // de quais eventos?

    public NotificationPreferences(boolean notificationsEnabled, boolean slackEnabled,
                                   Collection<NotificationEvent> events) {
        this.notificationsEnabled = notificationsEnabled;
        this.slackEnabled = slackEnabled;
        this.events = (events == null || events.isEmpty())
                ? EnumSet.noneOf(NotificationEvent.class)
                : EnumSet.copyOf(events);
    }

    /** Padrão para quem ainda não configurou: tudo ligado. */
    public static NotificationPreferences defaults() {
        return new NotificationPreferences(true, true, EnumSet.allOf(NotificationEvent.class));
    }

    /** O usuário quer ser notificado deste evento? */
    public boolean allows(NotificationEvent event) {
        return notificationsEnabled && events.contains(event);
    }

    public boolean isNotificationsEnabled() { return notificationsEnabled; }
    public boolean isSlackEnabled() { return slackEnabled; }
    public Set<NotificationEvent> getEvents() { return Collections.unmodifiableSet(events); }
}
