package school.sptech.s3.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import school.sptech.s3.notification.model.Notification;
import school.sptech.s3.notification.model.NotificationPreferences;

import java.time.Duration;

@Component
public class SlackNotifier implements Notifier {
    private static final Logger log = LoggerFactory.getLogger(SlackNotifier.class);

    private final RestClient restClient;
    private final String webhookUrl;
    private final boolean enabled;

    public SlackNotifier(@Value("${slack.webhook-url:}") String webhookUrl,
                         @Value("${slack.enabled:true}") boolean enabled) {
        this.webhookUrl = webhookUrl;
        this.enabled = enabled;

        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public boolean isEnabledFor(NotificationPreferences preferences) {
        return preferences.isSlackEnabled();
    }

    @Override
    public void send(Notification notification) {
        if (!enabled || webhookUrl == null || webhookUrl.isBlank()) {
            log.debug("Slack desativado ou SLACK_WEBHOOK_URL não configurada; notificação ignorada");
            return;
        }
        try {
            restClient.post()
                    .uri(webhookUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(notification.toSlackMessage().toPayload())
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception e) {
            // Falha no Slack nunca deve derrubar o fluxo principal (upload/delete)
            log.error("Falha ao enviar notificação para o Slack: {}", e.getMessage());
        }
    }
}
