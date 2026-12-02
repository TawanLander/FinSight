package school.sptech.s3.notification;

import school.sptech.s3.notification.model.NotificationPreferences;

public interface NotificationPreferencesRepository {
    NotificationPreferences find(Integer userId);

    void save(Integer userId, NotificationPreferences preferences);
}
