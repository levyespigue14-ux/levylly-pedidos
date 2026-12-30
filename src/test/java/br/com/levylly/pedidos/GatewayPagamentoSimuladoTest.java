package br.com.levylly.pedidos;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.levylly.pedidos.payment.FalhaGatewayException;
import br.com.levylly.pedidos.payment.GatewayPagamentoSimulado;
import br.com.levylly.pedidos.payment.PagamentoRecusadoException;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class GatewayPagamentoSimuladoTest {

    private final GatewayPagamentoSimulado gateway = new GatewayPagamentoSimulado();
    private final UUID pedido = UUID.randomUUID();

    @Test
    void mesmoPedidoEhCobradoUmaVezSo() {
        cobrar("tok_aprovado");
        cobrar("tok_aprovado");

        assertThat(gateway.cobrancasDe(pedido)).isEqualTo(1);
    }

    @Test
    void recusaSeRepeteComOMesmoResultado() {
        assertThatThrownBy(() -> cobrar("tok_recusado")).isInstanceOf(PagamentoRecusadoException.class);
        assertThatThrownBy(() -> cobrar("tok_aprovado")).isInstanceOf(PagamentoRecusadoException.class);
        assertThat(gateway.cobrancasDe(pedido)).isZero();
    }

    @Test
    void falhaTecnicaNaoGuardaResultado() {
        assertThatThrownBy(() -> cobrar("tok_falha")).isInstanceOf(FalhaGatewayException.class);

        cobrar("tok_aprovado");

        assertThat(gateway.cobrancasDe(pedido)).isEqualTo(1);
    }

    private void cobrar(String token) {
        gateway.cobrar(pedido, token, BigDecimal.TEN);
    }
}
