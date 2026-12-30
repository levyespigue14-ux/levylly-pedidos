package br.com.levylly.pedidos.service;

import br.com.levylly.pedidos.domain.StatusPedido;
import br.com.levylly.pedidos.payment.GatewayPagamento;
import br.com.levylly.pedidos.payment.PagamentoRecusadoException;
import br.com.levylly.pedidos.repository.PedidoRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PagamentoService {

    private final PedidoRepository pedidos;
    private final GatewayPagamento gateway;
    private final CancelamentoService cancelamento;

    public PagamentoService(PedidoRepository pedidos, GatewayPagamento gateway, CancelamentoService cancelamento) {
        this.pedidos = pedidos;
        this.gateway = gateway;
        this.cancelamento = cancelamento;
    }

    /**
     * Idempotente: trava o pedido e só cobra se ainda estiver CRIADO.
     * Falha técnica sobe como exceção, desfaz a transação e a mensagem volta.
     */
    @Transactional
    public void processar(UUID pedidoId) {
        var pedido = pedidos.travar(pedidoId).orElse(null);
        if (pedido == null || pedido.getStatus() != StatusPedido.CRIADO) {
            return;
        }
        try {
            gateway.cobrar(pedidoId, pedido.getTokenPagamento(), pedido.getTotal());
            pedido.pagar();
        } catch (PagamentoRecusadoException recusado) {
            cancelamento.cancelar(pedidoId);
        }
    }

    /**
     * Fim da linha para quem falhou 3 vezes. Antes de cancelar, pergunta ao gateway:
     * a cobrança pode ter passado e só a gravação no banco ter falhado.
     */
    @Transactional
    public void encerrarAposFalhas(UUID pedidoId) {
        var pedido = pedidos.travar(pedidoId).orElse(null);
        if (pedido == null || pedido.getStatus() != StatusPedido.CRIADO) {
            return;
        }
        if (gateway.foiCobrado(pedidoId)) {
            pedido.pagar();
        } else {
            cancelamento.cancelar(pedidoId);
        }
    }
}
