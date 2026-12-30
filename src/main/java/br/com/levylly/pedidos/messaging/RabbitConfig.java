package br.com.levylly.pedidos.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.retry.ImmediateRequeueMessageRecoverer;
import org.springframework.boot.rabbitmq.autoconfigure.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "pedidos.exchange";
    public static final String FILA_PAGAMENTO = "pedidos.pagamento";
    public static final String ROTA = "pedido.criado";
    public static final String DLX = "pedidos.dlx";
    public static final String FILA_DLQ = "pedidos.pagamento.dlq";

    @Bean
    DirectExchange pedidosExchange() {
        return new DirectExchange(EXCHANGE);
    }

    @Bean
    Queue filaPagamento() {
        // durable: sobrevive a reinício. Esgotadas as tentativas, a mensagem vai para a DLX.
        return QueueBuilder.durable(FILA_PAGAMENTO).deadLetterExchange(DLX).deadLetterRoutingKey(ROTA).build();
    }

    @Bean
    Binding ligacaoPagamento() {
        return BindingBuilder.bind(filaPagamento()).to(pedidosExchange()).with(ROTA);
    }

    @Bean
    DirectExchange pedidosDlx() {
        return new DirectExchange(DLX);
    }

    @Bean
    Queue filaDlq() {
        return new Queue(FILA_DLQ, true);
    }

    @Bean
    Binding ligacaoDlq() {
        return BindingBuilder.bind(filaDlq()).to(pedidosDlx()).with(ROTA);
    }

    /**
     * A DLQ não tem outra fila atrás dela: se o banco ou o gateway ainda estiverem fora,
     * espera cada vez mais e devolve a mensagem à própria fila, para não perdê-la.
     */
    @Bean
    SimpleRabbitListenerContainerFactory dlqContainerFactory(
            SimpleRabbitListenerContainerFactoryConfigurer configurer, ConnectionFactory connectionFactory) {
        var factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);
        factory.setDefaultRequeueRejected(true);
        factory.setAdviceChain(RetryInterceptorBuilder.stateless()
                .maxRetries(2)
                .backOffOptions(1000, 2.0, 10000)
                .recoverer(new ImmediateRequeueMessageRecoverer())
                .build());
        return factory;
    }
}
