package br.com.levylly.pedidos.payment;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Faz o papel de um serviço externo: tok_aprovado aprova, tok_falha dá falha
 * técnica e qualquer outro token é recusado. Guarda os resultados em memória,
 * então um rollback no nosso banco não desfaz a cobrança (como na vida real).
 */
@Component
public class GatewayPagamentoSimulado implements GatewayPagamento {

    private final Map<UUID, Boolean> resultados = new ConcurrentHashMap<>();

    @Override
    public void cobrar(UUID pedidoId, String token, BigDecimal valor) {
        Boolean aprovado = resultados.get(pedidoId);
        if (aprovado == null) {
            if ("tok_falha".equals(token)) {
                throw new FalhaGatewayException();
            }
            aprovado = resultados.computeIfAbsent(pedidoId, id -> "tok_aprovado".equals(token));
        }
        if (!aprovado) {
            throw new PagamentoRecusadoException();
        }
    }

    @Override
    public boolean foiCobrado(UUID pedidoId) {
        return cobrancasDe(pedidoId) > 0;
    }

    /** O "extrato" do serviço simulado: quantas cobranças o pedido tem (0 ou 1). */
    public int cobrancasDe(UUID pedidoId) {
        return Boolean.TRUE.equals(resultados.get(pedidoId)) ? 1 : 0;
    }
}
