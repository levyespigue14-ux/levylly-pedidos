package br.com.levylly.pedidos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import br.com.levylly.pedidos.payment.GatewayPagamentoSimulado;
import br.com.levylly.pedidos.service.PagamentoService;
import java.time.Duration;
import java.util.UUID;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** Base dos testes que ligam o outbox e o consumidor. */
@TestPropertySource(properties = "pedidos.mensageria.ativa=true")
abstract class MensageriaTest extends ApiTest {

    static final Duration PRAZO = Duration.ofSeconds(60);

    @Autowired RabbitTemplate rabbit;
    @MockitoSpyBean GatewayPagamentoSimulado gateway;
    @MockitoSpyBean PagamentoService pagamentos;

    UUID criar(String token, String itens) throws Exception {
        var resposta = post(pedido(itens).replace("tok_aprovado", token));
        assertThat(resposta.statusCode()).isEqualTo(201);
        return UUID.fromString(json(resposta).get("id").asString());
    }

    void esperarStatus(UUID id, String status) {
        await().atMost(PRAZO).untilAsserted(() -> assertThat(status(id)).isEqualTo(status));
    }

    String status(UUID id) {
        return banco.queryForObject("select status from pedido where id = ?", String.class, id);
    }

    int vezesNoHistorico(UUID id, String status) {
        return banco.queryForObject(
                "select count(*) from historico_status where pedido_id = ? and status = ?", Integer.class, id, status);
    }

    boolean enviado(UUID id) {
        return banco.queryForObject(
                "select enviado_em is not null from outbox where pedido_id = ?", Boolean.class, id);
    }
}
