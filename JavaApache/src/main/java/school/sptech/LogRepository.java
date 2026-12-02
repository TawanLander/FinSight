package school.sptech;

import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDate;
import java.util.List;

public class LogRepository {
    private static final String INSERT = """
            INSERT INTO logs (tabela_referencia, descricao, origem, acao)
            VALUES (?, ?, 'JAVA_APACHE', ?)
            """;

    private final JdbcTemplate jdbc;

    public LogRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void registrar(String tabela, String acao, String descricao) {
        gravar(() -> jdbc.update(INSERT, tabela, limitar(descricao), acao));
    }

    public void registrarCotacoes(List<String> descricoes) {
        gravar(() -> jdbc.batchUpdate(INSERT, descricoes, 5000, (ps, descricao) -> {
            ps.setString(1, "cotacao_historico");
            ps.setString(2, limitar(descricao));
            ps.setString(3, "INSERT");
        }));
    }

    public static String cotacao(String ticker, LocalDate data, String resultado) {
        return "INSERIR_COTACAO | resultado=%s | ticker=%s | data=%s".formatted(resultado, ticker, data);
    }

    private static String limitar(String texto) {
        int caracteres = texto.codePointCount(0, texto.length());
        return caracteres <= 1000 ? texto : texto.substring(0, texto.offsetByCodePoints(0, 1000));
    }

    private static void gravar(Runnable operacao) {
        try {
            operacao.run();
        } catch (DataAccessException erro) {
            throw new FalhaAuditoria(erro);
        }
    }

    public static class FalhaAuditoria extends RuntimeException {
        public FalhaAuditoria(DataAccessException causa) {
            super("Falha ao gravar auditoria da importação", causa);
        }
    }
}
