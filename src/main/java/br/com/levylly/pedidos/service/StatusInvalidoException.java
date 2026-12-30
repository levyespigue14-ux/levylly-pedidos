package br.com.levylly.pedidos.service;

public class StatusInvalidoException extends RuntimeException {

    public StatusInvalidoException(String mensagem) {
        super(mensagem);
    }
}
