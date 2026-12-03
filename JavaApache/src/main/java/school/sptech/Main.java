package school.sptech;

import io.github.cdimascio.dotenv.Dotenv;
import school.sptech.apache.ExcelReader;
import school.sptech.cotacao.repository.CotacaoRepository;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

import java.io.IOException;
import java.net.URI;
import java.security.NoSuchAlgorithmException;
import java.sql.SQLException;

public class Main {
    public static void main(String[] args) throws IOException, NoSuchAlgorithmException, SQLException {
        if (args.length != 1) {
            throw new IllegalArgumentException("Informe a chave da planilha no S3: <usuario_id>/arquivos/<uuid>");
        }

        String chave = args[0];
        int usuarioId = ImportadorS3.usuarioDaChave(chave);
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

        DBConnection db = new DBConnection();
        try (var dataSource = db.getBasicDataSource();
             S3Client s3 = s3Builder.build()) {
            var jdbc = db.getJdbcTemplate();
            var importador = new ImportadorS3(s3, bucket, new ExcelReader(),
                    new CotacaoRepository(jdbc), new LogRepository(jdbc));
            importador.importar(chave, usuarioId);
        }
    }
}
