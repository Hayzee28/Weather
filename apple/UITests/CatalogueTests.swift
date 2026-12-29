import XCTest

final class CatalogueTests: WeatherTestCase {
    func testBothWindsorsStayDistinct() {
        start()
        search("Windsor")
        see("Windsor, NS")
        see("Windsor, ON")
        tap("Windsor, ON")
        see("Get weather")
        see("Windsor, ON")
        tap("Change area")
        see("Find your forecast")
        choose("Windsor", "Windsor, NS")
        see("Windsor, NS")
        audit(0, 0)
    }

    func testUnavailableCatalogueEntry() {
        start()
        search("Eureka")
        contains("Eureka, NU")
        contains("Forecast unavailable for this area")
        XCTAssertFalse(item("Get weather").exists)
        audit(0, 0)
    }
}
