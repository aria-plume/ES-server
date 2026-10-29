package com.ariaplume.es.item.effect.special;

import com.ariaplume.es.item.effect.check.ItemCheckModifierProvider;
import com.ariaplume.es.item.turnstart.TurnStartEffectService;
import com.ariaplume.es.steal.effect.StealEffectService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class ItemSpecialEffectCoverageTest {

    private static final Path OFFICIAL_ITEM_SEED =
            Path.of("src/main/resources/db/official_item_deck_seed.sql");
    private static final Pattern SPECIAL_EFFECT_ASSIGNMENT =
            Pattern.compile("special_effect_id`?\\s*=\\s*'([^']+)'", Pattern.CASE_INSENSITIVE);

    @Autowired
    private List<ItemSpecialEffectHandler> handlers;

    @Autowired
    private List<ItemCheckModifierProvider> checkModifierProviders;

    @Autowired
    private StealEffectService stealEffectService;

    @Autowired
    private TurnStartEffectService turnStartEffectService;

    @Test
    void everyOfficialSpecialEffectHasAHandler() throws IOException {
        Set<String> configuredEffectIds = readConfiguredSpecialEffectIds();
        Set<String> implementedEffectIds = readImplementedEffectIds();

        Set<String> missing = new TreeSet<>(configuredEffectIds);
        missing.removeAll(implementedEffectIds);

        assertTrue(
                missing.isEmpty(),
                "Missing item special effect handlers: " + missing
        );
    }

    @Test
    void everyHandlerIsUsedByOfficialItemSeed() throws IOException {
        Set<String> configuredEffectIds = readConfiguredSpecialEffectIds();
        Set<String> implementedEffectIds = readImplementedEffectIds();

        Set<String> unused = new TreeSet<>(implementedEffectIds);
        unused.removeAll(configuredEffectIds);

        assertTrue(
                unused.isEmpty(),
                "Registered item special effect handlers not referenced by official seed: " + unused
        );
    }

    private Set<String> readConfiguredSpecialEffectIds() throws IOException {
        String sql = Files.readString(OFFICIAL_ITEM_SEED);
        Matcher matcher = SPECIAL_EFFECT_ASSIGNMENT.matcher(sql);
        Set<String> effectIds = new TreeSet<>();
        while (matcher.find()) {
            effectIds.add(normalize(matcher.group(1)));
        }
        return effectIds;
    }

    private Set<String> readImplementedEffectIds() {
        Set<String> effectIds = new TreeSet<>();
        for (ItemSpecialEffectHandler handler : handlers) {
            effectIds.add(normalize(handler.effectId()));
        }
        for (ItemCheckModifierProvider provider : checkModifierProviders) {
            effectIds.add(normalize(provider.effectId()));
        }
        for (String effectId : stealEffectService.implementedEffectIds()) {
            effectIds.add(normalize(effectId));
        }
        for (String effectId : turnStartEffectService.implementedEffectIds()) {
            effectIds.add(normalize(effectId));
        }
        return effectIds;
    }

    private String normalize(String text) {
        return text == null ? "" : text.trim().toUpperCase(Locale.ROOT);
    }
}
