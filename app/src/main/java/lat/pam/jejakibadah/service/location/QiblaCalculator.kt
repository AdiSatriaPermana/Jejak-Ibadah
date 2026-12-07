package lat.pam.jejakibadah.service.location

import kotlin.math.*

data class QiblaInfo(
    val bearingDegrees: Float, // 0..360 derajat dari Utara sejati
    val distanceKm: Int,       // Jarak ke Ka'bah dalam km
    val cardinalDirection: String // Misal: "NW" (Barat Laut)
)

object QiblaCalculator {
    private const val KAABA_LAT = 21.4225
    private const val KAABA_LON = 39.8262
    private const val EARTH_RADIUS_KM = 6371.0

    fun calculate(latitude: Double, longitude: Double): QiblaInfo {
        val lat1 = Math.toRadians(latitude)
        val lon1 = Math.toRadians(longitude)
        val lat2 = Math.toRadians(KAABA_LAT)
        val lon2 = Math.toRadians(KAABA_LON)

        val dLon = lon2 - lon1

        // Rumus Forward Azimuth (Bearing) ke Ka'bah
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        var bearing = Math.toDegrees(atan2(y, x))
        bearing = (bearing + 360.0) % 360.0

        // Rumus Haversine untuk Jarak Great-Circle
        val dLat = lat2 - lat1
        val a = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        val distance = (EARTH_RADIUS_KM * c).roundToInt()

        return QiblaInfo(
            bearingDegrees = bearing.toFloat(),
            distanceKm = distance,
            cardinalDirection = getCardinalDirection(bearing)
        )
    }

    private fun getCardinalDirection(bearing: Double): String {
        val directions = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val index = ((bearing + 22.5) / 45.0).toInt() % 8
        return directions[index]
    }
}