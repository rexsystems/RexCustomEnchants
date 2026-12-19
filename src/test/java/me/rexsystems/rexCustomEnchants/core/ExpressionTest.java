package me.rexsystems.rexCustomEnchants.core;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ExpressionTest {

    @Test
    void arithmeticAndPrecedence() {
        assertEquals(14, Expression.parse("2 + 3 * 4").evaluate(1));
        assertEquals(20, Expression.parse("(2 + 3) * 4").evaluate(1));
        assertEquals(8, Expression.parse("2 ^ 3").evaluate(1));
        assertEquals(-4, Expression.parse("-2 * 2").evaluate(1));
        assertEquals(1, Expression.parse("7 % 3").evaluate(1));
        assertEquals(0, Expression.parse("5 / 0").evaluate(1), "division by zero gives 0, not a crash");
    }

    @Test
    void variablesAndBraces() {
        assertEquals(15, Expression.parse("{level * 5}").evaluate(3));
        assertEquals(15, Expression.parse("level*5").evaluate(3));
        assertEquals(0.4, Expression.parse("damage * 0.1 * level").evaluate(Map.of("damage", 2.0, "level", 2.0)), 1e-9);
    }

    @Test
    void functionsAndComparisons() {
        assertEquals(3, Expression.parse("min(level, 3)").evaluate(7));
        assertEquals(5, Expression.parse("clamp(level, 1, 5)").evaluate(9));
        assertEquals(2, Expression.parse("floor(2.9)").evaluate(1));
        assertEquals(1, Expression.parse("level >= 3").evaluate(3));
        assertEquals(0, Expression.parse("level > 3").evaluate(3));
    }

    @Test
    void collectsVariables() {
        assertEquals(java.util.List.of("level", "damage"), Expression.parse("level * damage + level").variables());
        assertTrue(Expression.parse("42").isConstant());
    }

    @Test
    void reportsErrors() {
        assertThrows(ExpressionException.class, () -> Expression.parse("2 +"));
        assertThrows(ExpressionException.class, () -> Expression.parse("(2 + 3"));
        assertThrows(ExpressionException.class, () -> Expression.parse("foo(1)"));
        assertThrows(ExpressionException.class, () -> Expression.parse("min(1)"));
        assertThrows(ExpressionException.class, () -> Expression.parse(""));
        assertThrows(ExpressionException.class, () -> Expression.parse("damage").evaluate(1));
    }
}
