package school.sptech.s3.bucket.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import school.sptech.s3.LogRepository;
import school.sptech.s3.notification.NotificationService;
import school.sptech.s3.notification.model.DeleteNotification;
import school.sptech.s3.notification.model.ErrorNotification;
import school.sptech.s3.notification.model.S3FileInfo;
import school.sptech.s3.notification.model.UploadNotification;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class BucketService {
    private final S3Client s3;
    private final String bucket;
    private final NotificationService notificationService;
    private final LogRepository logs;

    public BucketService(S3Client s3, @Value("${S3_BUCKET}") String bucket,
                         NotificationService notificationService, LogRepository logs) {
        if (bucket.isBlank()) {
            throw new IllegalArgumentException("S3_BUCKET must be configured");
        }
        this.s3 = s3;
        this.bucket = bucket;
        this.notificationService = notificationService;
        this.logs = logs;
    }

    public UUID upload(Integer userId, MultipartFile file) throws IOException {
        UUID id = UUID.randomUUID();
        String filename = file.getOriginalFilename();
        if (filename != null) {
            filename = filename.replace('\\', '/');
            filename = filename.substring(filename.lastIndexOf('/') + 1).replaceAll("\\p{Cntrl}", "");
        }
        if (filename == null || filename.isBlank()) {
            filename = id.toString();
        }
        String disposition = ContentDisposition.attachment()
                .filename(filename, StandardCharsets.UTF_8)
                .build().toString();
        String key = prefix(userId) + id;
        String alvo = "objeto=" + key + " | nome=" + filename;

        try (var stream = file.getInputStream()) {
            s3.putObject(request -> request.bucket(bucket)
                            .key(key)
                            .contentDisposition(disposition)
                            .contentType("application/octet-stream"),
                    RequestBody.fromInputStream(stream, file.getSize()));
        } catch (IOException | RuntimeException e) {
            logs.registrar("ENVIAR_ARQUIVO", "INSERT", "FALHA", userId,
                    alvo + " | erro=" + e.getClass().getSimpleName());
            notificationService.notifyAll(new ErrorNotification("upload S3", e.getMessage(), userId));
            throw e;
        }
        logs.registrar("ENVIAR_ARQUIVO", "INSERT", "SUCESSO", userId, alvo);
        notificationService.notifyAll(new UploadNotification(
                new S3FileInfo(bucket, key, filename, file.getSize()), userId));
        return id;
    }

    public List<StoredFile> list(Integer userId) {
        String prefix = prefix(userId);
        try {
            List<StoredFile> arquivos = s3.listObjectsV2Paginator(request -> request.bucket(bucket).prefix(prefix))
                    .contents().stream()
                    .filter(object -> !object.key().endsWith("/"))
                    .map(object -> new StoredFile(object.key().substring(prefix.length()),
                            nomeOriginal(userId, object.key()), object.size(), object.lastModified()))
                    .toList();
            logs.registrar("LISTAR_ARQUIVOS", null, "SUCESSO", userId, "quantidade=" + arquivos.size());
            return arquivos;
        } catch (RuntimeException e) {
            logs.registrar("LISTAR_ARQUIVOS", null, "FALHA", userId, "erro=" + e.getClass().getSimpleName());
            throw e;
        }
    }

    private String nomeOriginal(Integer userId, String key) {
        String alvo = "objeto=" + key;
        try {
            String disposition = s3.headObject(request -> request.bucket(bucket).key(key)).contentDisposition();
            if (disposition != null && !disposition.isBlank()) {
                String nome = ContentDisposition.parse(disposition).getFilename();
                if (nome != null && !nome.isBlank()) {
                    logs.registrar("CONSULTAR_METADADOS_ARQUIVO", null, "SUCESSO", userId, alvo);
                    return nome;
                }
            }
            logs.registrar("CONSULTAR_METADADOS_ARQUIVO", null, "SEM_NOME", userId, alvo);
        } catch (RuntimeException e) {
            logs.registrar("CONSULTAR_METADADOS_ARQUIVO", null, "FALHA", userId,
                    alvo + " | erro=" + e.getClass().getSimpleName());
        }
        return null;
    }

    public ResponseInputStream<GetObjectResponse> download(Integer userId, UUID id) {
        String key = prefix(userId) + id;
        try {
            var stream = s3.getObject(request -> request.bucket(bucket).key(key));
            logs.registrar("DOWNLOAD_ARQUIVO", null, "INICIADO", userId, "objeto=" + key);
            return stream;
        } catch (NoSuchKeyException e) {
            logs.registrar("DOWNLOAD_ARQUIVO", null, "FALHA", userId, "objeto=" + key + " | erro=NAO_ENCONTRADO");
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Arquivo não encontrado", e);
        } catch (RuntimeException e) {
            logs.registrar("DOWNLOAD_ARQUIVO", null, "FALHA", userId,
                    "objeto=" + key + " | erro=" + e.getClass().getSimpleName());
            throw e;
        }
    }

    public void delete(Integer userId, UUID id) {
        String key = prefix(userId) + id;
        try {
            s3.deleteObject(request -> request.bucket(bucket).key(key));
        } catch (RuntimeException e) {
            logs.registrar("EXCLUIR_ARQUIVO", "DELETE", "FALHA", userId,
                    "objeto=" + key + " | erro=" + e.getClass().getSimpleName());
            throw e;
        }
        logs.registrar("EXCLUIR_ARQUIVO", "DELETE", "SUCESSO", userId, "objeto=" + key);
        notificationService.notifyAll(new DeleteNotification(bucket, key, userId));
    }

    private static String prefix(Integer userId) {
        return userId + "/arquivos/";
    }

    public record StoredFile(String id, String nome, long size, Instant lastModified) {
    }
}
