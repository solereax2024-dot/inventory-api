package com.solereax.inventory.giveaway;

public record GiveawayWheelDrawRequest(
        boolean removeWinnerFromWheel,
        String prizeValue
) {
}

