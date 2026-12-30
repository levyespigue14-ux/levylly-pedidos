package br.com.levylly.pedidos.repository;

import br.com.levylly.pedidos.domain.Outbox;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OutboxRepository extends JpaRepository<Outbox, UUID> {
}
