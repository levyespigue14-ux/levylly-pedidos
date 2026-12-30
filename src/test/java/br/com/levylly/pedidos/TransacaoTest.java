package br.com.levylly.pedidos;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TransacaoTest extends ApiTest {

    /**
     * Um gatilho faz o próprio banco recusar a gravação numa das tabelas, no meio
     * da criação do pedido (o estoque já foi baixado). Nada pode sobrar.
     */
    @ParameterizedTest
    @ValueSource(strings = {"pedido", "item_pedido", "historico_status", "outbox"})
    void falhaNoMeioDesfazTudo(String tabela) throws Exception {
        long primeiro = novoProduto(5);
        long segundo = novoProduto(5);
        var antes = contagens();

        banco.execute("create function quebrar() returns trigger language plpgsql as "
                + "$$ begin raise exception 'falha de teste'; end $$");
        try {
            banco.execute("create trigger quebrar before insert on " + tabela
                    + " for each row execute function quebrar()");

            var resposta = post(pedido(item(primeiro, 2) + "," + item(segundo, 3)));

            assertThat(resposta.statusCode()).isEqualTo(500);
        } finally {
            banco.execute("drop function quebrar() cascade");
        }
        assertThat(estoque(primeiro)).isEqualTo(5);
        assertThat(estoque(segundo)).isEqualTo(5);
        assertThat(contagens()).isEqualTo(antes);
    }

    private String contagens() {
        return banco.queryForObject("select concat_ws(',', (select count(*) from pedido), "
                + "(select count(*) from item_pedido), (select count(*) from historico_status), "
                + "(select count(*) from outbox))", String.class);
    }
}
