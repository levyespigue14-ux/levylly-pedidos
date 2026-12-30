package br.com.levylly.pedidos.repository;

import br.com.levylly.pedidos.domain.Produto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface ProdutoRepository extends JpaRepository<Produto, Long> {

    /**
     * Confere e baixa o estoque num comando só, então duas compras não levam a mesma peça.
     *
     * @return 1 se reservou, 0 se não há estoque suficiente
     */
    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Produto p set p.estoque = p.estoque - :quantidade where p.id = :id and p.estoque >= :quantidade")
    int reservar(long id, int quantidade);

    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Produto p set p.estoque = p.estoque + :quantidade where p.id = :id")
    void devolver(long id, int quantidade);
}
