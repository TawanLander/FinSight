package school.sptech.s3.notification;

import school.sptech.s3.notification.model.Notification;
import school.sptech.s3.notification.model.NotificationPreferences;

/** Contrato para qualquer canal de notificação (Slack, e-mail, Teams...). */
public interface Notifier {
    /** Este canal está ativo nas preferências do usuário? */
    boolean isEnabledFor(NotificationPreferences preferences);

    void send(Notification notification);
}
