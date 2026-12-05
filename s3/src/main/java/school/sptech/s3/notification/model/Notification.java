package school.sptech.s3.notification.model;

import school.sptech.s3.notification.enums.NotificationEvent;
import school.sptech.s3.notification.enums.SlackMessageType;

/** HERANÇA: classe abstrata base de todas as notificações. */
public abstract class Notification {
    protected final String title;
    protected final SlackMessageType type;
    protected final NotificationEvent event;
    protected final Integer userId;

    protected Notification(String title, SlackMessageType type, NotificationEvent event, Integer userId) {
        this.title = title;
        this.type = type;
        this.event = event;
        this.userId = userId;
    }

    /** Cada subclasse define o texto da sua própria forma (polimorfismo). */
    protected abstract String buildText();

    public SlackMessage toSlackMessage() {
        return new SlackMessage(title, buildText(), type);
    }

    public NotificationEvent getEvent() { return event; }
    public Integer getUserId() { return userId; }
}
