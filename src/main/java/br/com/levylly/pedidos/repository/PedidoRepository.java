package br.com.levylly.pedidos.repository;

import br.com.levylly.pedidos.domain.Pedido;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PedidoRepository extends JpaRepository<Pedido, UUID> {
}
