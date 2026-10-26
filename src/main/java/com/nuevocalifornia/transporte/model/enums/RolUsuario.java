package com.nuevocalifornia.transporte.model.enums;

public enum RolUsuario implements DatabaseEnum {
    ADMINISTRADOR("Administrador"),
    DESPACHADOR("Despachador"),
    INSPECTOR("Inspector");

    private final String databaseValue;

    RolUsuario(String databaseValue) {
        this.databaseValue = databaseValue;
    }

    @Override
    public String databaseValue() {
        return databaseValue;
    }
}
