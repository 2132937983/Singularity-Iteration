package sitest.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.miophas.singularity_iteration.common.settings.SettingsCard;
import com.miophas.singularity_iteration.common.settings.SettingsRecord;
import com.miophas.singularity_iteration.core.api.machine.SettingSheet;
import java.util.List;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** 0.1.11.446: what a settings card keeps, and what a setting accepts. */
class SettingsCardTest {
    private static SettingsRecord record(String name, String machine) {
        return new SettingsRecord(name, ResourceLocation.fromNamespaceAndPath("mio_icif", machine), List.of(
            new SettingsRecord.Line("a", IntTag.valueOf(1), Component.empty(), true), new SettingsRecord.Line("b", IntTag.valueOf(2), Component.empty(), true)));
    }

    @Test
    void aNewCopyReplacesOnlyTheUnnamedOneOfTheSameMachine() {
        SettingsCard card = SettingsCard.BLANK.with(record("", "pump")).with(record("", "sorter")).with(record("", "pump"));
        assertEquals(2, card.records().size());
        assertEquals("pump", card.current().machine().getPath(), "the new one is chosen");
        card = card.replaced(card.chosen(), card.current().named("  mine  ")).with(record("", "pump"));
        assertEquals(3, card.records().size());
        assertTrue(card.records().stream().anyMatch(r -> r.name().equals("mine")));
    }

    @Test
    void aFullCardGivesUpItsOldestUnnamedRecord() {
        SettingsCard card = SettingsCard.BLANK;
        for (int i = 0; i < SettingsCard.MAX_RECORDS; i++) card = card.with(record(i == 0 ? "kept" : "", "m" + i));
        SettingsCard next = card.with(record("", "new"));
        assertNotNull(next);
        assertEquals(SettingsCard.MAX_RECORDS, next.records().size());
        assertEquals("kept", next.records().getFirst().name());
        assertTrue(next.records().stream().noneMatch(r -> r.machine().getPath().equals("m1")));
        for (int i = 0; i < SettingsCard.MAX_RECORDS; i++) card = card.replaced(i, card.records().get(i).named("n" + i));
        assertNull(card.with(record("", "new")), "names are never lost");
    }

    @Test
    void theChoiceFollowsWhatIsDeleted() {
        SettingsCard card = SettingsCard.BLANK.with(record("", "a")).with(record("", "b")).with(record("", "c"));
        assertEquals("c", card.removed(0).current().machine().getPath());
        assertEquals("b", card.removed(2).current().machine().getPath());
        assertNull(SettingsCard.BLANK.with(record("", "a")).removed(0).current());
        assertNull(card.choosing(SettingsCard.FACTORY).current());
        assertTrue(card.choosing(SettingsCard.FACTORY).factory());
        assertEquals(0, new SettingsCard(List.of(), 99, 99).chosen(), "a card from elsewhere may hold anything");
        assertEquals(16, card.reaching(99).blocks());
        assertEquals(1, card.current().toggled(0).used());
        assertEquals(2, card.current().toggled(0).toggled(0).used());
        assertEquals(card.current(), card.current().toggled(7));
    }

    @Test
    void aSettingTakesOnlyWhatFits() {
        long[] number = {5};
        int[] choice = {1};
        boolean[] flag = {false};
        SettingSheet sheet = new SettingSheet()
            .number("n", 5, 5, 0, 100, v -> number[0] = v, v -> Component.literal(v + "%"))
            .choice("c", 1, 0, 3, v -> choice[0] = v, v -> Component.literal("choice " + v))
            .flag("f", false, false, v -> flag[0] = v);
        sheet.get("n").write().accept(LongTag.valueOf(Long.MAX_VALUE));
        assertEquals(100, number[0]);
        sheet.get("n").write().accept(IntTag.valueOf(-3));
        assertEquals(0, number[0]);
        sheet.get("n").write().accept(StringTag.valueOf("50"));
        assertEquals(0, number[0], "text is no number");
        sheet.get("c").write().accept(IntTag.valueOf(3));
        assertEquals(1, choice[0], "no such choice");
        sheet.get("c").write().accept(LongTag.valueOf(2));
        assertEquals(2, choice[0], "a number in another tag is the same number");
        sheet.get("f").write().accept(IntTag.valueOf(1));
        assertTrue(flag[0]);
        assertEquals("?", sheet.get("n").shown(StringTag.valueOf("x")).getString());
        assertTrue(sheet.without("n").without("c").without("f").isEmpty());
    }
}
