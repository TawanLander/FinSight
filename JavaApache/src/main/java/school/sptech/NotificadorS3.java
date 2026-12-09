package school.sptech;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

final class NotificadorS3 {
    private static final int MAX_ITENS = 20;
    private static final int MAX_TEXTO = 200;

    private record Importada(String arquivo, int cotacoes) {}

    private record Falha(String arquivo, String mensagem) {}

    private static final class Resumo {
        private final List<Importada> importadas = new ArrayList<>();
        private final List<Falha> falhas = new ArrayList<>();
        private int ignoradas;
    }

    private final Map<Integer, Resumo> porUsuario = new TreeMap<>();
    private final String urlBase;
    private final String token;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    NotificadorS3(String urlBase, String token) {
        this.urlBase = urlBase == null ? "" : urlBase.trim().replaceAll("/+$", "");
        this.token = token == null ? "" : token.trim();
    }

    boolean ativo() {
        return !urlBase.isEmpty() && !token.isEmpty();
    }

    void registrarImportada(int usuarioId, String arquivo, int cotacoes) {
        resumo(usuarioId).importadas.add(new Importada(arquivo, cotacoes));
    }

    void registrarIgnorada(int usuarioId) {
        resumo(usuarioId).ignoradas++;
    }

    void registrarFalha(int usuarioId, String arquivo, String mensagem) {
        resumo(usuarioId).falhas.add(new Falha(arquivo, mensagem));
    }

    void enviar() {
        if (!ativo()) {
            System.out.println("Aviso ao Slack desativado (S3_NOTIFY_URL/NOTIFY_TOKEN não configurados).");
            return;
        }

        porUsuario.forEach((usuarioId, resumo) -> {
            if (resumo.importadas.isEmpty() && resumo.falhas.isEmpty()) {
                return;
            }
            try {
                var requisicao = HttpRequest.newBuilder(URI.create(urlBase + "/interno/importacao"))
                        .timeout(Duration.ofSeconds(5))
                        .header("Content-Type", "application/json")
                        .header("X-Internal-Token", token)
                        .POST(HttpRequest.BodyPublishers.ofString(json(usuarioId, resumo)))
                        .build();
                var resposta = http.send(requisicao, HttpResponse.BodyHandlers.discarding());
                if (resposta.statusCode() / 100 == 2) {
                    System.out.println("Aviso enviado ao serviço S3 para o usuário " + usuarioId + ".");
                } else {
                    System.err.println("Aviso do usuário " + usuarioId + " recusado pelo serviço S3: HTTP "
                            + resposta.statusCode());
                }
            } catch (InterruptedException erro) {
                Thread.currentThread().interrupt();
                System.err.println("Aviso interrompido para o usuário " + usuarioId);
            } catch (IOException | RuntimeException erro) {
                System.err.println("Falha ao avisar o serviço S3 (usuário " + usuarioId + "): "
                        + erro.getClass().getSimpleName());
            }
        });
    }

    private Resumo resumo(int usuarioId) {
        return porUsuario.computeIfAbsent(usuarioId, id -> new Resumo());
    }

    private static String json(int usuarioId, Resumo resumo) {
        var sb = new StringBuilder("{\"userId\":").append(usuarioId).append(",\"imported\":[");
        for (int i = 0; i < Math.min(resumo.importadas.size(), MAX_ITENS); i++) {
            var item = resumo.importadas.get(i);
            sb.append(i == 0 ? "" : ",")
                    .append("{\"fileName\":").append(texto(item.arquivo()))
                    .append(",\"quotes\":").append(item.cotacoes()).append('}');
        }
        sb.append("],\"skipped\":").append(resumo.ignoradas).append(",\"failures\":[");
        for (int i = 0; i < Math.min(resumo.falhas.size(), MAX_ITENS); i++) {
            var item = resumo.falhas.get(i);
            sb.append(i == 0 ? "" : ",")
                    .append("{\"fileName\":").append(texto(item.arquivo()))
                    .append(",\"message\":").append(texto(item.mensagem())).append('}');
        }
        return sb.append("]}").toString();
    }

    private static String texto(String valor) {
        String t = valor == null ? "" : valor;
        if (t.codePointCount(0, t.length()) > MAX_TEXTO) {
            t = t.substring(0, t.offsetByCodePoints(0, MAX_TEXTO));
        }
        var sb = new StringBuilder("\"");
        for (char c : t.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }
}
