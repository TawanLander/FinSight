package school.sptech.s3.notification.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.s3.LogRepository;
import school.sptech.s3.notification.NotificationPreferencesRepository;
import school.sptech.s3.notification.SlackNotifier;
import school.sptech.s3.notification.SlackWebhook;
import school.sptech.s3.notification.enums.NotificationEvent;
import school.sptech.s3.notification.enums.SlackMessageType;
import school.sptech.s3.notification.model.NotificationPreferences;
import school.sptech.s3.notification.model.SlackMessage;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/notificacoes/config")
public class NotificationPreferencesController {
    private final NotificationPreferencesRepository repository;
    private final SlackNotifier slackNotifier;
    private final LogRepository logs;

    public NotificationPreferencesController(NotificationPreferencesRepository repository,
                                             SlackNotifier slackNotifier, LogRepository logs) {
        this.repository = repository;
        this.slackNotifier = slackNotifier;
        this.logs = logs;
    }

    @GetMapping
    public PreferencesResponse get(@AuthenticationPrincipal Integer userId) {
        return toResponse(repository.find(userId));
    }

    @PostMapping
    public PreferencesResponse save(@AuthenticationPrincipal Integer userId,
                                    @RequestBody PreferencesRequest body) {
        String webhook = repository.find(userId).getSlackWebhookUrl();
        if (body.slackWebhookUrl() != null) {
            String sent = body.slackWebhookUrl().trim();
            if (!sent.isEmpty() && !SlackWebhook.isValid(sent)) {
                logs.registrar("GRAVAR_PREFERENCIAS", "UPDATE", "FALHA", userId, "motivo=WEBHOOK_INVALIDO");
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Webhook do Slack inválido");
            }
            webhook = sent;
        }

        var preferences = new NotificationPreferences(
                body.notificationsEnabled(), body.slackEnabled(), body.events(), webhook);
        repository.save(userId, preferences);
        return toResponse(preferences);
    }

    @PostMapping("/teste")
    public ResponseEntity<Void> test(@AuthenticationPrincipal Integer userId,
                                     @RequestBody(required = false) TestRequest body) {
        String webhook = (body != null && body.slackWebhookUrl() != null && !body.slackWebhookUrl().isBlank())
                ? body.slackWebhookUrl().trim()
                : repository.find(userId).getSlackWebhookUrl();

        if (!SlackWebhook.isValid(webhook)) {
            logs.registrar("TESTAR_SLACK", null, "FALHA", userId, "motivo=WEBHOOK_INVALIDO");
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Webhook do Slack inválido ou não cadastrado");
        }

        var message = new SlackMessage("Teste de notificação",
                "Seu Slack está conectado ao FinSight.", SlackMessageType.SUCCESS);
        if (!slackNotifier.testar(webhook, message, userId)) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "O Slack não aceitou a mensagem de teste");
        }
        return ResponseEntity.noContent().build();
    }

    private PreferencesResponse toResponse(NotificationPreferences p) {
        List<EventOption> available = Arrays.stream(NotificationEvent.values())
                .map(e -> new EventOption(e.name(), e.getLabel()))
                .toList();
        return new PreferencesResponse(p.isNotificationsEnabled(), p.isSlackEnabled(),
                List.copyOf(p.getEvents()), available,
                p.hasSlackWebhook(), SlackWebhook.mask(p.getSlackWebhookUrl()));
    }

    public record PreferencesRequest(boolean notificationsEnabled, boolean slackEnabled,
                                     List<NotificationEvent> events, String slackWebhookUrl) {}

    public record TestRequest(String slackWebhookUrl) {}

    public record EventOption(String id, String label) {}

    public record PreferencesResponse(boolean notificationsEnabled, boolean slackEnabled,
                                      List<NotificationEvent> events, List<EventOption> availableEvents,
                                      boolean slackWebhookConfigured, String slackWebhookMasked) {}
}
