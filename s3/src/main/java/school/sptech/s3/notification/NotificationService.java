package school.sptech.s3.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import school.sptech.s3.LogRepository;
import school.sptech.s3.notification.model.Notification;
import school.sptech.s3.notification.model.NotificationPreferences;

import java.util.List;

@Service
public class NotificationService {
    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final List<Notifier> notifiers;
    private final NotificationPreferencesRepository preferencesRepository;
    private final LogRepository logs;

    public NotificationService(List<Notifier> notifiers, NotificationPreferencesRepository preferencesRepository,
                               LogRepository logs) {
        this.notifiers = notifiers;
        this.preferencesRepository = preferencesRepository;
        this.logs = logs;
    }

    public void notifyAll(Notification notification) {
        Integer userId = notification.getUserId();
        String evento = "evento=" + notification.getEvent();
        try {
            if (userId == null) {
                logs.registrar("PROCESSAR_NOTIFICACAO", null, "IGNORADO", null, evento + " | motivo=SEM_USUARIO");
                return;
            }
            NotificationPreferences preferences = preferencesRepository.find(userId);
            if (!preferences.allows(notification.getEvent())) {
                logs.registrar("PROCESSAR_NOTIFICACAO", null, "IGNORADO", userId, evento + " | motivo=PREFERENCIAS");
                return;
            }
            var ativos = notifiers.stream()
                    .filter(notifier -> notifier.isEnabledFor(preferences))
                    .toList();
            ativos.forEach(notifier -> notifier.send(notification, preferences));
            logs.registrar("PROCESSAR_NOTIFICACAO", null, ativos.isEmpty() ? "IGNORADO" : "PROCESSADO", userId,
                    evento + " | canais=" + ativos.size());
        } catch (Exception e) {
            logs.registrar("PROCESSAR_NOTIFICACAO", null, "FALHA", userId,
                    evento + " | erro=" + e.getClass().getSimpleName());
            log.error("Falha ao processar notificação: {}", e.getClass().getSimpleName());
        }
    }
}
