package school.sptech.s3.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import school.sptech.s3.LogRepository;
import school.sptech.s3.notification.model.Notification;
import school.sptech.s3.notification.model.NotificationPreferences;
import school.sptech.s3.notification.model.SlackMessage;

import java.time.Duration;

@Component
public class SlackNotifier implements Notifier {
    private static final Logger log = LoggerFactory.getLogger(SlackNotifier.class);

    private final RestClient restClient;
    private final boolean enabled; // chave geral do servidor (SLACK_ENABLED)
    private final LogRepository logs;

    public SlackNotifier(@Value("${slack.enabled:true}") boolean enabled, LogRepository logs) {
        this.enabled = enabled;
        this.logs = logs;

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
        sendTo(preferences.getSlackWebhookUrl(), notification.toSlackMessage(), notification.getUserId(),
                "ENVIAR_SLACK", "evento=" + notification.getEvent());
    }

    public boolean testar(String webhookUrl, SlackMessage message, Integer userId) {
        return sendTo(webhookUrl, message, userId, "TESTAR_SLACK", null);
    }

    private boolean sendTo(String webhookUrl, SlackMessage message, Integer userId, String operacao, String detalhe) {
        String contexto = detalhe == null ? "" : detalhe + " | ";
        if (!enabled) {
            logs.registrar(operacao, null, "IGNORADO", userId, contexto + "motivo=SLACK_DESATIVADO");
            log.debug("Slack desativado no servidor (SLACK_ENABLED=false); notificação ignorada");
            return false;
        }
        if (!SlackWebhook.isValid(webhookUrl)) {
            logs.registrar(operacao, null, "IGNORADO", userId, contexto + "motivo=WEBHOOK_INVALIDO");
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
            logs.registrar(operacao, null, "SUCESSO", userId, detalhe);
            return true;
        } catch (Exception e) {
            String reason = (e instanceof RestClientResponseException r)
                    ? "HTTP " + r.getStatusCode().value()
                    : e.getClass().getSimpleName();
            logs.registrar(operacao, null, "FALHA", userId, contexto + "erro=" + reason);
            log.error("Falha ao enviar notificação para o Slack: {}", reason);
            return false;
        }
    }
}
