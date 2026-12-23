package io.github.alexandrealan.webkiosk;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class KioskConfigTest {
    @Test
    public void parsesASinglePageAtTheTopLevel() {
        KioskConfig c = KioskConfig.parse("{\"url\": \"https://example.com/d/dash\", \"zoom\": 70}");
        assertEquals(1, c.pages.size());
        assertEquals("https://example.com/d/dash", c.pages.get(0).url);
        assertEquals(70, c.pages.get(0).zoomPercent);
    }

    @Test
    public void parsesSeveralPagesWithTheirOwnZoom() {
        KioskConfig c = KioskConfig.parse("{\"pages\": ["
                + "{\"url\": \"https://a.example.com\", \"zoom\": 40},"
                + "{\"url\": \"https://b.example.com\"}"
                + "], \"rotate_seconds\": 90}");
        assertEquals(2, c.pages.size());
        assertEquals("https://a.example.com", c.pages.get(0).url);
        assertEquals(40, c.pages.get(0).zoomPercent);
        assertEquals("https://b.example.com", c.pages.get(1).url);
        assertEquals(100, c.pages.get(1).zoomPercent);
        assertEquals(90, c.rotateSeconds);
    }

    @Test
    public void rotateSecondsDefaultsTo60() {
        KioskConfig c = KioskConfig.parse("{\"url\": \"https://example.com\"}");
        assertEquals(60, c.rotateSeconds);
    }

    @Test
    public void rotateSecondsHasAFloorOf5() {
        KioskConfig c = KioskConfig.parse("{\"url\": \"https://example.com\", \"rotate_seconds\": 1}");
        assertEquals(5, c.rotateSeconds);
    }

    @Test
    public void refreshDefaultsToZero() {
        KioskConfig c = KioskConfig.parse("{\"url\": \"https://example.com\"}");
        assertEquals(0, c.refreshSeconds);
    }

    @Test
    public void negativeRefreshIsClampedToZero() {
        KioskConfig c = KioskConfig.parse("{\"url\": \"https://example.com\", \"refresh_seconds\": -5}");
        assertEquals(0, c.refreshSeconds);
    }

    @Test
    public void rejectsMissingUrl() {
        assertThrows(IllegalArgumentException.class, () -> KioskConfig.parse("{\"refresh_seconds\": 60}"));
    }

    @Test
    public void rejectsUrlWithoutScheme() {
        assertThrows(IllegalArgumentException.class, () -> KioskConfig.parse("{\"url\": \"example.com/dash\"}"));
    }

    @Test
    public void rejectsAPageWithoutAUrl() {
        assertThrows(IllegalArgumentException.class,
                () -> KioskConfig.parse("{\"pages\": [{\"zoom\": 50}]}"));
    }

    @Test
    public void rejectsEmptyPagesList() {
        assertThrows(IllegalArgumentException.class, () -> KioskConfig.parse("{\"pages\": []}"));
    }

    @Test
    public void rejectsInvalidJson() {
        assertThrows(IllegalArgumentException.class, () -> KioskConfig.parse("not json"));
    }

    @Test
    public void zoomDefaultsTo100() {
        KioskConfig c = KioskConfig.parse("{\"url\": \"https://example.com\"}");
        assertEquals(100, c.pages.get(0).zoomPercent);
    }

    @Test
    public void zoomIsClampedTo10To200() {
        assertEquals(10, KioskConfig.parse("{\"url\": \"https://example.com\", \"zoom\": 0}").pages.get(0).zoomPercent);
        assertEquals(200, KioskConfig.parse("{\"url\": \"https://example.com\", \"zoom\": 999}").pages.get(0).zoomPercent);
        assertEquals(70, KioskConfig.parse("{\"url\": \"https://example.com\", \"zoom\": 70}").pages.get(0).zoomPercent);
    }

    @Test
    public void scrollSecondsDefaultsToZero() {
        KioskConfig c = KioskConfig.parse("{\"url\": \"https://example.com\"}");
        assertEquals(0, c.pages.get(0).scrollSeconds);
    }

    @Test
    public void scrollSecondsHasAFloorOf2WhenSet() {
        KioskConfig c = KioskConfig.parse("{\"url\": \"https://example.com\", \"scroll_seconds\": 1}");
        assertEquals(2, c.pages.get(0).scrollSeconds);
    }

    @Test
    public void scrollSecondsCanStayZero() {
        KioskConfig c = KioskConfig.parse("{\"url\": \"https://example.com\", \"scroll_seconds\": 0}");
        assertEquals(0, c.pages.get(0).scrollSeconds);
    }

    @Test
    public void negativeScrollSecondsIsClampedToZero() {
        KioskConfig c = KioskConfig.parse("{\"url\": \"https://example.com\", \"scroll_seconds\": -5}");
        assertEquals(0, c.pages.get(0).scrollSeconds);
    }

    @Test
    public void eachPageHasItsOwnScrollSeconds() {
        KioskConfig c = KioskConfig.parse("{\"pages\": ["
                + "{\"url\": \"https://a.example.com\", \"scroll_seconds\": 10},"
                + "{\"url\": \"https://b.example.com\"}"
                + "]}");
        assertEquals(10, c.pages.get(0).scrollSeconds);
        assertEquals(0, c.pages.get(1).scrollSeconds);
    }
}
