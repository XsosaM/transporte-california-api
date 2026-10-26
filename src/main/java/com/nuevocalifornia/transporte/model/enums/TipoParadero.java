package com.nuevocalifornia.transporte.model.enums;

public enum TipoParadero implements DatabaseEnum {
    SUBIDA("Subida"),
    BAJADA("Bajada"),
    AMBOS("Ambos");

    private final String databaseValue;

    TipoParadero(String databaseValue) {
        this.databaseValue = databaseValue;
    }

    @Override
    public String databaseValue() {
        return databaseValue;
    }
}
