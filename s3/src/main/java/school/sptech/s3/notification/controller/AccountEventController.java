package school.sptech.s3.notification.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.s3.LogRepository;
import school.sptech.s3.notification.NotificationService;
import school.sptech.s3.notification.enums.NotificationEvent;
import school.sptech.s3.notification.model.AccountNotification;

@RestController
@RequestMapping("/notificacoes/evento")
public class AccountEventController {
    private final NotificationService notificationService;
    private final LogRepository logs;

    public AccountEventController(NotificationService notificationService, LogRepository logs) {
        this.notificationService = notificationService;
        this.logs = logs;
    }

    @PostMapping
    public ResponseEntity<Void> publish(@AuthenticationPrincipal Integer userId,
                                        @RequestBody EventRequest body) {
        NotificationEvent event = body.event();
        if (event != NotificationEvent.PASSWORD_CHANGED && event != NotificationEvent.PROFILE_UPDATED) {
            logs.registrar("RECEBER_EVENTO_CONTA", null, "FALHA", userId, "evento=" + event);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Evento não suportado");
        }
        logs.registrar("RECEBER_EVENTO_CONTA", null, "ACEITO", userId, "evento=" + event);
        notificationService.notifyAll(AccountNotification.of(event, userId));
        return ResponseEntity.accepted().build();
    }

    public record EventRequest(NotificationEvent event) {}
}
