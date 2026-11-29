package school.sptech.s3.notification;

import school.sptech.s3.notification.model.Notification;
import school.sptech.s3.notification.model.NotificationPreferences;

public interface Notifier {
    boolean isEnabledFor(NotificationPreferences preferences);

    void send(Notification notification, NotificationPreferences preferences);
}
