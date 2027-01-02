package dev.miacademia.pickups.model;

import java.time.Instant;

/** A parcel that a courier has to collect at a shop. The shop chooses the reference. */
public class Pickup {

    private final String reference;
    private final String shop;
    private final int grams;
    private Instant collectAt;
    private String address;
    private String notes;
    private Status status = Status.PENDIENTE;

    public Pickup(String reference, String shop, String address, int grams, Instant collectAt, String notes) {
        this.reference = reference;
        this.shop = shop;
        this.address = address;
        this.grams = grams;
        this.collectAt = collectAt;
        this.notes = notes;
    }

    public String getReference() {
        return reference;
    }

    public String getShop() {
        return shop;
    }

    public int getGrams() {
        return grams;
    }

    public Instant getCollectAt() {
        return collectAt;
    }

    public void setCollectAt(Instant collectAt) {
        this.collectAt = collectAt;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }
}
