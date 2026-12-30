package br.com.levylly.pedidos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import br.com.levylly.pedidos.messaging.RabbitConfig;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Binding;
import org.springframework.beans.factory.annotation.Autowired;
import org.testcontainers.rabbitmq.RabbitMQContainer;

class OutboxTest extends MensageriaTest {

    @Autowired RabbitMQContainer container;
    @Autowired AmqpAdmin admin;
    @Autowired Binding binding;

    @Test
    void eventoNaoSePerdeComRabbitFora() throws Exception {
        long produto = novoProduto(5);
        container.execInContainer("rabbitmqctl", "stop_app");
        java.util.UUID id;
        try {
            id = criar("tok_aprovado", item(produto, 1)); // 201 mesmo sem RabbitMQ

            await().during(Duration.ofSeconds(4)).atMost(PRAZO).until(() -> !enviado(id));
            assertThat(status(id)).isEqualTo("CRIADO");
        } finally {
            container.execInContainer("rabbitmqctl", "start_app");
        }

        esperarStatus(id, "PAGO");
        assertThat(enviado(id)).isTrue();
    }

    @Test
    void mensagemSemDestinoNaoContaComoEnviada() throws Exception {
        long produto = novoProduto(5);
        admin.removeBinding(binding); // o RabbitMQ aceita, mas não tem fila para entregar
        java.util.UUID id;
        try {
            id = criar("tok_aprovado", item(produto, 1));

            await().during(Duration.ofSeconds(4)).atMost(PRAZO).until(() -> !enviado(id));
        } finally {
            admin.declareBinding(binding);
        }

        esperarStatus(id, "PAGO");
        assertThat(enviado(id)).isTrue();
        assertThat(binding.getRoutingKey()).isEqualTo(RabbitConfig.ROTA);
    }
}
