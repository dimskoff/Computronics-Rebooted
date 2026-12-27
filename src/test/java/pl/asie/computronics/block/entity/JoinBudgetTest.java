package pl.asie.computronics.block.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JoinBudgetTest {
    @Test
    void retriesShareOneBudgetUntilTheNextTick() {
        var budget = new TileEntityComputronics.JoinBudget();
        assertTrue(budget.available(5));
        budget.charge(7_000_000);
        assertTrue(budget.available(5));
        budget.charge(5_000_000);
        assertFalse(budget.available(5));
        assertFalse(budget.available(5));
        assertTrue(budget.available(6));
        budget.charge(50_000_000);
        assertFalse(budget.available(6));
        assertTrue(budget.available(7));
    }
}
