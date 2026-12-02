package school.sptech.s3.notification.model;

import school.sptech.s3.notification.enums.NotificationEvent;
import school.sptech.s3.notification.enums.SlackMessageType;

/** HERANÇA (filha): notificação de erro. */
public class ErrorNotification extends Notification {
    private final String errorMessage;

    public ErrorNotification(String context, String errorMessage, Integer userId) {
        super("Erro: " + context, SlackMessageType.ERROR, NotificationEvent.ERROR, userId);
        this.errorMessage = errorMessage;
    }

    @Override
    protected String buildText() {
        return "Usuário: " + userId + "\nDetalhe: " + errorMessage;
    }
}
