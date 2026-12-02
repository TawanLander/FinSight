package school.sptech.s3.notification.model;

import school.sptech.s3.notification.enums.SlackMessageType;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * COMPOSIÇÃO: a SlackMessage cria e possui o MessageFooter.
 * O rodapé não existe fora da mensagem (ciclo de vida dependente).
 */
public class SlackMessage {
    private final String title;
    private final String text;
    private final SlackMessageType type;
    private final MessageFooter footer; // composição

    public SlackMessage(String title, String text, SlackMessageType type) {
        this.title = title;
        this.text = text;
        this.type = type;
        this.footer = new MessageFooter("FinSight"); // criado dentro da mensagem
    }

    public Map<String, Object> toPayload() {
        Map<String, Object> attachment = Map.of(
                "color", type.getColor(),
                "title", type.getEmoji() + " " + title,
                "text", text,
                "footer", footer.format(),
                "mrkdwn_in", List.of("text")
        );
        return Map.of("attachments", List.of(attachment));
    }

    /** Classe interna: só existe dentro de SlackMessage. */
    private static class MessageFooter {
        private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
        private final String source;
        private final LocalDateTime createdAt = LocalDateTime.now();

        MessageFooter(String source) { this.source = source; }

        String format() { return source + " • " + createdAt.format(FMT); }
    }
}
