package br.com.levylly.pedidos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import br.com.levylly.pedidos.domain.Pedido;
import br.com.levylly.pedidos.messaging.RabbitConfig;
import br.com.levylly.pedidos.repository.PedidoRepository;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

class PagamentoTest extends MensageriaTest {

    @Autowired PedidoRepository pedidos;

    @Test
    void pagamentoRepetidoPagaUmaVez() throws Exception {
        UUID id = criar("tok_aprovado", item(novoProduto(5), 1));
        esperarStatus(id, "PAGO");

        avisar(id);
        avisar(id);
        esperarConsumidorTerminar();

        verify(pagamentos, times(3)).processar(id);
        verify(gateway, times(1)).cobrar(eq(id), any(), any());
        assertThat(vezesNoHistorico(id, "PAGO")).isEqualTo(1);
    }

    @RepeatedTest(5)
    void avisosSimultaneosCobramUmaVez() throws Exception {
        Pedido pedido = new Pedido("tok_aprovado"); // sem outbox: só as duas threads mexem nele
        pedido.adicionarItem(produtos.findById(novoProduto(5)).orElseThrow(), 1);
        UUID id = pedidos.save(pedido).getId();
        doAnswer(chamada -> {
            Thread.sleep(300); // cobrança lenta, para as duas threads se encontrarem
            return chamada.callRealMethod();
        }).when(gateway).cobrar(eq(id), any(), any());

        var largada = new CyclicBarrier(2);
        try (var threads = Executors.newFixedThreadPool(2)) {
            Future<?> a = threads.submit(() -> { largada.await(); pagamentos.processar(id); return null; });
            Future<?> b = threads.submit(() -> { largada.await(); pagamentos.processar(id); return null; });
            a.get();
            b.get();
        }

        verify(gateway, times(1)).cobrar(eq(id), any(), any());
        assertThat(vezesNoHistorico(id, "PAGO")).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"tok_recusado", "tok_qualquer_coisa"})
    void recusadoCancelaNaHoraSemTentarDeNovo(String token) throws Exception {
        long primeiro = novoProduto(5);
        long segundo = novoProduto(5);

        UUID id = criar(token, item(primeiro, 2) + "," + item(segundo, 3));
        esperarStatus(id, "CANCELADO");
        esperarConsumidorTerminar();

        verify(gateway, times(1)).cobrar(eq(id), any(), any());
        assertThat(estoque(primeiro)).isEqualTo(5);
        assertThat(estoque(segundo)).isEqualTo(5);
        assertThat(vezesNoHistorico(id, "CANCELADO")).isEqualTo(1);

        avisar(id); // aviso repetido de um pedido cancelado não devolve o estoque de novo
        esperarConsumidorTerminar();
        assertThat(estoque(primeiro)).isEqualTo(5);
    }

    @Test
    void bancoFalhaDepoisDaCobranca() throws Exception {
        // Gatilho: recusa o PAGO só na primeira vez (a sequência não volta no rollback).
        banco.execute("create sequence falha_uma_vez");
        banco.execute("create function falhar() returns trigger language plpgsql as $$ begin "
                + "if new.status = 'PAGO' and nextval('falha_uma_vez') = 1 then raise exception 'banco caiu'; end if; "
                + "return new; end $$");
        banco.execute("create trigger falhar before insert on historico_status for each row execute function falhar()");
        try {
            UUID id = criar("tok_aprovado", item(novoProduto(5), 1));
            esperarStatus(id, "PAGO");

            verify(gateway, times(2)).cobrar(eq(id), any(), any());
            assertThat(gateway.cobrancasDe(id)).isEqualTo(1);
            assertThat(vezesNoHistorico(id, "PAGO")).isEqualTo(1);
        } finally {
            banco.execute("drop function falhar() cascade");
            banco.execute("drop sequence falha_uma_vez");
        }
    }

    private void avisar(UUID id) {
        rabbit.convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.ROTA, id.toString());
    }

    /** O consumidor atende um por vez: quando chegar neste aviso, os anteriores já acabaram. */
    private void esperarConsumidorTerminar() {
        UUID marcador = UUID.randomUUID();
        avisar(marcador);
        verify(pagamentos, timeout(PRAZO.toMillis())).processar(marcador);
    }
}
