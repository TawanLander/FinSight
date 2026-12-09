package school.sptech.s3.notification.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.s3.LogRepository;
import school.sptech.s3.notification.NotificationService;
import school.sptech.s3.notification.model.ErrorNotification;
import school.sptech.s3.notification.model.ImportNotification;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/interno/importacao")
public class ImportEventController {
    private static final int MAX_ITENS = 10;
    private static final int MAX_TEXTO = 200;

    private final NotificationService notificationService;
    private final LogRepository logs;
    private final String token;

    public ImportEventController(NotificationService notificationService, LogRepository logs,
                                 @Value("${NOTIFY_TOKEN:}") String token) {
        this.notificationService = notificationService;
        this.logs = logs;
        this.token = token == null ? "" : token.trim();
    }

    @PostMapping
    public ResponseEntity<Void> publish(
            @RequestHeader(value = "X-Internal-Token", required = false) String enviado,
            @RequestBody ImportRequest body) {
        if (token.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        if (enviado == null || !MessageDigest.isEqual(
                enviado.getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        Integer userId = body.userId();
        if (userId == null || userId < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "userId inválido");
        }

        List<ImportedFile> imported = body.imported() == null ? List.of() : body.imported();
        List<FailedFile> failures = body.failures() == null ? List.of() : body.failures();
        int skipped = body.skipped() == null ? 0 : Math.max(0, body.skipped());

        logs.registrar("RECEBER_EVENTO_IMPORTACAO", null, "ACEITO", userId,
                "importadas=" + imported.size() + " | falhas=" + failures.size() + " | ignoradas=" + skipped);

        if (!imported.isEmpty()) {
            List<String> linhas = imported.stream()
                    .limit(MAX_ITENS)
                    .map(f -> "*" + limpar(f.fileName()) + "* (" + Math.max(0, f.quotes()) + " cotações)")
                    .toList();
            notificationService.notifyAll(new ImportNotification(imported.size(), linhas, skipped, userId));
        }

        if (!failures.isEmpty()) {
            String detalhe = failures.stream()
                    .limit(MAX_ITENS)
                    .map(f -> "• " + limpar(f.fileName()) + ": " + limpar(f.message()))
                    .collect(Collectors.joining("\n"));
            if (failures.size() > MAX_ITENS) {
                detalhe += "\n… e mais " + (failures.size() - MAX_ITENS);
            }
            notificationService.notifyAll(new ErrorNotification("importação de planilhas",
                    failures.size() + " planilha(s) com falha\n" + detalhe, userId));
        }

        return ResponseEntity.accepted().build();
    }

    /** Remove quebras de linha/markdown e escapa os caracteres especiais do Slack (&, <, >). */
    private static String limpar(String texto) {
        if (texto == null) {
            return "";
        }
        String limpo = texto.replaceAll("[\\p{Cntrl}]", " ").replace("*", "").replace("`", "").trim();
        if (limpo.codePointCount(0, limpo.length()) > MAX_TEXTO) {
            limpo = limpo.substring(0, limpo.offsetByCodePoints(0, MAX_TEXTO)) + "…";
        }
        return limpo.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    public record ImportRequest(Integer userId, List<ImportedFile> imported, Integer skipped,
                                List<FailedFile> failures) {}

    public record ImportedFile(String fileName, int quotes) {}

    public record FailedFile(String fileName, String message) {}
}
