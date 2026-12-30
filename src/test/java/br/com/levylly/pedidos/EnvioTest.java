package br.com.levylly.pedidos;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.levylly.pedidos.service.PagamentoService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Mensageria desligada: o pagamento é chamado direto, para controlar o status. */
class EnvioTest extends ApiTest {

    @Autowired PagamentoService pagamentos;

    @Test
    void enviaPedidoPago() throws Exception {
        String id = criar("tok_aprovado");
        pagamentos.processar(UUID.fromString(id));

        var resposta = enviar(id);

        assertThat(resposta.statusCode()).isEqualTo(200);
        assertThat(json(resposta).get("status").asString()).isEqualTo("ENVIADO");
        assertThat(json(resposta).get("historico").size()).isEqualTo(3);
        assertThat(enviar(id).statusCode()).isEqualTo(409); // já enviado
    }

    @Test
    void naoEnviaPedidoNaoPago() throws Exception {
        String criado = criar("tok_aprovado");
        String cancelado = criar("tok_recusado");
        pagamentos.processar(UUID.fromString(cancelado));

        assertThat(enviar(criado).statusCode()).isEqualTo(409);
        assertThat(enviar(cancelado).statusCode()).isEqualTo(409);
        assertThat(enviar(UUID.randomUUID().toString()).statusCode()).isEqualTo(404);
    }

    private String criar(String token) throws Exception {
        var resposta = post(pedido(item(novoProduto(5), 1)).replace("tok_aprovado", token));
        return json(resposta).get("id").asString();
    }

    private java.net.http.HttpResponse<String> enviar(String id) throws Exception {
        return postVazio("/pedidos/" + id + "/enviar");
    }
}
