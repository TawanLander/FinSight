package school.sptech.s3;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

@Repository
public class LogRepository {
    private static final String INSERT = """
            INSERT INTO logs (descricao, origem, acao)
            VALUES (?, 'S3', ?)
            """;

    private final String jdbcUrl;
    private final Properties conexao;

    public LogRepository(@Value("${spring.datasource.url:}") String jdbcUrl,
                         @Value("${spring.datasource.username:}") String usuario,
                         @Value("${spring.datasource.password:}") String senha) {
        this.jdbcUrl = jdbcUrl;
        this.conexao = new Properties();
        conexao.setProperty("user", usuario);
        conexao.setProperty("password", senha);
        conexao.setProperty("connectTimeout", "3000");
        conexao.setProperty("socketTimeout", "3000");
    }

    public void registrar(String operacao, String acao, String resultado, Integer userId, String detalhe) {
        if (jdbcUrl.isBlank()) {
            return;
        }
        String descricao = operacao + " | resultado=" + resultado;
        if (userId != null) {
            descricao += " | usuario=" + userId;
        }
        if (detalhe != null) {
            descricao += " | " + detalhe.replaceAll("[\\p{Cntrl}]", " ");
        }
        if (descricao.codePointCount(0, descricao.length()) > 1000) {
            descricao = descricao.substring(0, descricao.offsetByCodePoints(0, 1000));
        }

        try (var db = DriverManager.getConnection(jdbcUrl, conexao);
             var comando = db.prepareStatement(INSERT)) {
            comando.setString(1, descricao);
            comando.setString(2, acao);
            comando.executeUpdate();
        } catch (SQLException ignored) {
            // A falha de auditoria não altera o resultado da operação externa.
        }
    }
}
