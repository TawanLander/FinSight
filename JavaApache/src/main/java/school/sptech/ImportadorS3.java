package school.sptech;

import org.springframework.http.ContentDisposition;
import school.sptech.apache.CotacaoImport;
import school.sptech.apache.ExcelReader;
import school.sptech.cotacao.repository.CotacaoRepository;
import software.amazon.awssdk.services.s3.S3Client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Pattern;

final class ImportadorS3 {
    private static final Pattern CHAVE = Pattern.compile(
            "([1-9][0-9]{0,9})/arquivos/[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}");

    private final S3Client s3;
    private final String bucket;
    private final ExcelReader reader;
    private final CotacaoRepository repository;
    private final LogRepository logs;

    ImportadorS3(S3Client s3, String bucket, ExcelReader reader,
                 CotacaoRepository repository, LogRepository logs) {
        this.s3 = s3;
        this.bucket = bucket;
        this.reader = reader;
        this.repository = repository;
        this.logs = logs;
    }

    record Resultado(boolean importada, String arquivo, int cotacoes) {
        static Resultado ignorada() {
            return new Resultado(false, null, 0);
        }
    }

    static final class FalhaImportacao extends RuntimeException {
        private final String arquivo;

        FalhaImportacao(String chave, String arquivo, Throwable causa) {
            super(causa.getClass().getSimpleName()
                    + (causa.getMessage() == null ? "" : ": " + causa.getMessage()), causa);
            this.arquivo = arquivo == null ? chave : arquivo;
        }

        String arquivo() {
            return arquivo;
        }
    }

    static boolean chaveValida(String chave) {
        return CHAVE.matcher(chave).matches();
    }

    static int usuarioDaChave(String chave) {
        var match = CHAVE.matcher(chave);
        if (!match.matches()) {
            throw new IllegalArgumentException("Chave fora do formato <usuario_id>/arquivos/<uuid>: " + chave);
        }
        return Integer.parseInt(match.group(1));
    }

    Resultado importar(String chave, int usuarioId) throws IOException, NoSuchAlgorithmException {
        if (repository.arquivoImportado(chave)) {
            System.out.println("Objeto já importado: " + chave);
            return Resultado.ignorada();
        }

        Path temporario = Files.createTempFile("finsight-planilha-", ".tmp");
        String[] nomeArquivo = new String[1];
        try {
            return importarObjeto(chave, usuarioId, temporario, nomeArquivo);
        } catch (IOException | NoSuchAlgorithmException | RuntimeException erro) {
            try {
                logs.registrar("importacao_planilha", null,
                        "IMPORTAR_PLANILHA | resultado=FALHA | chave=%s | erro=%s"
                                .formatted(chave, erro.getClass().getSimpleName()));
            } catch (LogRepository.FalhaAuditoria falhaAuditoria) {
                erro.addSuppressed(falhaAuditoria);
            }
            throw new FalhaImportacao(chave, nomeArquivo[0], erro);
        } finally {
            Files.deleteIfExists(temporario);
        }
    }

    private Resultado importarObjeto(String chave, int usuarioId, Path temporario, String[] nomeArquivo)
            throws IOException, NoSuchAlgorithmException {
        MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
        String disposition;
        try (var objeto = s3.getObject(request -> request.bucket(bucket).key(chave));
             var bytes = new DigestInputStream(objeto, sha256);
             var destino = Files.newOutputStream(temporario)) {
            disposition = objeto.response().contentDisposition();
            bytes.transferTo(destino);
        }

        String hash = HexFormat.of().formatHex(sha256.digest());
        if (repository.conteudoImportado(hash)) {
            System.out.println("Conteúdo já importado: " + chave);
            return Resultado.ignorada();
        }

        String nome = disposition == null ? null : ContentDisposition.parse(disposition).getFilename();
        if (nome == null || nome.isBlank()) {
            throw new IOException("Objeto sem nome original no Content-Disposition: " + chave);
        }
        nomeArquivo[0] = nome;

        var cotacoes = lerPlanilha(temporario, nome);
        logs.registrar(null, null, "LER_PLANILHA | resultado=SUCESSO | arquivo=%s | cotacoes=%d"
                .formatted(nome, cotacoes.size()));
        if (repository.importarPlanilha(chave, usuarioId, hash, nome, cotacoes)) {
            System.out.printf("Planilha importada: %s (%d cotações)%n", nome, cotacoes.size());
            return new Resultado(true, nome, cotacoes.size());
        }
        System.out.println("Planilha já importada por outra execução: " + chave);
        return Resultado.ignorada();
    }

    private List<CotacaoImport> lerPlanilha(Path temporario, String nome)
            throws IOException {
        try (var planilha = Files.newInputStream(temporario)) {
            return reader.read(planilha, nome);
        }
    }
}