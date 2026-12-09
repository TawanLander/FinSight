package school.sptech;

import io.github.cdimascio.dotenv.Dotenv;
import school.sptech.apache.ExcelReader;
import school.sptech.cotacao.repository.CotacaoRepository;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.S3Object;

import java.io.IOException;
import java.net.URI;
import java.security.NoSuchAlgorithmException;
import java.sql.SQLException;
import java.util.List;

public class Main {
    public static void main(String[] args) throws IOException, NoSuchAlgorithmException, SQLException {
        if (args.length > 1) {
            throw new IllegalArgumentException(
                    "Uso: [<usuario_id>/arquivos/<uuid>] (sem argumento, importa todas as planilhas novas do bucket)");
        }

        Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
        String bucket = dotenv.get("S3_BUCKET");
        if (bucket == null || bucket.isBlank()) {
            throw new IllegalArgumentException("Configure S3_BUCKET antes de executar a importação.");
        }

        var s3Builder = S3Client.builder().region(Region.of(dotenv.get("AWS_REGION", "us-east-1")));
        String endpoint = dotenv.get("S3_ENDPOINT_URL");
        if (endpoint != null && !endpoint.isBlank()) {
            s3Builder.endpointOverride(URI.create(endpoint)).forcePathStyle(true);
        }

        var notificador = new NotificadorS3(dotenv.get("S3_NOTIFY_URL"), dotenv.get("NOTIFY_TOKEN"));

        int falhas = 0;
        DBConnection db = new DBConnection();
        try (var dataSource = db.getBasicDataSource();
             S3Client s3 = s3Builder.build()) {
            var jdbc = db.getJdbcTemplate();
            var importador = new ImportadorS3(s3, bucket, new ExcelReader(),
                    new CotacaoRepository(jdbc), new LogRepository(jdbc));

            // Com 1 argumento importa só aquela chave; sem argumento varre o bucket inteiro.
            // Chaves já importadas são ignoradas pelo ImportadorS3, então reexecutar é seguro.
            List<String> chaves = args.length == 1 ? List.of(args[0]) : listarChaves(s3, bucket);
            System.out.println("Chaves a verificar: " + chaves.size());

            for (String chave : chaves) {
                int usuarioId = 0;
                try {
                    usuarioId = ImportadorS3.usuarioDaChave(chave);
                    var resultado = importador.importar(chave, usuarioId);
                    if (resultado.importada()) {
                        notificador.registrarImportada(usuarioId, resultado.arquivo(), resultado.cotacoes());
                    } else {
                        notificador.registrarIgnorada(usuarioId);
                    }
                } catch (IOException | NoSuchAlgorithmException | RuntimeException erro) {
                    falhas++;
                    System.err.println("Falha ao importar " + chave + ": " + erro);
                    if (usuarioId > 0) {
                        String arquivo = erro instanceof ImportadorS3.FalhaImportacao falha ? falha.arquivo() : chave;
                        notificador.registrarFalha(usuarioId, arquivo, String.valueOf(erro.getMessage()));
                    }
                }
            }
        }

        notificador.enviar();

        if (falhas > 0) {
            System.err.println("Importação concluída com " + falhas + " falha(s).");
            System.exit(1);
        }
        System.out.println("Importação concluída sem falhas.");
    }

    private static List<String> listarChaves(S3Client s3, String bucket) {
        return s3.listObjectsV2Paginator(request -> request.bucket(bucket)).contents().stream()
                .map(S3Object::key)
                .filter(ImportadorS3::chaveValida)
                .toList();
    }
}