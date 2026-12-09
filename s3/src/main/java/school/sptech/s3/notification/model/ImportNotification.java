package school.sptech.s3.notification.model;

import school.sptech.s3.notification.enums.NotificationEvent;
import school.sptech.s3.notification.enums.SlackMessageType;

import java.util.List;

public class ImportNotification extends Notification {
    private final int total;
    private final List<String> linhas;
    private final int ignoradas;

    public ImportNotification(int total, List<String> linhas, int ignoradas, Integer userId) {
        super("Planilhas processadas", SlackMessageType.SUCCESS, NotificationEvent.UPLOAD, userId);
        this.total = total;
        this.linhas = List.copyOf(linhas);
        this.ignoradas = ignoradas;
    }

    @Override
    protected String buildText() {
        var text = new StringBuilder("Usuário: " + userId + "\n");
        text.append(total == 1 ? "1 planilha importada" : total + " planilhas importadas");
        linhas.forEach(linha -> text.append("\n• ").append(linha));
        if (total > linhas.size()) {
            text.append("\n… e mais ").append(total - linhas.size());
        }
        if (ignoradas > 0) {
            text.append("\nJá processadas antes: ").append(ignoradas);
        }
        return text.toString();
    }
}
