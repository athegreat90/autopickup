package de.alexandermora.autopickupmod

/** How items reach the player: MAGNET scans nearby item entities, DIRECT moves player-caused drops, HYBRID does both. */
enum class PickupMode(val magnet: Boolean, val direct: Boolean) {
    MAGNET(true, false),
    DIRECT(false, true),
    HYBRID(true, true),
}
