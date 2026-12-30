package br.com.levylly.pedidos.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.time.Instant;
import java.util.UUID;

/** Evento esperando para ir ao RabbitMQ. {@code enviadoEm} vazio = ainda não foi. */
@Entity
public class Outbox {

    @Id
    private UUID id;
    private UUID pedidoId;
    private Instant criadoEm;
    private Instant enviadoEm;

    protected Outbox() {
    }

    public Outbox(UUID pedidoId) {
        this.id = UUID.randomUUID();
        this.pedidoId = pedidoId;
        this.criadoEm = Instant.now();
    }

    public void marcarEnviado() { enviadoEm = Instant.now(); }

    public UUID getId() { return id; }
    public UUID getPedidoId() { return pedidoId; }
    public Instant getEnviadoEm() { return enviadoEm; }
}
