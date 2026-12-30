package br.com.levylly.pedidos.service;

import br.com.levylly.pedidos.domain.ItemPedido;
import br.com.levylly.pedidos.domain.StatusPedido;
import br.com.levylly.pedidos.repository.PedidoRepository;
import br.com.levylly.pedidos.repository.ProdutoRepository;
import java.util.Comparator;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CancelamentoService {

    private final PedidoRepository pedidos;
    private final ProdutoRepository produtos;

    public CancelamentoService(PedidoRepository pedidos, ProdutoRepository produtos) {
        this.pedidos = pedidos;
        this.produtos = produtos;
    }

    /** Só cancela pedido CRIADO, então chamar duas vezes devolve o estoque uma vez só. */
    @Transactional
    public void cancelar(UUID pedidoId) {
        pedidos.travar(pedidoId)
                .filter(pedido -> pedido.getStatus() == StatusPedido.CRIADO)
                .ifPresent(pedido -> {
                    // Copia antes: devolver() grava o que falta e limpa a memória do JPA.
                    // Ordem por produto, a mesma da reserva, para não dar deadlock.
                    var itens = pedido.getItens().stream()
                            .sorted(Comparator.comparing(ItemPedido::getProdutoId))
                            .toList();
                    pedido.cancelar();
                    itens.forEach(item -> produtos.devolver(item.getProdutoId(), item.getQuantidade()));
                });
    }
}
