package school.sptech.s3.notification;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import school.sptech.s3.LogRepository;
import school.sptech.s3.notification.enums.NotificationEvent;
import school.sptech.s3.notification.model.NotificationPreferences;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.stream.Collectors;

/**
 * Guarda as preferências de cada usuário no próprio bucket, em
 * {userId}/config/notificacoes.properties. Não precisa de banco nem de dependência nova,
 * e vale para todos os containers.
 */
@Repository
public class S3NotificationPreferencesRepository implements NotificationPreferencesRepository {
    private final S3Client s3;
    private final String bucket;
    private final LogRepository logs;

    public S3NotificationPreferencesRepository(S3Client s3, @Value("${S3_BUCKET}") String bucket,
                                               LogRepository logs) {
        this.s3 = s3;
        this.bucket = bucket;
        this.logs = logs;
    }

    @Override
    public NotificationPreferences find(Integer userId) {
        String content;
        try {
            content = s3.getObjectAsBytes(request -> request.bucket(bucket).key(key(userId))).asUtf8String();
        } catch (NoSuchKeyException e) {
            logs.registrar("CONSULTAR_PREFERENCIAS", null, "PADRAO", userId, "objeto=" + key(userId));
            return NotificationPreferences.defaults();
        } catch (RuntimeException e) {
            logs.registrar("CONSULTAR_PREFERENCIAS", null, "FALHA", userId,
                    "objeto=" + key(userId) + " | erro=" + e.getClass().getSimpleName());
            throw e;
        }
        logs.registrar("CONSULTAR_PREFERENCIAS", null, "SUCESSO", userId, "objeto=" + key(userId));
        return parse(content);
    }

    @Override
    public void save(Integer userId, NotificationPreferences preferences) {
        // Só grava webhook válido: além de segurança, impede quebra de linha/injeção no arquivo .properties
        String webhook = SlackWebhook.isValid(preferences.getSlackWebhookUrl()) ? preferences.getSlackWebhookUrl() : "";
        String body = "notificationsEnabled=" + preferences.isNotificationsEnabled() + "\n"
                + "slackEnabled=" + preferences.isSlackEnabled() + "\n"
                + "events=" + preferences.getEvents().stream().map(Enum::name).collect(Collectors.joining(",")) + "\n"
                + "slackWebhookUrl=" + webhook + "\n";
        try {
            s3.putObject(request -> request.bucket(bucket).key(key(userId)).contentType("text/plain"),
                    RequestBody.fromString(body));
        } catch (RuntimeException e) {
            logs.registrar("GRAVAR_PREFERENCIAS", "UPDATE", "FALHA", userId,
                    "objeto=" + key(userId) + " | erro=" + e.getClass().getSimpleName());
            throw e;
        }
        logs.registrar("GRAVAR_PREFERENCIAS", "UPDATE", "SUCESSO", userId, "objeto=" + key(userId));
    }

    private static NotificationPreferences parse(String content) {
        Properties props = new Properties();
        try {
            props.load(new StringReader(content));
        } catch (IOException e) {
            return NotificationPreferences.defaults();
        }
        boolean notifications = Boolean.parseBoolean(props.getProperty("notificationsEnabled", "true"));
        boolean slack = Boolean.parseBoolean(props.getProperty("slackEnabled", "true"));
        String webhook = props.getProperty("slackWebhookUrl", "");

        List<NotificationEvent> events = new ArrayList<>();
        for (String name : props.getProperty("events", "").split(",")) {
            String trimmed = name.trim();
            if (trimmed.isEmpty()) continue;
            try {
                events.add(NotificationEvent.valueOf(trimmed));
            } catch (IllegalArgumentException ignored) {
                // evento removido/renomeado: ignora
            }
        }
        return new NotificationPreferences(notifications, slack, events, webhook);
    }

    private static String key(Integer userId) {
        return userId + "/config/notificacoes.properties";
    }
}
