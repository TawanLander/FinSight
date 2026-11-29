package school.sptech.s3.notification.enums;

/** ENUM: eventos que o usuário pode ligar/desligar na central de notificações. */
public enum NotificationEvent {
    UPLOAD("Upload de arquivo"),
    DELETE("Exclusão de arquivo"),
    ERROR("Erros"),
    PASSWORD_CHANGED("Senha alterada"),
    PROFILE_UPDATED("Informações do perfil atualizadas");

    private final String label;

    NotificationEvent(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }
}
