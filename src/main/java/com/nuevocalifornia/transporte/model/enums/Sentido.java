package com.nuevocalifornia.transporte.model.enums;

public enum Sentido implements DatabaseEnum {
    IDA("Ida"),
    VUELTA("Vuelta");

    private final String databaseValue;

    Sentido(String databaseValue) {
        this.databaseValue = databaseValue;
    }

    @Override
    public String databaseValue() {
        return databaseValue;
    }
}
