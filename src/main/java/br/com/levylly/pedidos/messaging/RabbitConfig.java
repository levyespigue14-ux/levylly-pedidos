package br.com.levylly.pedidos.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "pedidos.exchange";
    public static final String FILA_PAGAMENTO = "pedidos.pagamento";
    public static final String ROTA = "pedido.criado";

    @Bean
    DirectExchange pedidosExchange() {
        return new DirectExchange(EXCHANGE);
    }

    @Bean
    Queue filaPagamento() {
        return new Queue(FILA_PAGAMENTO, true); // sobrevive a reinício do RabbitMQ
    }

    @Bean
    Binding ligacaoPagamento() {
        return BindingBuilder.bind(filaPagamento()).to(pedidosExchange()).with(ROTA);
    }
}
