package br.com.levylly.pedidos.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
public class Pedido {

    @Id
    private UUID id;
    @Enumerated(EnumType.STRING)
    private StatusPedido status;
    private String tokenPagamento;
    private BigDecimal total;
    private Instant criadoEm;

    @OneToMany(cascade = CascadeType.ALL)
    @JoinColumn(name = "pedido_id", nullable = false, updatable = false)
    private List<ItemPedido> itens = new ArrayList<>();

    @OneToMany(cascade = CascadeType.ALL)
    @JoinColumn(name = "pedido_id", nullable = false, updatable = false)
    @OrderBy("id")
    private List<HistoricoStatus> historico = new ArrayList<>();

    protected Pedido() {
    }

    public Pedido(String tokenPagamento) {
        this.id = UUID.randomUUID();
        this.tokenPagamento = tokenPagamento;
        this.total = BigDecimal.ZERO;
        this.criadoEm = Instant.now();
        mudarStatus(StatusPedido.CRIADO);
    }

    /** O preço é copiado do produto: mudar o preço depois não altera pedidos antigos. */
    public void adicionarItem(Produto produto, int quantidade) {
        itens.add(new ItemPedido(produto.getId(), quantidade, produto.getPreco()));
        total = total.add(produto.getPreco().multiply(BigDecimal.valueOf(quantidade)));
    }

    public void pagar() { mudarStatus(StatusPedido.PAGO); }

    public void enviar() { mudarStatus(StatusPedido.ENVIADO); }

    public void cancelar() { mudarStatus(StatusPedido.CANCELADO); }

    private void mudarStatus(StatusPedido novo) {
        status = novo;
        historico.add(new HistoricoStatus(novo));
    }

    public UUID getId() { return id; }
    public StatusPedido getStatus() { return status; }
    public String getTokenPagamento() { return tokenPagamento; }
    public BigDecimal getTotal() { return total; }
    public Instant getCriadoEm() { return criadoEm; }
    public List<ItemPedido> getItens() { return itens; }
    public List<HistoricoStatus> getHistorico() { return historico; }
}
