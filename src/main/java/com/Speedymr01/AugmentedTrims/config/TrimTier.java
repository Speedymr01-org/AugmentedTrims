package com.Speedymr01.AugmentedTrims.config;

import java.util.List;

/**
 * The powers granted when a given number of armour pieces carry one trim material.
 *
 * @param pieces       the tier key (1-4 pieces of the same material)
 * @param effects      effects granted at this tier
 * @param negateRadius radius of the negation field this tier opens, or 0 for none. Inside it,
 *                     other players lose every trim power whose tier does not itself negate
 */
public record TrimTier(int pieces, List<EffectDefinition> effects, double negateRadius) {

    public TrimTier {
        effects = List.copyOf(effects);
        negateRadius = Math.max(0.0, negateRadius);
    }

    /** @return whether this tier opens a negation field */
    public boolean negates() {
        return negateRadius > 0.0;
    }
}
