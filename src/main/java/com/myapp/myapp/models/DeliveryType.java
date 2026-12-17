package com.myapp.myapp.models;
public enum DeliveryType {
    DELIVERY("Çatdırılma"),
    PICKUP("Götürmə (pickup)");

    private final String label;

    DeliveryType(String label) { this.label = label; }

    public String getLabel() { return label; }
}