package school.sptech.s3.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import school.sptech.s3.notification.model.Notification;
import school.sptech.s3.notification.model.NotificationPreferences;

import java.util.List;

/**
 * AGREGAÇÃO: agrega os Notifiers e o repositório de preferências, todos injetados
 * pelo Spring (existem independentemente deste service).
 */
@Service
public class NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final List<Notifier> notifiers;
    private final NotificationPreferencesRepository preferencesRepository;

    public NotificationService(List<Notifier> notifiers, NotificationPreferencesRepository preferencesRepository) {
        this.notifiers = notifiers;
        this.preferencesRepository = preferencesRepository;
    }

    public void notifyAll(Notification notification) {
        try {
            if (notification.getUserId() == null) {
                return;
            }
            NotificationPreferences preferences = preferencesRepository.find(notification.getUserId());
            if (!preferences.allows(notification.getEvent())) {
                return; // central de notificações: desligado, ou evento não marcado
            }
            notifiers.stream()
                    .filter(notifier -> notifier.isEnabledFor(preferences))
                    .forEach(notifier -> notifier.send(notification));
        } catch (Exception e) {
            // Notificar nunca pode derrubar upload/delete
            log.error("Falha ao processar notificação: {}", e.getMessage());
        }
    }
}
