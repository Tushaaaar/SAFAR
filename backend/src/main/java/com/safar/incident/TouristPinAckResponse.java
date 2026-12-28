package com.safar.incident;

public record TouristPinAckResponse(
        String status,
        String message
) {
    public static final TouristPinAckResponse NEUTRAL_ACK =
            new TouristPinAckResponse("ACKNOWLEDGED", "Alert cleared.");
}
