package br.com.levylly.pedidos.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.Instant;

@Entity
public class HistoricoStatus {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Enumerated(EnumType.STRING)
    private StatusPedido status;
    private Instant em;

    protected HistoricoStatus() {
    }

    HistoricoStatus(StatusPedido status) {
        this.status = status;
        this.em = Instant.now();
    }

    public StatusPedido getStatus() { return status; }
    public Instant getEm() { return em; }
}
