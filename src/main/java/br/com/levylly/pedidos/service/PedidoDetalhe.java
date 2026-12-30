package br.com.levylly.pedidos.service;

import br.com.levylly.pedidos.domain.Pedido;
import br.com.levylly.pedidos.domain.StatusPedido;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** O que a API devolve. O token de pagamento fica de fora. */
public record PedidoDetalhe(UUID id, StatusPedido status, BigDecimal total, Instant criadoEm,
        List<Item> itens, List<Passo> historico) {

    public record Item(Long produtoId, int quantidade, BigDecimal precoUnitario) {
    }

    public record Passo(StatusPedido status, Instant em) {
    }

    static PedidoDetalhe de(Pedido pedido) {
        return new PedidoDetalhe(pedido.getId(), pedido.getStatus(), pedido.getTotal(), pedido.getCriadoEm(),
                pedido.getItens().stream()
                        .map(i -> new Item(i.getProdutoId(), i.getQuantidade(), i.getPrecoUnitario())).toList(),
                pedido.getHistorico().stream().map(h -> new Passo(h.getStatus(), h.getEm())).toList());
    }
}
