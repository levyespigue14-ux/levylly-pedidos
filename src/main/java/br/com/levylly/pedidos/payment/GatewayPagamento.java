package br.com.levylly.pedidos.payment;

import java.math.BigDecimal;
import java.util.UUID;

public interface GatewayPagamento {

    /**
     * O pedidoId é a chave de idempotência: cobrar o mesmo pedido de novo
     * devolve o mesmo resultado, sem segunda cobrança.
     *
     * @throws PagamentoRecusadoException resposta definitiva, não adianta tentar de novo
     * @throws FalhaGatewayException      falha técnica, vale tentar de novo
     */
    void cobrar(UUID pedidoId, String token, BigDecimal valor);

    /** Consulta, sem cobrar nada: este pedido já foi cobrado? */
    boolean foiCobrado(UUID pedidoId);
}
