package dev.leivur.chesttoshulker;

import dev.leivur.chesttoshulker.filter.FilterCheck;
import dev.leivur.chesttoshulker.gui.UiLayout;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class GuiLogicTest {
    private static final Set<String> ITEMS = Set.of("minecraft:stone", "minecraft:diamond", "mymod:gem");

    @Test
    void layoutShrinksOnSmallScreens() {
        UiLayout wide = new UiLayout(854, 480);
        assertEquals(UiLayout.MAX_WIDTH, wide.width());
        UiLayout small = new UiLayout(200, 150);
        assertEquals(200 - 2 * UiLayout.MARGIN, small.width());
        assertTrue(small.rightX() + small.halfWidth() <= 200);
        assertTrue(small.left() + small.halfWidth() <= small.rightX());
    }

    @Test
    void validEntriesPass() {
        assertTrue(FilterCheck.check("minecraft:stone, diamond, mymod:gem, #minecraft:logs", ITEMS::contains).isEmpty());
        assertTrue(FilterCheck.check("", ITEMS::contains).isEmpty());
        assertTrue(FilterCheck.check(null, ITEMS::contains).isEmpty());
    }

    @Test
    void unknownItemIsReportedButTagsAreNot() {
        List<FilterCheck.Problem> p = FilterCheck.check("minecraft:stone, minecraft:nope, #any:tag", ITEMS::contains);
        assertEquals(1, p.size());
        assertEquals("minecraft:nope", p.get(0).entry());
        assertEquals("unknown", p.get(0).reason());
    }

    @Test
    void badSyntaxIsReported() {
        List<FilterCheck.Problem> p = FilterCheck.check("Stone, minecraft:stone, b:c:d", ITEMS::contains);
        assertEquals("Stone", p.get(0).entry());
        assertEquals("syntax", p.get(0).reason());
        assertEquals("b:c:d", p.get(1).entry());
        assertEquals("syntax", p.get(1).reason());
    }

    @Test
    void tooManyEntriesStopsAtTheLimit() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i <= FilterCheck.MAX_ENTRIES; i++) sb.append("minecraft:stone,");
        List<FilterCheck.Problem> p = FilterCheck.check(sb.toString(), ITEMS::contains);
        assertEquals(1, p.size());
        assertEquals("too_many", p.get(0).reason());
    }
}
