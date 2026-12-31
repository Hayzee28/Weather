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
    val rings = polygon.map { points(it.jsonArray) }
    val shell = rings.first()
    val probe = Point(longitude, latitude)
    val positions = rings.map { locate(probe, it) }
    for (i in 1 until rings.size) {
        val hole = rings[i]
        require(locate(hole.first(), shell) == Position.INSIDE)
        for (j in 0 until i) {
            val other = rings[j]
            // A concave boundary can cut across a hole even with every vertex inside.
            require(!intersects(hole, other))
            if (j > 0) require(locate(hole.first(), other) == Position.OUTSIDE &&
                locate(other.first(), hole) == Position.OUTSIDE)
        }
    }
    return positions.first() != Position.OUTSIDE && positions.drop(1).none { it == Position.INSIDE }
}

private data class Point(val x: Double, val y: Double)

private fun points(ring: JsonArray): List<Point> {
    require(ring.size >= 4)
    val points = ring.map {
        val pair = it.jsonArray
        require(pair.size == 2)
        val point = Point(pair[0].number(), pair[1].number())
        require(point.x in -180.0..180.0 && point.y in -90.0..90.0)
        point
    }
    require(points.first() == points.last())
    requireSimpleRing(points)
    return points
}

private fun side(a: Point, b: Point, p: Point) =
    (b.x - a.x) * (p.y - a.y) - (b.y - a.y) * (p.x - a.x)

private fun requireSimpleRing(ring: List<Point>) {
    // Compare only edges with overlapping longitude ranges, including a touch at either end.
    val edges = (0 until ring.lastIndex).sortedBy { minOf(ring[it].x, ring[it + 1].x) }
    for ((index, i) in edges.withIndex()) {
        val a = ring[i]
        val b = ring[i + 1]
        require(a != b)
        val right = maxOf(a.x, b.x)
        for (next in index + 1 until edges.size) {
            val j = edges[next]
            val c = ring[j]
            val d = ring[j + 1]
            if (minOf(c.x, d.x) > right) break
            // Consecutive edges share a vertex, including the last and first at closure.
            val gap = abs(i - j)
            if (gap == 1 || gap == edges.lastIndex) continue
            require(!intersects(a, b, c, d))
        }
    }
}

private fun intersects(one: List<Point>, two: List<Point>): Boolean {
    for (i in 1 until one.size) for (j in 1 until two.size) {
        if (intersects(one[i - 1], one[i], two[j - 1], two[j])) return true
    }
    return false
}

private fun intersects(a: Point, b: Point, c: Point, d: Point): Boolean {
    if (maxOf(minOf(a.x, b.x), minOf(c.x, d.x)) > minOf(maxOf(a.x, b.x), maxOf(c.x, d.x)) ||
        maxOf(minOf(a.y, b.y), minOf(c.y, d.y)) > minOf(maxOf(a.y, b.y), maxOf(c.y, d.y))) return false
    return side(a, b, c) * side(a, b, d) <= 0 && side(c, d, a) * side(c, d, b) <= 0
}

private fun locate(probe: Point, points: List<Point>): Position {
    val (longitude, latitude) = probe
    var inside = false
    var boundary = false
    var twiceArea = 0.0
    for (i in 1 until points.size) {
        val a = points[i - 1]
        val b = points[i]
        val cross = side(a, b, probe)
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
