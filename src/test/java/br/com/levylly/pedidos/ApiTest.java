package br.com.levylly.pedidos;

import br.com.levylly.pedidos.domain.Produto;
import br.com.levylly.pedidos.repository.ProdutoRepository;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Base dos testes que chamam a API por HTTP, como um cliente de verdade. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfig.class)
abstract class ApiTest {

    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Value("${local.server.port}") int porta;
    @Autowired ProdutoRepository produtos;
    @Autowired JdbcTemplate banco;

    long novoProduto(int estoque) {
        return produtos.save(new Produto("Teste", new BigDecimal("10.00"), estoque)).getId();
    }

    int estoque(long produtoId) {
        return produtos.findById(produtoId).orElseThrow().getEstoque();
    }

    static String pedido(String itens) {
        return "{\"tokenPagamento\":\"tok_aprovado\",\"itens\":[" + itens + "]}";
    }

    static String item(long produtoId, int quantidade) {
        return "{\"produtoId\":" + produtoId + ",\"quantidade\":" + quantidade + "}";
    }

    HttpResponse<String> post(String corpo) throws Exception {
        return enviar(requisicao("/pedidos")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(corpo)));
    }

    HttpResponse<String> postVazio(String caminho) throws Exception {
        return enviar(requisicao(caminho).POST(HttpRequest.BodyPublishers.noBody()));
    }

    HttpResponse<String> get(String caminho) throws Exception {
        return enviar(requisicao(caminho));
    }

    static JsonNode json(HttpResponse<String> resposta) {
        return JSON.readTree(resposta.body());
    }

    private HttpRequest.Builder requisicao(String caminho) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + porta + caminho));
    }

    private static HttpResponse<String> enviar(HttpRequest.Builder requisicao) throws Exception {
        return HTTP.send(requisicao.build(), HttpResponse.BodyHandlers.ofString());
    }
}
