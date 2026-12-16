package io.github.gustavothemyus.vestiarium.ai;

import io.github.gustavothemyus.vestiarium.piece.Slot;

/**
 * What the AI is asked to do with a photo. One pose per kind of piece, so all shirts come out alike, all shoes
 * alike and so on; background, light and the rule of not changing the item are the same for every one.
 */
public final class PhotoPrompt {

    private static final String SHARED = " Pure white background, even studio light and a soft, realistic drop shadow "
            + "underneath. The whole item fits inside the frame with the same margin on every side, filling about "
            + "three quarters of it. Keep the exact colors, material texture, pattern, print, logos, buttons, zippers, "
            + "stitching, shape and proportions unchanged. Do not add, remove or invent anything. No person, no "
            + "mannequin, no hanger, no props, no text.";

    private PhotoPrompt() {
    }

    /** Without a kind (older app versions) the piece is treated as a garment. */
    public static String of(Slot slot) {
        return "Recreate the item in this photo as a clean e-commerce product photo. " + pose(slot) + SHARED;
    }

    private static String pose(Slot slot) {
        if (slot == Slot.CALCADO) {
            return "It is footwear: show the pair side by side, seen from a three-quarter front angle, toes pointing "
                    + "to the lower left. If only one shoe is visible, complete the matching pair.";
        }
        if (slot == Slot.BOLSA) {
            return "It is a bag: show it standing upright, seen straight from the front, with the handles or strap "
                    + "neatly arranged above it.";
        }
        if (slot == Slot.ACESSORIO) {
            return "It is an accessory: show it seen from directly above, neatly arranged and centered.";
        }
        if (slot == Slot.BASE) {
            return "It is a bottom garment (trousers, shorts or skirt): show it laid flat, seen from the front, "
                    + "waistband at the top, perfectly straight and symmetrical, with wrinkles smoothed out.";
        }
        return "It is a garment: show it laid flat, seen from the front, neckline at the top, perfectly straight and "
                + "symmetrical, sleeves relaxed down along the sides, with wrinkles and folds smoothed out.";
    }
}
