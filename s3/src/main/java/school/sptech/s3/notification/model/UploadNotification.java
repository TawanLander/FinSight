package school.sptech.s3.notification.model;

import school.sptech.s3.notification.enums.NotificationEvent;
import school.sptech.s3.notification.enums.SlackMessageType;

/** HERANÇA (filha) + AGREGAÇÃO (recebe um S3FileInfo que já existe). */
public class UploadNotification extends Notification {
    private final S3FileInfo file; // agregação

    public UploadNotification(S3FileInfo file, Integer userId) {
        super("Upload concluído no S3", SlackMessageType.SUCCESS, NotificationEvent.UPLOAD, userId);
        this.file = file;
    }

    @Override
    protected String buildText() {
        return "Arquivo: *" + file.getFileName() + "*\n"
             + "Usuário: " + userId + "\n"
             + "Bucket: " + file.getBucket() + "\n"
             + "Chave: " + file.getKey() + "\n"
             + "Tamanho: " + file.getSizeInBytes() + " bytes";
    }
}
