package br.com.levylly.pedidos.messaging;

import br.com.levylly.pedidos.service.PagamentoService;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnBooleanProperty("pedidos.mensageria.ativa")
public class PagamentoConsumer {

    private static final Logger LOG = LoggerFactory.getLogger(PagamentoConsumer.class);

    private final PagamentoService pagamentos;

    public PagamentoConsumer(PagamentoService pagamentos) {
        this.pagamentos = pagamentos;
    }

    @RabbitListener(queues = RabbitConfig.FILA_PAGAMENTO)
    void receber(String mensagem) {
        ler(mensagem).ifPresent(pagamentos::processar);
    }

    /** Chegou aqui depois de 3 falhas técnicas. */
    @RabbitListener(queues = RabbitConfig.FILA_DLQ, containerFactory = "dlqContainerFactory")
    void receberDaDlq(String mensagem) {
        ler(mensagem).ifPresent(pagamentos::encerrarAposFalhas);
    }

    /** Mensagem que não é um id nunca vai dar certo: descarta em vez de repetir para sempre. */
    private Optional<UUID> ler(String mensagem) {
        try {
            return Optional.of(UUID.fromString(mensagem));
        } catch (IllegalArgumentException e) {
            LOG.error("Mensagem ignorada, não é um id de pedido: {}", mensagem);
            return Optional.empty();
        }
    }
}
