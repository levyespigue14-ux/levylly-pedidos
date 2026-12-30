package br.com.levylly.pedidos.service;

public class EstoqueInsuficienteException extends RuntimeException {

    public EstoqueInsuficienteException(long produtoId) {
        super("Estoque insuficiente para o produto " + produtoId);
    }
}
