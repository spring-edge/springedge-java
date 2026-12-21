package com.springedge.whatsapp;

import com.springedge.internal.Values;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Location details in an incoming {@link MessageEvent}. */
public final class LocationRef {
    private final Double latitude;
    private final Double longitude;
    private final String name;
    private final String address;

    /** Creates a location reference. */
    public LocationRef(Double latitude, Double longitude, String name, String address) {
        this.latitude = latitude;
        this.longitude = longitude;
        this.name = name;
        this.address = address;
    }

    static LocationRef fromMap(Map<String, ?> map) {
        return new LocationRef(
                WhatsAppUtil.toDouble(map.get("latitude")),
                WhatsAppUtil.toDouble(map.get("longitude")),
                Values.str(map.get("name")),
                Values.str(map.get("address")));
    }

    /** Returns the latitude, or null. */
    public Double getLatitude() {
        return latitude;
    }

    /** Returns the longitude, or null. */
    public Double getLongitude() {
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

    /** Returns a map representation using the SDK's standard field names. */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("latitude", latitude);
        m.put("longitude", longitude);
        m.put("name", name);
        m.put("address", address);
        return m;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof LocationRef)) return false;
        LocationRef that = (LocationRef) o;
        return Objects.equals(latitude, that.latitude)
                && Objects.equals(longitude, that.longitude)
                && Objects.equals(name, that.name)
                && Objects.equals(address, that.address);
    }

    @Override
    public int hashCode() {
        return Objects.hash(latitude, longitude, name, address);
    }

    @Override
    public String toString() {
        return "LocationRef{latitude=" + latitude + ", longitude=" + longitude
                + ", name='" + name + "', address='" + address + "'}";
    }
}
