package com.vortex.blackjack.config;

import com.vortex.blackjack.table.card.CardStyle;
import org.bukkit.Color;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.StringReader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CardAndFeatureConfigTest {

    private static ConfigManager manager(String yaml) {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new StringReader(yaml));
        return new ConfigManager(config, new YamlConfiguration());
    }

    @Test
    void defaultsWhenNothingIsConfigured() {
        ConfigManager m = manager("");
        assertEquals(CardStyle.RESOURCEPACK, m.getCardStyle());
        assertFalse(m.isHideOtherPlayersEnabled());
        assertFalse(m.isRequireEmptyHandsEnabled());
        assertEquals(32.0, m.getHideOtherPlayersRadius());
        assertEquals(0.28, m.getVanillaCardWidth());
        assertEquals(0.39, m.getVanillaCardHeight());
        assertEquals(0.0, m.getVanillaCardRotationOffset());
        assertEquals(Color.fromARGB(255, 255, 255, 255), m.getVanillaCardFaceColor());
        assertEquals(Color.fromARGB(255, 0xA0, 0x1E, 0x28), m.getVanillaCardBackColor());
    }

    @Test
    void readsConfiguredValues() {
        ConfigManager m = manager("""
                features:
                  hide-other-players: true
                  require-empty-hands: true
                hide-other-players:
                  radius: 12.5
                display:
                  card:
                    style: vanilla
                    vanilla:
                      width: 0.5
                      rotation-offset: 180
                """);
        assertEquals(CardStyle.VANILLA, m.getCardStyle());
        assertTrue(m.isHideOtherPlayersEnabled());
        assertTrue(m.isRequireEmptyHandsEnabled());
        assertEquals(12.5, m.getHideOtherPlayersRadius());
        assertEquals(0.5, m.getVanillaCardWidth());
        assertEquals(180.0, m.getVanillaCardRotationOffset());
    }

    @Test
    void invalidCardStyleFallsBackToResourcePack() {
        assertEquals(CardStyle.RESOURCEPACK, manager("display: {card: {style: hologram}}").getCardStyle());
    }

    @Test
    void parsesSixDigitHexAsOpaque() {
        ConfigManager m = manager("display: {card: {vanilla: {face-color: '#102030', back-color: '  #0A0B0C '}}}");
        assertEquals(Color.fromARGB(255, 0x10, 0x20, 0x30), m.getVanillaCardFaceColor());
        assertEquals(Color.fromARGB(255, 0x0A, 0x0B, 0x0C), m.getVanillaCardBackColor());
    }

    @Test
    void parsesEightDigitHexWithAlpha() {
        ConfigManager m = manager("display: {card: {vanilla: {face-color: '#80FF0000'}}}");
        assertEquals(Color.fromARGB(0x80, 0xFF, 0x00, 0x00), m.getVanillaCardFaceColor());
    }

    @Test
    void parsesHexWithoutHash() {
        ConfigManager m = manager("display: {card: {vanilla: {face-color: 'FF8800'}}}");
        assertEquals(Color.fromARGB(255, 0xFF, 0x88, 0x00), m.getVanillaCardFaceColor());
    }

    @Test
    void invalidHexFallsBackToDefaults() {
        ConfigManager m = manager("display: {card: {vanilla: {face-color: 'white', back-color: '#FFF'}}}");
        assertEquals(Color.fromARGB(255, 255, 255, 255), m.getVanillaCardFaceColor());
        assertEquals(Color.fromARGB(255, 0xA0, 0x1E, 0x28), m.getVanillaCardBackColor());
    }
}
