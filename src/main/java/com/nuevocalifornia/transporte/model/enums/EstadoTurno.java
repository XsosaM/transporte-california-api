package com.nuevocalifornia.transporte.model.enums;

public enum EstadoTurno implements DatabaseEnum {
    PROGRAMADO("Programado"),
    EN_CURSO("En curso"),
    COMPLETADO("Completado"),
    INCIDENCIA("Incidencia");

    private final String databaseValue;

    EstadoTurno(String databaseValue) {
        this.databaseValue = databaseValue;
    }

    @Override
    public String databaseValue() {
        return databaseValue;
    }
}
