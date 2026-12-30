package br.com.levylly.pedidos;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.RepeatedTest;

class EstoqueConcorrenteTest extends ApiTest {

    /** Repetido porque uma corrida pode passar por sorte numa execução só. */
    @RepeatedTest(50)
    void duasComprasDaUltimaPeca() throws Exception {
        long produto = novoProduto(1);
        var largada = new CyclicBarrier(2);
        Callable<Integer> comprar = () -> {
            largada.await(); // as duas saem juntas
            return post(pedido(item(produto, 1))).statusCode();
        };

        try (var threads = Executors.newFixedThreadPool(2)) {
            var a = threads.submit(comprar);
            var b = threads.submit(comprar);

            assertThat(new int[] {a.get(), b.get()}).containsExactlyInAnyOrder(201, 409);
        }
        assertThat(estoque(produto)).isZero();
        assertThat(banco.queryForObject("select count(*) from item_pedido where produto_id = ?", Integer.class, produto))
                .isEqualTo(1);
    }
}
