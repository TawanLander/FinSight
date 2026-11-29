package school.sptech.s3.notification;

import school.sptech.s3.notification.model.NotificationPreferences;

public interface NotificationPreferencesRepository {
    /** Devolve as preferências do usuário (ou o padrão, se ele nunca configurou). */
    NotificationPreferences find(Integer userId);

    void save(Integer userId, NotificationPreferences preferences);
}
