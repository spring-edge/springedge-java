package com.springedge.whatsapp;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Result of testing the WhatsApp Business Account connection and phone number setup. */
public final class ConnectionResult {
    private final boolean ok;
    private final boolean phoneNumberFound;
    private final String displayPhoneNumber;
    private final String verifiedName;
    private final String qualityRating;
    private final int numbers;

    /** Creates a connection test result. */
    public ConnectionResult(boolean ok, boolean phoneNumberFound, String displayPhoneNumber,
                            String verifiedName, String qualityRating, int numbers) {
        this.ok = ok;
        this.phoneNumberFound = phoneNumberFound;
        this.displayPhoneNumber = displayPhoneNumber;
        this.verifiedName = verifiedName;
        this.qualityRating = qualityRating;
        this.numbers = numbers;
    }

    /** Returns true when the configured phone number ID was found (or at least one number exists if none was set). */
    public boolean isOk() {
        return ok;
    }

    /** Returns true when the configured phone number ID matched a number on the WABA. */
    public boolean isPhoneNumberFound() {
        return phoneNumberFound;
    }

    /** Returns the formatted phone number of the matched sender, or null. */
    public String getDisplayPhoneNumber() {
        return displayPhoneNumber;
    }

    /** Returns the verified display name of the matched sender, or null. */
    public String getVerifiedName() {
        return verifiedName;
    }

    /** Returns the quality rating of the matched sender, or null. */
    public String getQualityRating() {
        return qualityRating;
    }

    /** Returns the total number of phone numbers on the WABA. */
    public int getNumbers() {
        return numbers;
    }

    /** Returns a map representation using the SDK's standard field names. */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", ok);
        m.put("phoneNumberFound", phoneNumberFound);
        m.put("displayPhoneNumber", displayPhoneNumber);
        m.put("verifiedName", verifiedName);
        m.put("qualityRating", qualityRating);
        m.put("numbers", numbers);
        return m;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ConnectionResult)) return false;
        ConnectionResult that = (ConnectionResult) o;
        return ok == that.ok
                && phoneNumberFound == that.phoneNumberFound
                && numbers == that.numbers
                && Objects.equals(displayPhoneNumber, that.displayPhoneNumber)
                && Objects.equals(verifiedName, that.verifiedName)
                && Objects.equals(qualityRating, that.qualityRating);
    }

    @Override
    public int hashCode() {
        return Objects.hash(ok, phoneNumberFound, displayPhoneNumber, verifiedName, qualityRating, numbers);
    }

    @Override
    public String toString() {
        return "ConnectionResult{ok=" + ok + ", phoneNumberFound=" + phoneNumberFound
                + ", displayPhoneNumber='" + displayPhoneNumber + "', verifiedName='" + verifiedName
                + "', qualityRating='" + qualityRating + "', numbers=" + numbers + '}';
    }
}
