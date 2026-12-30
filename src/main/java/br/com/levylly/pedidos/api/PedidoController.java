package br.com.levylly.pedidos.api;

import br.com.levylly.pedidos.service.NovoPedido;
import br.com.levylly.pedidos.service.PedidoDetalhe;
import br.com.levylly.pedidos.service.PedidoService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/pedidos")
public class PedidoController {

    private final PedidoService service;

    public PedidoController(PedidoService service) {
        this.service = service;
    }

    @PostMapping
    ResponseEntity<PedidoDetalhe> criar(@Valid @RequestBody NovoPedido novo) {
        UUID id = service.criar(novo);
        return ResponseEntity.created(URI.create("/pedidos/" + id)).body(service.buscar(id));
    }

    @PostMapping("/{id}/enviar")
    PedidoDetalhe enviar(@PathVariable UUID id) {
        service.enviar(id);
        return service.buscar(id);
    }

    @GetMapping("/{id}")
    PedidoDetalhe buscar(@PathVariable UUID id) {
        return service.buscar(id);
    }
}
