package com.springedge.whatsapp;

import java.util.Objects;

/** Geographic location passed to {@link WhatsAppClient#sendLocation(String, Location)}. */
public final class Location {
    private final double latitude;
    private final double longitude;
    private String name;
    private String address;

    private Location(double latitude, double longitude) {
        this.latitude = latitude;
        this.longitude = longitude;
    }

    /** Creates a location from latitude and longitude coordinates. */
    public static Location of(double latitude, double longitude) {
        return new Location(latitude, longitude);
    }

    /** Sets an optional place name. */
    public Location name(String name) {
        this.name = name;
        return this;
    }

    /** Sets an optional street address. */
    public Location address(String address) {
        this.address = address;
        return this;
    }

    /** Returns the latitude in degrees. */
    public double getLatitude() {
        return latitude;
    }

    /** Returns the longitude in degrees. */
    public double getLongitude() {
        return longitude;
    }

    /** Returns the place name, or null. */
    public String getName() {
        return name;
    }

    /** Returns the street address, or null. */
    public String getAddress() {
        return address;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Location)) return false;
        Location that = (Location) o;
        return Double.compare(that.latitude, latitude) == 0
                && Double.compare(that.longitude, longitude) == 0
                && Objects.equals(name, that.name)
                && Objects.equals(address, that.address);
    }

    @Override
    public int hashCode() {
        return Objects.hash(latitude, longitude, name, address);
    }

    @Override
    public String toString() {
        return "Location{latitude=" + latitude + ", longitude=" + longitude
                + ", name='" + name + "', address='" + address + "'}";
    }
}
