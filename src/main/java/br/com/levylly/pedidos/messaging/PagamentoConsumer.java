package br.com.levylly.pedidos.messaging;

import br.com.levylly.pedidos.service.PagamentoService;
import java.util.UUID;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnBooleanProperty("pedidos.mensageria.ativa")
public class PagamentoConsumer {

    private final PagamentoService pagamentos;

    public PagamentoConsumer(PagamentoService pagamentos) {
        this.pagamentos = pagamentos;
    }

    @RabbitListener(queues = RabbitConfig.FILA_PAGAMENTO)
    void receber(String pedidoId) {
        pagamentos.processar(UUID.fromString(pedidoId));
    }
}
