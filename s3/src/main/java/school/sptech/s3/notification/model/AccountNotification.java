package school.sptech.s3.notification.model;

import school.sptech.s3.notification.enums.NotificationEvent;
import school.sptech.s3.notification.enums.SlackMessageType;

public class AccountNotification extends Notification {
    private final String detail;

    private AccountNotification(String title, String detail, SlackMessageType type,
                                NotificationEvent event, Integer userId) {
        super(title, type, event, userId);
        this.detail = detail;
    }

    public static AccountNotification of(NotificationEvent event, Integer userId) {
        return switch (event) {
            case PASSWORD_CHANGED -> new AccountNotification("Senha alterada",
                    "A senha da conta foi modificada.", SlackMessageType.WARNING, event, userId);
            case PROFILE_UPDATED -> new AccountNotification("Perfil atualizado",
                    "Os dados cadastrais da conta foram alterados.", SlackMessageType.INFO, event, userId);
            default -> throw new IllegalArgumentException("Evento não é de conta: " + event);
        };
    }

    @Override
    protected String buildText() {
        return "Usuário: " + userId + "\n" + detail;
    }
}
