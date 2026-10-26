package com.nuevocalifornia.transporte.model.enums;

public enum EstadoUnidad implements DatabaseEnum {
    ACTIVO("Activo"),
    EN_MANTENIMIENTO("En mantenimiento"),
    SUSPENDIDO("Suspendido"),
    DE_BAJA("De baja");

    private final String databaseValue;

    EstadoUnidad(String databaseValue) {
        this.databaseValue = databaseValue;
    }

    @Override
    public String databaseValue() {
        return databaseValue;
    }
}
