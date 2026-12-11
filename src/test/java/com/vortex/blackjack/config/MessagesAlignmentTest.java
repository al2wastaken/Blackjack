package com.vortex.blackjack.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Turkish and English message files must define the same keys. */
class MessagesAlignmentTest {

    private static YamlConfiguration load(String name) throws Exception {
        try (InputStream in = MessagesAlignmentTest.class.getClassLoader().getResourceAsStream(name)) {
            assertNotNull(in, name + " is missing from the classpath");
            return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
    }

    private static Set<String> leafKeys(YamlConfiguration yaml) {
        Set<String> keys = new TreeSet<>();
        for (String key : yaml.getKeys(true)) {
            if (!yaml.isConfigurationSection(key)) {
                keys.add(key);
            }
        }
        return keys;
    }

    @Test
    void turkishAndEnglishHaveTheSameKeys() throws Exception {
        Set<String> turkish = leafKeys(load("messages.yml"));
        Set<String> english = leafKeys(load("messages_en.yml"));

        Set<String> onlyTurkish = new TreeSet<>(turkish);
        onlyTurkish.removeAll(english);
        Set<String> onlyEnglish = new TreeSet<>(english);
        onlyEnglish.removeAll(turkish);

        assertEquals(Set.of(), onlyTurkish, "keys only in messages.yml");
        assertEquals(Set.of(), onlyEnglish, "keys only in messages_en.yml");
    }

    @Test
    void emptyHandsMessageExistsInBothFiles() throws Exception {
        assertTrue(load("messages.yml").isString("empty-hands-required"));
        assertTrue(load("messages_en.yml").isString("empty-hands-required"));
    }
}
