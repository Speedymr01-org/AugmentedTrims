package com.Speedymr01.AugmentedTrims.config;

/**
 * The one trim power left in {@code trims.yml}: the negation field a material opens at a
 * given number of worn armour pieces.
 *
 * @param pieces       the tier key (1-4 pieces of the same material)
 * @param negateRadius radius of the negation field this tier opens, or 0 for none. Inside it,
 *                     other players cannot cast non-lapis ability stars
 */
public record TrimTier(int pieces, double negateRadius) {

    public TrimTier {
        negateRadius = Math.max(0.0, negateRadius);
    }

    /** @return whether this tier opens a negation field */
    public boolean negates() {
        return negateRadius > 0.0;
    }
}
