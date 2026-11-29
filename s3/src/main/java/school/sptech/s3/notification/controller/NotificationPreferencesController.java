package school.sptech.s3.notification.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import school.sptech.s3.notification.NotificationPreferencesRepository;
import school.sptech.s3.notification.enums.NotificationEvent;
import school.sptech.s3.notification.model.NotificationPreferences;

import java.util.Arrays;
import java.util.List;

/** Endpoints usados pela tela "Central de notificações". */
@RestController
@RequestMapping("/notificacoes/config")
public class NotificationPreferencesController {
    private final NotificationPreferencesRepository repository;
    private final boolean slackConfigured;

    public NotificationPreferencesController(NotificationPreferencesRepository repository,
                                             @Value("${slack.webhook-url:}") String webhookUrl,
                                             @Value("${slack.enabled:true}") boolean slackEnabledOnServer) {
        this.repository = repository;
        this.slackConfigured = slackEnabledOnServer && webhookUrl != null && !webhookUrl.isBlank();
    }

    @GetMapping
    public PreferencesResponse get(@AuthenticationPrincipal Integer userId) {
        return toResponse(repository.find(userId));
    }

    /** Salva a configuração (POST porque o CORS do projeto só libera GET/POST/DELETE). */
    @PostMapping
    public PreferencesResponse save(@AuthenticationPrincipal Integer userId,
                                    @RequestBody PreferencesRequest body) {
        var preferences = new NotificationPreferences(
                body.notificationsEnabled(), body.slackEnabled(), body.events());
        repository.save(userId, preferences);
        return toResponse(preferences);
    }

    private PreferencesResponse toResponse(NotificationPreferences p) {
        List<EventOption> available = Arrays.stream(NotificationEvent.values())
                .map(e -> new EventOption(e.name(), e.getLabel()))
                .toList();
        return new PreferencesResponse(p.isNotificationsEnabled(), p.isSlackEnabled(),
                List.copyOf(p.getEvents()), available, slackConfigured);
    }

    public record PreferencesRequest(boolean notificationsEnabled, boolean slackEnabled,
                                     List<NotificationEvent> events) {}

    public record EventOption(String id, String label) {}

    public record PreferencesResponse(boolean notificationsEnabled, boolean slackEnabled,
                                      List<NotificationEvent> events, List<EventOption> availableEvents,
                                      boolean slackConfiguredOnServer) {}
}
