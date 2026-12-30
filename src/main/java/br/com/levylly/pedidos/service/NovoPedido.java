package br.com.levylly.pedidos.service;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** O preço não entra aqui de propósito: ele vem sempre do banco. */
public record NovoPedido(
        @Schema(example = "tok_aprovado") @NotBlank @Size(max = 100) String tokenPagamento,
        @NotEmpty @Size(max = 100) List<@NotNull @Valid Item> itens) {

    public record Item(
            @Schema(example = "1") @NotNull Long produtoId,
            @Schema(example = "1") @NotNull @Min(1) @Max(1000) Integer quantidade) {
    }
}
