package com.example.model.enums;

/**
 * Current phase of the market cycle
 */
public enum MarketPhase {
    ACCUMULATION,   // Smart money buying, prices stable/rising
    MARKUP,         // Strong upward movement, public buying
    DISTRIBUTION,   // Smart money selling, prices topping
    MARKDOWN        // Strong downward movement, public selling
}
