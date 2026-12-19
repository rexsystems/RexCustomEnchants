package me.rexsystems.rexCustomEnchants.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LineParsingTest {

    @Test
    void effectWithTargetAndExpression() {
        EffectLine line = EffectLine.parse("POTION:SLOWNESS:{level - 1}:60 @Victim");
        assertEquals("POTION", line.type());
        assertEquals(List.of("SLOWNESS", "{level - 1}", "60"), line.args());
        assertEquals(TargetSpec.Kind.VICTIM, line.target().kind());
    }

    @Test
    void colonsInsideBracesDoNotSplit() {
        EffectLine line = EffectLine.parse("DAMAGE_MULTIPLIER:{clamp(level, 1, 3)}");
        assertEquals(List.of("{clamp(level, 1, 3)}"), line.args());
    }

    @Test
    void messageKeepsColons() {
        EffectLine line = EffectLine.parse("MESSAGE:<red>Time: now:later @Self");
        assertEquals("<red>Time: now:later", line.rest(0));
        assertNull(EffectLine.parse("HEAL:2").target());
    }

    @Test
    void nearbyTarget() {
        TargetSpec spec = TargetSpec.parse("@Nearby:5");
        assertEquals(TargetSpec.Kind.NEARBY, spec.kind());
        assertEquals(5, spec.radius());
        assertEquals(3, TargetSpec.parse("@aoe").radius());
        assertEquals(32, TargetSpec.parse("Nearby{99}").radius());
        assertNull(TargetSpec.parse("@Moon"));
        assertThrows(IllegalArgumentException.class, () -> EffectLine.parse("HEAL:2 @Moon"));
    }

    @Test
    void conditions() {
        ConditionSpec spec = ConditionSpec.parse("!target_is:player, zombie");
        assertTrue(spec.negated());
        assertEquals("TARGET_IS", spec.type());
        assertTrue(spec.matchesAny("PLAYER"));
        assertTrue(spec.matchesAny("zombie"));
        assertFalse(spec.matchesAny("COW"));
        assertEquals(30, ConditionSpec.parse("HEALTH_BELOW:30").number());
        assertThrows(IllegalArgumentException.class, () -> ConditionSpec.parse("HEALTH_BELOW:abc"));
        assertThrows(IllegalArgumentException.class, () -> ConditionSpec.parse("FLYING_PIGS"));
        assertThrows(IllegalArgumentException.class, () -> ConditionSpec.parse("TARGET_IS"));
        assertEquals("SNEAKING", ConditionSpec.parse("sneaking").type());
    }

    @Test
    void triggers() {
        assertEquals(Trigger.PASSIVE, Trigger.parse("held"));
        assertEquals(Trigger.MINING, Trigger.parse("block-break"));
        assertEquals(Trigger.PROJECTILE_DEFENSE, Trigger.parse("projectile_defense"));
        assertNull(Trigger.parse("dance"));
        assertTrue(Trigger.DEFENSE.hasDamage());
        assertFalse(Trigger.MINING.hasDamage());
    }
}
