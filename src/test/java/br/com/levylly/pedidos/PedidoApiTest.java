package br.com.levylly.pedidos;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class PedidoApiTest extends ApiTest {

    @Test
    void criaPedidoValido() throws Exception {
        long produto = novoProduto(5);

        var resposta = post(pedido(item(produto, 2)));

        assertThat(resposta.statusCode()).isEqualTo(201);
        String id = json(resposta).get("id").asString();
        assertThat(resposta.headers().firstValue("Location")).hasValueSatisfying(l -> assertThat(l).endsWith("/pedidos/" + id));
        assertThat(estoque(produto)).isEqualTo(3);
        assertThat(banco.queryForObject(
                "select count(*) from outbox where pedido_id = ? and enviado_em is null", Integer.class, UUID.fromString(id)))
                .isEqualTo(1);

        var consulta = get("/pedidos/" + id);
        assertThat(consulta.statusCode()).isEqualTo(200);
        var corpo = json(consulta);
        assertThat(corpo.get("status").asString()).isEqualTo("CRIADO");
        assertThat(corpo.get("total").asDouble()).isEqualTo(20.0);
        assertThat(corpo.get("itens").size()).isEqualTo(1);
        assertThat(corpo.get("historico").get(0).get("status").asString()).isEqualTo("CRIADO");
        assertThat(consulta.body()).doesNotContain("tok_aprovado");
    }

    @Test
    void itemSemEstoqueNaoReservaNada() throws Exception {
        long comEstoque = novoProduto(5);
        long semEstoque = novoProduto(0);

        var resposta = post(pedido(item(comEstoque, 1) + "," + item(semEstoque, 1)));

        assertThat(resposta.statusCode()).isEqualTo(409);
        assertThat(estoque(comEstoque)).isEqualTo(5);
        assertThat(estoque(semEstoque)).isZero();
    }

    @Test
    void produtoRepetidoSomaQuantidades() throws Exception {
        long produto = novoProduto(5);

        var resposta = post(pedido(item(produto, 1) + "," + item(produto, 2)));

        assertThat(resposta.statusCode()).isEqualTo(201);
        assertThat(json(resposta).get("itens").size()).isEqualTo(1);
        assertThat(json(resposta).get("itens").get(0).get("quantidade").asInt()).isEqualTo(3);
        assertThat(estoque(produto)).isEqualTo(2);
    }

    @Test
    void entradaInvalida() throws Exception {
        long produto = novoProduto(5);

        assertThat(post(pedido("")).statusCode()).isEqualTo(400);
        assertThat(post(pedido(item(produto, 0))).statusCode()).isEqualTo(400);
        assertThat(post(pedido("null")).statusCode()).isEqualTo(400);
        assertThat(post(pedido(item(produto, 1)).replace("tok_aprovado", " ")).statusCode()).isEqualTo(400);
        assertThat(post("isto não é json").statusCode()).isEqualTo(400);
        assertThat(get("/pedidos/abc").statusCode()).isEqualTo(400);
        assertThat(estoque(produto)).isEqualTo(5);
    }

    @Test
    void inexistente() throws Exception {
        long produto = novoProduto(5);

        assertThat(post(pedido(item(produto, 1) + "," + item(999_999, 1))).statusCode()).isEqualTo(404);
        assertThat(get("/pedidos/" + UUID.randomUUID()).statusCode()).isEqualTo(404);
        assertThat(estoque(produto)).isEqualTo(5);
    }
}
