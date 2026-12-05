package school.sptech.cotacao.repository;

import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import school.sptech.LogRepository;
import school.sptech.apache.CotacaoImport;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

public class CotacaoRepository {

    private final DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private static final int TAMANHO_LOTE = 5000;
    private final JdbcTemplate jdbcTemplate;
    private final LogRepository logs;
    private final TransactionTemplate transacao;

    public CotacaoRepository(JdbcTemplate jdbcTemplate){
        this.jdbcTemplate = jdbcTemplate;
        this.logs = new LogRepository(jdbcTemplate);
        this.transacao = new TransactionTemplate(
                new DataSourceTransactionManager(Objects.requireNonNull(jdbcTemplate.getDataSource())));
    }

    public void insert(String ticker, LocalDate dataFechamento, BigDecimal precoMax, BigDecimal precoMin, BigDecimal volatilidade){
        insert(ticker, dataFechamento, precoMax, precoMin, volatilidade, null);
    }

    public void insert(String ticker, LocalDate dataFechamento, BigDecimal precoMax, BigDecimal precoMin,
                       BigDecimal volatilidade, String arquivo) {
        executarImportacao(() -> inserirCotacao(ticker, dataFechamento, precoMax, precoMin, volatilidade, arquivo), arquivo);
    }

    private void inserirCotacao(String ticker, LocalDate dataFechamento, BigDecimal precoMax, BigDecimal precoMin,
                                BigDecimal volatilidade, String arquivo) {
        List<Long> tickets = jdbcTemplate.queryForList("select id from tickets where ticker = ?", Long.class, ticker);

        Long idTicket;

        if(tickets.isEmpty()){
            System.out.printf("Ticker não existia, criando novo Ticker: %s\n", ticker);
            criarTicker(ticker, arquivo);
            idTicket = jdbcTemplate.queryForObject("select id from tickets where ticker = ?", Long.class, ticker);
            System.out.printf("Ticker criado às %s\n", LocalDateTime.now().format(fmt));
        } else {
            idTicket = tickets.getFirst();
        }

        jdbcTemplate.update("insert into cotacao_historico (id_tickets, data_fechamento, preco_max, preco_min, preco_adj_close) values (?, ?, ?, ?, ?)",
                idTicket, dataFechamento, precoMax, precoMin, volatilidade);
        logs.registrar("cotacao_historico", "INSERT",
                LogRepository.cotacao(ticker, dataFechamento, "SUCESSO") + contextoArquivo(arquivo));

        System.out.printf("Nova cotação inserida com sucesso!\nData: %s\n", LocalDateTime.now().format(fmt));
    }

    public void insertBatch(List<CotacaoImport> cotacoes) {
        insertBatch(cotacoes, null);
    }

    public void insertBatch(List<CotacaoImport> cotacoes, String arquivo) {
        executarImportacao(() -> inserirLote(cotacoes, arquivo), arquivo);
    }

    public boolean arquivoImportado(String chave) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM importacao_planilha WHERE chave_objeto = ?)",
                Boolean.class, chave));
    }

    public boolean conteudoImportado(String hash) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM importacao_planilha WHERE hash_sha256 = ?)",
                Boolean.class, hash));
    }

    public boolean importarPlanilha(String chave, int usuarioId, String hash,
                                    String arquivo, List<CotacaoImport> cotacoes) {
        return executarImportacao(() -> {
            try {
                jdbcTemplate.update("""
                        INSERT INTO importacao_planilha (chave_objeto, usuario_id, hash_sha256)
                        VALUES (?, ?, ?)
                        """, chave, usuarioId, hash);
            } catch (DuplicateKeyException duplicado) {
                return false;
            }
            inserirLote(cotacoes, arquivo);
            adicionarNaCarteira(usuarioId, cotacoes, arquivo);
            return true;
        }, arquivo);
    }

    // Adiciona à carteira da empresa do usuário os tickers da planilha (exceto o benchmark IBOV).
    // Roda dentro da mesma transação da importação. Tickers já presentes na carteira são mantidos.
    private void adicionarNaCarteira(int usuarioId, List<CotacaoImport> cotacoes, String arquivo) {
        Integer idEmpresa = jdbcTemplate.queryForList(
                        "SELECT id_empresa FROM usuario WHERE id = ?", Integer.class, usuarioId)
                .stream().filter(Objects::nonNull).findFirst().orElse(null);
        if (idEmpresa == null) {
            System.out.println("Usuário " + usuarioId + " sem empresa; carteira não atualizada.");
            return;
        }

        List<String> tickers = cotacoes.stream()
                .map(CotacaoImport::ticker)
                .distinct()
                .filter(ticker -> !"IBOV".equalsIgnoreCase(ticker))
                .toList();
        if (tickers.isEmpty()) {
            return;
        }

        Map<String, Long> ids = carregarTickets();
        jdbcTemplate.batchUpdate("""
                INSERT INTO carteira (idEmpresa, idTicket) VALUES (?, ?)
                ON DUPLICATE KEY UPDATE idEmpresa = idEmpresa
                """, tickers, TAMANHO_LOTE, (ps, ticker) -> {
            ps.setInt(1, idEmpresa);
            ps.setLong(2, ids.get(ticker));
        });
        logs.registrar("carteira", "INSERT", "ATUALIZAR_CARTEIRA | resultado=SUCESSO | empresa=" + idEmpresa
                + " | tickers=" + tickers.size() + contextoArquivo(arquivo));
        System.out.printf("Carteira da empresa %d atualizada (%d tickers).%n", idEmpresa, tickers.size());
    }

    private void inserirLote(List<CotacaoImport> cotacoes, String arquivo) {
        String sql = "INSERT INTO cotacao_historico (id_tickets, data_fechamento, preco_max, preco_min, preco_adj_close) VALUES (?, ?, ?, ?, ?)"; // o mesmo SQL do seu insert atual
        Map<String, Long> existentes = carregarTickets();
        List<String> faltantes = cotacoes.stream().map(CotacaoImport::ticker).distinct().filter(t -> !existentes.containsKey(t)).toList();

        for (String faltante : faltantes) {
            criarTicker(faltante, arquivo);
        }

        Map<String, Long> ids = faltantes.isEmpty() ? existentes : carregarTickets();

        jdbcTemplate.batchUpdate(sql, cotacoes, TAMANHO_LOTE, (ps, c) -> {
            ps.setLong(1, ids.get(c.ticker()));
            ps.setDate(2, java.sql.Date.valueOf(c.dataFechamento()));
            ps.setBigDecimal(3, c.precoMax());
            ps.setBigDecimal(4, c.precoMin());
            ps.setBigDecimal(5, c.volatilidade());
        });
        logs.registrarCotacoes(cotacoes.stream()
                .map(c -> LogRepository.cotacao(c.ticker(), c.dataFechamento(), "SUCESSO") + contextoArquivo(arquivo))
                .toList());
        logs.registrar("cotacao_historico", "INSERT",
                "IMPORTAR_LOTE | resultado=SUCESSO | cotacoes=" + cotacoes.size() + contextoArquivo(arquivo));

        System.out.printf("Lote de %d inseridos! Data: %s\n", cotacoes.size(), LocalDateTime.now().format(fmt));
    }

    private void criarTicker(String ticker, String arquivo) {
        try {
            jdbcTemplate.update("insert into tickets (ticker) values (?)", ticker);
        } catch (DataAccessException e) {
            throw new FalhaCriarTicker(ticker, e);
        }
        logs.registrar("tickets", "INSERT", "INSERIR_TICKER | resultado=SUCESSO | ticker=" + ticker
                + contextoArquivo(arquivo));
    }

    private void executarImportacao(Runnable operacao, String arquivo) {
        executarImportacao(() -> {
            operacao.run();
            return null;
        }, arquivo);
    }

    private <T> T executarImportacao(Supplier<T> operacao, String arquivo) {
        try {
            return transacao.execute(status -> operacao.get());
        } catch (FalhaCriarTicker e) {
            logs.registrar("tickets", "INSERT", "INSERIR_TICKER | resultado=FALHA | ticker=" + e.ticker
                    + " | erro=" + e.getCause().getClass().getSimpleName() + contextoArquivo(arquivo));
            throw e;
        }
    }

    private static class FalhaCriarTicker extends RuntimeException {
        private final String ticker;

        private FalhaCriarTicker(String ticker, DataAccessException causa) {
            super(causa);
            this.ticker = ticker;
        }
    }

    private static String contextoArquivo(String arquivo) {
        return arquivo == null ? "" : " | arquivo=" + arquivo;
    }

    private Map<String, Long> carregarTickets() {
        Map<String, Long> mapa = new HashMap<>();
        jdbcTemplate.query("select id, ticker from tickets", rs -> {
            mapa.put(rs.getString("ticker"), rs.getLong("id"));
        });
        return mapa;
    }
}