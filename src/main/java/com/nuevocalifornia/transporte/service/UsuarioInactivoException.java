package com.nuevocalifornia.transporte.service;

public class UsuarioInactivoException extends RuntimeException {

    public UsuarioInactivoException() {
        super("El usuario está inactivo");
    }
}
