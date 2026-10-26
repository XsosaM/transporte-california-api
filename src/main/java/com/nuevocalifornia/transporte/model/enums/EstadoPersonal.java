package com.nuevocalifornia.transporte.model.enums;

public enum EstadoPersonal implements DatabaseEnum {
    ACTIVO("Activo"),
    DE_DESCANSO("De descanso"),
    DE_VACACIONES("De vacaciones"),
    SUSPENDIDO("Suspendido"),
    BAJA("Baja");

    private final String databaseValue;

    EstadoPersonal(String databaseValue) {
        this.databaseValue = databaseValue;
    }

    @Override
    public String databaseValue() {
        return databaseValue;
    }
}
