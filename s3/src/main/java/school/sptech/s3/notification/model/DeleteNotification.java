package school.sptech.s3.notification.model;

import school.sptech.s3.notification.enums.NotificationEvent;
import school.sptech.s3.notification.enums.SlackMessageType;

/** HERANÇA (filha): arquivo removido do S3. */
public class DeleteNotification extends Notification {
    private final String bucket;
    private final String key;

    public DeleteNotification(String bucket, String key, Integer userId) {
        super("Arquivo removido do S3", SlackMessageType.WARNING, NotificationEvent.DELETE, userId);
        this.bucket = bucket;
        this.key = key;
    }

    @Override
    protected String buildText() {
        return "Usuário: " + userId + "\nBucket: " + bucket + "\nChave: " + key;
    }
}
