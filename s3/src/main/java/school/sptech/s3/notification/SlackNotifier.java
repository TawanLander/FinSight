package school.sptech.s3.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import school.sptech.s3.notification.model.Notification;
import school.sptech.s3.notification.model.NotificationPreferences;
import school.sptech.s3.notification.model.SlackMessage;

import java.time.Duration;

@Component
public class SlackNotifier implements Notifier {
    private static final Logger log = LoggerFactory.getLogger(SlackNotifier.class);

    private final RestClient restClient;
    private final boolean enabled; // chave geral do servidor (SLACK_ENABLED)

    public SlackNotifier(@Value("${slack.enabled:true}") boolean enabled) {
        this.enabled = enabled;

        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public boolean isEnabledFor(NotificationPreferences preferences) {
        return preferences.isSlackEnabled() && preferences.hasSlackWebhook();
    }

    @Override
    public void send(Notification notification, NotificationPreferences preferences) {
        sendTo(preferences.getSlackWebhookUrl(), notification.toSlackMessage());
    }

    public boolean sendTo(String webhookUrl, SlackMessage message) {
        if (!enabled) {
            log.debug("Slack desativado no servidor (SLACK_ENABLED=false); notificação ignorada");
            return false;
        }
        if (!SlackWebhook.isValid(webhookUrl)) {
            log.warn("Webhook do Slack ausente ou inválido; notificação ignorada");
            return false;
        }
        try {
            restClient.post()
                    .uri(webhookUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(message.toPayload())
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (Exception e) {
            String reason = (e instanceof RestClientResponseException r)
                    ? "HTTP " + r.getStatusCode().value()
                    : e.getClass().getSimpleName();
            log.error("Falha ao enviar notificação para o Slack: {}", reason);
            return false;
        }
    }
}
