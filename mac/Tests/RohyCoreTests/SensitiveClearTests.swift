import XCTest
@testable import RohyCore

final class SensitiveClearTests: XCTestCase {
    func testDelayIsSixtySeconds() {
        XCTAssertEqual(SensitiveClear.delay, 60)
    }

    func testClearsWhenPasteboardUnchanged() {
        XCTAssertTrue(SensitiveClear.shouldClear(writtenChangeCount: 5, currentChangeCount: 5))
    }

    func testKeepsWhenPasteboardChangedSince() {
        XCTAssertFalse(SensitiveClear.shouldClear(writtenChangeCount: 5, currentChangeCount: 6))
    }
}
