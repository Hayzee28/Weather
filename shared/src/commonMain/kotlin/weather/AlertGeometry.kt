package weather

import kotlinx.serialization.json.*
import kotlin.math.abs

// GeoMet's bbox returns candidates. Check the actual footprint at the public forecast point.
internal fun EcccRoute.inAlertArea(geometry: JsonObject): Boolean {
    val coordinates = geometry.getValue("coordinates").jsonArray
    require(coordinates.isNotEmpty())
    return when (geometry.text("type")) {
        "Polygon" -> inPolygon(coordinates)
        // Check every polygon, even if the first already contains the point.
        "MultiPolygon" -> coordinates.map { inPolygon(it.jsonArray) }.any { it }
        else -> error("Unknown warning area geometry")
    }
}

private enum class Position { INSIDE, BOUNDARY, OUTSIDE }

private fun EcccRoute.inPolygon(polygon: JsonArray): Boolean {
    val rings = polygon.map { locate(it.jsonArray) }
    // Include boundary points. Interior rings cut holes in the first ring.
    return rings.first() != Position.OUTSIDE && rings.drop(1).none { it == Position.INSIDE }
}

private data class Point(val x: Double, val y: Double)

private fun EcccRoute.locate(ring: JsonArray): Position {
    require(ring.size >= 4)
    val points = ring.map {
        val pair = it.jsonArray
        require(pair.size == 2)
        val point = Point(pair[0].number(), pair[1].number())
        require(point.x in -180.0..180.0 && point.y in -90.0..90.0)
        point
    }
    require(points.first() == points.last())
    var inside = false
    var boundary = false
    var twiceArea = 0.0
    for (i in 1 until points.size) {
        val a = points[i - 1]
        val b = points[i]
        val cross = (b.x - a.x) * (latitude - a.y) - (b.y - a.y) * (longitude - a.x)
        twiceArea += cross
        if (abs(cross) < 1e-12 &&
            longitude in minOf(a.x, b.x)..maxOf(a.x, b.x) &&
            latitude in minOf(a.y, b.y)..maxOf(a.y, b.y)
        ) boundary = true
        // Count crossings of a ray to the east, counting a shared vertex just once.
        if ((a.y > latitude) != (b.y > latitude) && (cross > 0) == (b.y > a.y)) inside = !inside
    }
    require(abs(twiceArea) > 1e-12)
    return when {
        boundary -> Position.BOUNDARY
        inside -> Position.INSIDE
        else -> Position.OUTSIDE
    }
}
