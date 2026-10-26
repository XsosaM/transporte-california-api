package com.nuevocalifornia.transporte.model.enums;

public enum RolPersonal implements DatabaseEnum {
    CONDUCTOR("Conductor"),
    DESPACHADOR("Despachador"),
    INSPECTOR("Inspector");

    private final String databaseValue;

    RolPersonal(String databaseValue) {
        this.databaseValue = databaseValue;
    }

    @Override
    public String databaseValue() {
        return databaseValue;
    }
}
