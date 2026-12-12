package net.paulem.sotl.common;

import net.paulem.sotl.common.scheduler.BlockSurvey;
import net.paulem.sotl.common.utils.AlphabetUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class LanguageTest {
    private static SOTLConfig config(Language language, String spinningText) {
        SOTLConfig d = SOTLConfig.DEFAULTS;
        return new SOTLConfig(language, d.roundIntervalSeconds(), d.destructionDelaySeconds(), d.restoreDelaySeconds(),
                d.playerChunkRadius(), d.playerHeightMargin(), d.surveyDepth(), d.rarityExponent(),
                d.inventoryWeightMultiplier(), d.maxMillisPerTick(), spinningText, d.finalText(), d.destructionText());
    }

    @AfterEach
    void reset() {
        SOTLSettings.apply(SOTLConfig.DEFAULTS);
    }

    @Test
    void englishUsesTheBlockId() {
        assertEquals(Set.of('C', 'O'), Language.EN.initials("coal_ore"));
        assertEquals(Set.of('C', 'O'), Language.EN.initials("COAL_ORE"));
        assertEquals(Set.of('L', 'O', 'T', 'V'), Language.EN.initials("lily_of_the_valley"));
    }

    @Test
    void ukrainianUsesTheTranslatedName() {
        assertEquals(Set.of('К'), Language.UK.initials("stone")); // Камінь
        assertEquals(Set.of('Ґ'), Language.UK.initials("dirt")); // Ґрунт
        assertEquals(Set.of('В', 'Р'), Language.UK.initials("coal_ore")); // Вугільна руда
        assertEquals(Set.of('Т', 'Б'), Language.UK.initials("GRASS_BLOCK")); // Трав'яний блок
        assertEquals(Set.of('Б', 'С'), Language.UK.initials("white_wall_banner")); // Білий стяг
    }

    @Test
    void ukrainianPrepositionsDoNotCount() {
        assertEquals(Set.of('П', 'Ч', 'В'), Language.UK.initials("black_wool_slab")); // Плита з чорної вовни
    }

    @Test
    void unknownBlockHasNoUkrainianInitial() {
        assertEquals(Set.of(), Language.UK.initials("not_a_block"));
    }

    @Test
    void everyLetterBelongsToOneLanguage() {
        for (Language language : Language.values()) {
            for (char letter : language.alphabet().toCharArray()) {
                assertEquals(language, Language.ofLetter(letter));
            }
        }
    }

    @Test
    void ukrainianLettersAreDrawn() {
        AlphabetUtils.computeAndSetWeights(List.of("stone", "coal_ore"), id -> id, 1);
        SOTLSettings.apply(config(Language.UK, null));

        assertEquals(Set.of('К', 'В', 'Р'), AlphabetUtils.getWeights().keySet());

        BlockSurvey survey = new BlockSurvey();
        survey.addBlocks("STONE", 10);
        survey.addBlocks("DIRT", 5);
        assertEquals(Set.of('К', 'Ґ'), survey.letterWeights().keySet());

        char fallback = AlphabetUtils.pickLetter(Map.of(), new Random());
        assertEquals(Language.UK, Language.ofLetter(fallback));
    }

    @Test
    void letterKeepsItsLanguageWhenTheConfigurationChanges() {
        SOTLSettings.apply(config(Language.EN, null));
        assertTrue(AlphabetUtils.matches("stone", 'К'));
        assertFalse(AlphabetUtils.matches("dirt", 'К'));
        assertTrue(AlphabetUtils.matches("stone", 'S'));
    }

    @Test
    void defaultMessagesFollowTheLanguage() {
        SOTLConfig ukrainian = config(Language.UK, SOTLConfig.DEFAULT_SPINNING_TEXT);
        assertEquals(Language.UK.spinningText(), ukrainian.spinningText());
        assertEquals(Language.UK.finalText(), ukrainian.finalText());
        assertEquals("Custom", config(Language.UK, "Custom").spinningText());
        assertEquals(SOTLConfig.DEFAULT_SPINNING_TEXT, config(Language.EN, null).spinningText());
    }

    @Test
    void codesAreCaseInsensitive() {
        assertEquals(Language.UK, Language.byCode("uk"));
        assertNull(Language.byCode("xx"));
    }
}
