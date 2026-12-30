package br.com.levylly.pedidos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import br.com.levylly.pedidos.messaging.RabbitConfig;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class FalhaPagamentoTest extends MensageriaTest {

    @AfterEach
    void tirarGatilho() {
        banco.execute("drop function if exists falhar() cascade");
        banco.execute("drop sequence if exists falhas");
    }

    @Test
    void falhaTecnicaTentaTresVezesComEsperaCrescenteECancela() throws Exception {
        long primeiro = novoProduto(5);
        long segundo = novoProduto(5);
        List<Long> instantes = new CopyOnWriteArrayList<>();
        doAnswer(chamada -> {
            instantes.add(System.currentTimeMillis());
            return chamada.callRealMethod();
        }).when(gateway).cobrar(any(), any(), any());

        UUID id = criar("tok_falha", item(primeiro, 2) + "," + item(segundo, 3));
        esperarStatus(id, "CANCELADO");

        verify(gateway, times(3)).cobrar(eq(id), any(), any());
        verify(pagamentos, times(1)).encerrarAposFalhas(id); // passou pela DLQ
        assertThat(instantes.get(1) - instantes.get(0)).isGreaterThanOrEqualTo(900);
        assertThat(instantes.get(2) - instantes.get(1)).isGreaterThanOrEqualTo(1900);
        assertThat(estoque(primeiro)).isEqualTo(5);
        assertThat(estoque(segundo)).isEqualTo(5);
        assertThat(vezesNoHistorico(id, "CANCELADO")).isEqualTo(1);
    }

    @Test
    void cobradoMasBancoFalhaNasTresTentativasTerminaPago() throws Exception {
        recusarGravacaoDePago(3);
        long produto = novoProduto(5);

        UUID id = criar("tok_aprovado", item(produto, 2));
        esperarStatus(id, "PAGO");

        verify(gateway, times(3)).cobrar(eq(id), any(), any());
        verify(pagamentos, times(1)).encerrarAposFalhas(id);
        assertThat(gateway.cobrancasDe(id)).isEqualTo(1);
        assertThat(estoque(produto)).isEqualTo(3); // nada foi devolvido
        assertThat(vezesNoHistorico(id, "PAGO")).isEqualTo(1);
        assertThat(vezesNoHistorico(id, "CANCELADO")).isZero();
    }

    @Test
    void bancoAindaFalhandoNaDlqNaoPerdeAMensagem() throws Exception {
        recusarGravacaoDePago(7); // 3 na fila principal e mais 4 já na DLQ
        UUID id = criar("tok_aprovado", item(novoProduto(5), 1));

        esperarStatus(id, "PAGO");

        assertThat(gateway.cobrancasDe(id)).isEqualTo(1);
    }

    @Test
    void avisoRepetidoNaDlqDevolveEstoqueUmaVez() throws Exception {
        long produto = novoProduto(5);
        UUID id = criar("tok_falha", item(produto, 2));
        esperarStatus(id, "CANCELADO");

        rabbit.convertAndSend(RabbitConfig.DLX, RabbitConfig.ROTA, id.toString());

        verify(pagamentos, timeout(PRAZO.toMillis()).times(2)).encerrarAposFalhas(id);
        UUID marcador = UUID.randomUUID();
        rabbit.convertAndSend(RabbitConfig.DLX, RabbitConfig.ROTA, marcador.toString());
        verify(pagamentos, timeout(PRAZO.toMillis())).encerrarAposFalhas(marcador);
        assertThat(estoque(produto)).isEqualTo(5);
    }

    @Test
    void mensagemIlegivelEhDescartadaSemTravarAFila() throws Exception {
        rabbit.convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.ROTA, "isto-nao-e-um-id");

        UUID id = criar("tok_falha", item(novoProduto(5), 1));

        esperarStatus(id, "CANCELADO"); // a DLQ continuou andando
    }

    /** O banco recusa gravar PAGO nas primeiras {@code vezes} (a sequência não volta no rollback). */
    private void recusarGravacaoDePago(int vezes) {
        banco.execute("create sequence falhas");
        banco.execute("create function falhar() returns trigger language plpgsql as $$ begin "
                + "if new.status = 'PAGO' and nextval('falhas') <= " + vezes
                + " then raise exception 'banco caiu'; end if; return new; end $$");
        banco.execute("create trigger falhar before insert on historico_status for each row execute function falhar()");
    }
}
