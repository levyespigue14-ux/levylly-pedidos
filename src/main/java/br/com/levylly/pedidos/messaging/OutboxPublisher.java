package br.com.levylly.pedidos.messaging;

import br.com.levylly.pedidos.domain.Outbox;
import br.com.levylly.pedidos.repository.OutboxRepository;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;

/**
 * Leva ao RabbitMQ os eventos gravados no banco. Pode entregar o mesmo evento
 * duas vezes (se cair entre publicar e gravar); o consumidor aguenta isso.
 */
@Configuration
@EnableScheduling
@ConditionalOnBooleanProperty("pedidos.mensageria.ativa")
public class OutboxPublisher {

    private static final Logger LOG = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxRepository outbox;
    private final RabbitTemplate rabbit;

    public OutboxPublisher(OutboxRepository outbox, RabbitTemplate rabbit) {
        this.outbox = outbox;
        this.rabbit = rabbit;
    }

    @Scheduled(fixedDelayString = "1s")
    @Transactional
    public void publicarPendentes() {
        for (Outbox evento : outbox.pendentes()) {
            try {
                if (publicar(evento)) {
                    evento.marcarEnviado();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                LOG.warn("RabbitMQ indisponível; o evento continua no banco: {}", e.getMessage());
                return;
            }
        }
    }

    private boolean publicar(Outbox evento) throws Exception {
        var correlacao = new CorrelationData(evento.getId().toString());
        rabbit.convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.ROTA, evento.getPedidoId().toString(), correlacao);
        var confirmacao = correlacao.getFuture().get(5, TimeUnit.SECONDS);
        // Sem fila de destino, o RabbitMQ confirma mas devolve a mensagem.
        return confirmacao.ack() && correlacao.getReturned() == null;
    }
}
