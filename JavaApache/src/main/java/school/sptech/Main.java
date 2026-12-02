package school.sptech;

import school.sptech.apache.CotacaoImport;
import school.sptech.apache.ExcelReader;
import school.sptech.cotacao.repository.CotacaoRepository;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

public class Main {
    public static void main(String[] args) {
        DBConnection db = new DBConnection();
        CotacaoRepository repository = new CotacaoRepository(db.getJdbcTemplate());
        LogRepository logs = new LogRepository(db.getJdbcTemplate());
        ExcelReader reader = new ExcelReader();
        Path diretorio = Path.of("src/main/java/school/sptech/dados");

        List<Path> arquivos;
        try (Stream<Path> stream = Files.list(diretorio)) {
            arquivos = stream.filter(p -> p.toString().endsWith(".xlsx"))
                    .filter(p -> !p.getFileName().toString().startsWith("~$"))
                    .sorted()
                    .toList();
        } catch (IOException | UncheckedIOException e) {
            logs.registrar(null, null, "LISTAR_PLANILHAS | resultado=FALHA | erro=" + e.getClass().getSimpleName());
            System.err.println("Erro ao listar diretório: " + e.getMessage());
            return;
        }
        logs.registrar(null, null, "LISTAR_PLANILHAS | resultado=SUCESSO | arquivos=" + arquivos.size());

        for (Path arquivo : arquivos) {
            String nome = arquivo.getFileName().toString();
            List<CotacaoImport> cotacoes;
            try {
                cotacoes = reader.read(arquivo.toString());
            } catch (IOException | RuntimeException e) {
                logs.registrar(null, null, "LER_PLANILHA | resultado=FALHA | arquivo=%s | erro=%s"
                        .formatted(nome, e.getClass().getSimpleName()));
                System.err.println("Erro ao ler arquivo: " + e.getMessage());
                if (e instanceof RuntimeException erro) {
                    throw erro;
                }
                return;
            }
            logs.registrar(null, null, "LER_PLANILHA | resultado=SUCESSO | arquivo=%s | cotacoes=%d"
                    .formatted(nome, cotacoes.size()));
            System.out.printf("Linhas totais lidas: %d%n", cotacoes.size());

            try {
                repository.insertBatch(cotacoes, nome);
            } catch (LogRepository.FalhaAuditoria e) {
                throw e;
            } catch (RuntimeException e) {
                logs.registrar("cotacao_historico", "INSERT",
                        "IMPORTAR_LOTE | resultado=FALHA | arquivo=%s | erro=%s"
                                .formatted(nome, e.getClass().getSimpleName()));
                System.err.println("Batch falhou, tentando linha a linha: " + e.getMessage());
                recuperar(repository, logs, cotacoes, nome);
            }
        }
    }

    private static void recuperar(CotacaoRepository repository, LogRepository logs,
                                  List<CotacaoImport> cotacoes, String arquivo) {
        int falhas = 0;
        for (CotacaoImport cotacao : cotacoes) {
            try {
                repository.insert(cotacao.ticker(), cotacao.dataFechamento(), cotacao.precoMax(), cotacao.precoMin(),
                        cotacao.volatilidade(), arquivo);
            } catch (LogRepository.FalhaAuditoria e) {
                throw e;
            } catch (RuntimeException e) {
                falhas++;
                logs.registrar("cotacao_historico", "INSERT",
                        LogRepository.cotacao(cotacao.ticker(), cotacao.dataFechamento(), "FALHA")
                                + " | erro=" + e.getClass().getSimpleName() + " | arquivo=" + arquivo);
                System.err.printf("Falha na linha (%s, %s): %s%n",
                        cotacao.ticker(), cotacao.dataFechamento(), e.getMessage());
            }
        }
        int sucessos = cotacoes.size() - falhas;
        String resultado = falhas == 0 ? "SUCESSO" : sucessos == 0 ? "FALHA" : "PARCIAL";
        logs.registrar("cotacao_historico", "INSERT",
                "RECUPERAR_LOTE | resultado=%s | sucessos=%d | falhas=%d | arquivo=%s"
                        .formatted(resultado, sucessos, falhas, arquivo));
    }
}
