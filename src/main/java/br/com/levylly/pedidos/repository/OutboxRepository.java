package br.com.levylly.pedidos.repository;

import br.com.levylly.pedidos.domain.Outbox;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface OutboxRepository extends JpaRepository<Outbox, UUID> {

    /** SKIP LOCKED: se houver duas aplicações, cada uma pega linhas diferentes. */
    @Query(value = "select * from outbox where enviado_em is null order by criado_em limit 50 for update skip locked",
            nativeQuery = true)
    List<Outbox> pendentes();
}
