package br.com.levylly.pedidos;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.levylly.pedidos.domain.Pedido;
import br.com.levylly.pedidos.domain.Produto;
import br.com.levylly.pedidos.domain.StatusPedido;
import br.com.levylly.pedidos.repository.PedidoRepository;
import br.com.levylly.pedidos.repository.ProdutoRepository;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Import(TestcontainersConfig.class)
@Transactional // cada teste desfaz o que gravou
class MigracaoTest {

    @Autowired ProdutoRepository produtos;
    @Autowired PedidoRepository pedidos;
    @Autowired EntityManager em;

    @Test
    void migracoesRodam() {
        assertThat(produtos.findAll())
                .extracting(Produto::getNome)
                .containsExactlyInAnyOrder("Camiseta básica", "Calça jeans", "Jaqueta corta-vento");
    }

    @Test
    void reservarNaoDeixaEstoqueNegativo() {
        long id = produtos.save(new Produto("Peça única", new BigDecimal("10.00"), 1)).getId();

        assertThat(produtos.reservar(id, 2)).isZero();
        assertThat(estoque(id)).isEqualTo(1);
        assertThat(produtos.reservar(id, 1)).isEqualTo(1);
        assertThat(estoque(id)).isZero();
    }

    @Test
    void devolverSomaAoEstoque() {
        long id = produtos.save(new Produto("Devolvida", new BigDecimal("10.00"), 1)).getId();

        produtos.devolver(id, 2);

        assertThat(estoque(id)).isEqualTo(3);
    }

    @Test
    void salvaPedidoComItensEHistorico() {
        Produto produto = produtos.findAll().getFirst();
        Pedido novo = new Pedido("tok_aprovado");
        novo.adicionarItem(produto, 2);
        pedidos.save(novo);
        em.flush();
        em.clear();

        Pedido lido = pedidos.findById(novo.getId()).orElseThrow();

        assertThat(lido.getStatus()).isEqualTo(StatusPedido.CRIADO);
        assertThat(lido.getTotal()).isEqualByComparingTo(produto.getPreco().multiply(BigDecimal.TWO));
        assertThat(lido.getItens()).hasSize(1);
        assertThat(lido.getHistorico()).extracting(h -> h.getStatus()).containsExactly(StatusPedido.CRIADO);
    }

    private int estoque(long id) {
        return produtos.findById(id).orElseThrow().getEstoque();
    }
}
