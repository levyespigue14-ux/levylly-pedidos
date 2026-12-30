package br.com.levylly.pedidos.service;

import br.com.levylly.pedidos.domain.Outbox;
import br.com.levylly.pedidos.domain.Pedido;
import br.com.levylly.pedidos.domain.Produto;
import br.com.levylly.pedidos.domain.StatusPedido;
import br.com.levylly.pedidos.repository.OutboxRepository;
import br.com.levylly.pedidos.repository.PedidoRepository;
import br.com.levylly.pedidos.repository.ProdutoRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PedidoService {

    private final ProdutoRepository produtos;
    private final PedidoRepository pedidos;
    private final OutboxRepository outbox;

    public PedidoService(ProdutoRepository produtos, PedidoRepository pedidos, OutboxRepository outbox) {
        this.produtos = produtos;
        this.pedidos = pedidos;
        this.outbox = outbox;
    }

    /** Uma transação só: estoque, pedido, itens, histórico e outbox entram juntos ou nenhum entra. */
    @Transactional
    public UUID criar(NovoPedido novo) {
        // Soma repetidos e ordena por id: todos travam os produtos na mesma ordem, sem deadlock.
        Map<Long, Integer> quantidades = new TreeMap<>();
        novo.itens().forEach(i -> quantidades.merge(i.produtoId(), i.quantidade(), Integer::sum));

        record Reserva(Produto produto, int quantidade) {
        }
        List<Reserva> reservas = new ArrayList<>();
        quantidades.forEach((produtoId, quantidade) -> {
            Produto produto = produtos.findById(produtoId)
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Produto não existe: " + produtoId));
            if (produtos.reservar(produtoId, quantidade) == 0) {
                throw new EstoqueInsuficienteException(produtoId);
            }
            reservas.add(new Reserva(produto, quantidade));
        });

        // O pedido só é montado depois das reservas, porque reservar() limpa a memória do JPA.
        Pedido pedido = new Pedido(novo.tokenPagamento());
        reservas.forEach(r -> pedido.adicionarItem(r.produto(), r.quantidade()));
        pedidos.save(pedido);
        outbox.save(new Outbox(pedido.getId()));
        return pedido.getId();
    }

    @Transactional
    public void enviar(UUID id) {
        Pedido pedido = pedidos.travar(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pedido não existe: " + id));
        if (pedido.getStatus() != StatusPedido.PAGO) {
            throw new StatusInvalidoException("Só pedido PAGO pode ser enviado; este está " + pedido.getStatus());
        }
        pedido.enviar();
    }

    @Transactional(readOnly = true)
    public PedidoDetalhe buscar(UUID id) {
        return pedidos.findById(id)
                .map(PedidoDetalhe::de)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Pedido não existe: " + id));
    }
}
