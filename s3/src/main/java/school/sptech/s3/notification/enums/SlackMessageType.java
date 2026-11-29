package school.sptech.s3.notification.enums;

/** ENUM: define emoji e cor de cada tipo de mensagem do Slack. */
public enum SlackMessageType {
    INFO("ℹ️", "#439FE0"),
    SUCCESS("✅", "#2EB67D"),
    WARNING("⚠️", "#ECB22E"),
    ERROR("🚨", "#E01E5A");

    private final String emoji;
    private final String color;

    SlackMessageType(String emoji, String color) {
        this.emoji = emoji;
        this.color = color;
    }

    public String getEmoji() { return emoji; }
    public String getColor() { return color; }
}
