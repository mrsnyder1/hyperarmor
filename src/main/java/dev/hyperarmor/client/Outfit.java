package dev.hyperarmor.client;

import dev.hyperarmor.Hyperarmor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.item.ItemStack;

/** Which suit each worn piece and the sword belong to (null where there is none), and which meshes that shows. A mesh is called "suit/bone". */
record Outfit(String head, String chest, String legs, String feet, boolean horns, String sword, boolean twoHanded, boolean swordLeft, boolean shield) {
    /** The great shield in a right hand, which only carries it. */
    static final String SHIELD = "emerald/emshield";

    static Outfit of(BipedEntityRenderState s) {
        HeldStacks held = (HeldStacks) s;
        boolean right = Hyperarmor.isSword(held.hyperarmor$right()), left = Hyperarmor.isSword(held.hyperarmor$left()), shield = Hyperarmor.isShield(held.hyperarmor$left());
        boolean busy = s.isUsingItem && !shield || s.isSwimming || s.isGliding || s.hasVehicle || s.leaningPitch > 0;
        return new Outfit(Hyperarmor.suit(s.equippedHeadStack), Hyperarmor.suit(s.equippedChestStack), Hyperarmor.suit(s.equippedLegsStack), Hyperarmor.suit(s.equippedFeetStack),
            s.equippedHeadStack.isOf(Hyperarmor.HORNED_KABUTO), right || left ? Hyperarmor.suit(right ? held.hyperarmor$right() : held.hyperarmor$left()) : null,
            (right && (held.hyperarmor$left().isEmpty() || shield) || left && held.hyperarmor$right().isEmpty()) && !busy, left && !right, shield);
    }

    static String sword(ItemStack s) { return Hyperarmor.isSword(s) ? swordMesh(Hyperarmor.suit(s)) : null; }

    static String swordMesh(String suit) { return "cyborg".equals(suit) ? "cyborg/cykatana" : "magma".equals(suit) ? "magma/magmasword" : "quartz".equals(suit) ? "quartz/qsword" : "emerald".equals(suit) ? "emerald/emsword" : "black".equals(suit) ? "black/blacksword" : "gold".equals(suit) ? "gold/longsword" : "knight".equals(suit) ? "knight/greatsword" : "samurai/katana"; }

    static String bone(String mesh) { return mesh.substring(mesh.indexOf('/') + 1); }

    boolean helmet() { return head != null; }

    boolean katana() { return sword != null; }

    /** Sparks rise from the magma knight, once he wears the breastplate. */
    boolean smoulders() { return "magma".equals(chest); }

    /** The great blade, which is planted, shouldered and swung differently. */
    boolean heavy() { return "knight".equals(sword); }

    boolean cape() { return "knight".equals(chest) || "gold".equals(chest) || "black".equals(chest) || "emerald".equals(chest); }

    /** The magma knight's torn skirt hangs from the belt, behind and at the sides. */
    boolean skirt() { return "magma".equals(legs); }

    /** With any piece below the neck the blocky body gives way to the human one, dressed in cloth under the armour. */
    boolean robe() { return chest != null || legs != null || feet != null; }

    boolean any() { return robe() || helmet() || katana() || shield; }

    List<String> bones() {
        List<String> b = new ArrayList<>();
        if (head != null) {
            b.add(head + "/head");
            if (!head.equals("samurai")) b.add(head + "/headc");
        }
        if (horns) b.add("samurai/oxhorns");
        if (robe()) {
            String top = chest != null ? chest : legs != null ? legs : feet, low = legs != null ? legs : feet != null ? feet : chest;
            b.add(top + "/bodyc");
            for (String s : new String[] {"armc", "forec", "handc", "openc"}) sided(b, top, s);
            for (String s : new String[] {"legc", "shinc"}) sided(b, low, s);
            sided(b, feet != null ? feet : low, "footc");
        }
        if (chest != null) {
            b.add(chest + "/body");
            if (chest.equals("samurai")) b.add("samurai/saya");
            if (cape()) b.add(chest + "/cape");
            if (chest.equals("magma")) { b.add("magma/sodex"); b.add("magma/sodey"); }      // spikes on the left shoulder, lava over the right
            if (chest.equals("quartz")) b.add("quartz/sodex");       // the points that grow on the left shoulder only
            if (chest.equals("golem")) for (String s : new String[] {"sodex", "sodey", "forex", "forey"}) b.add("golem/" + s);      // moss does not grow the same on both sides
            for (String s : new String[] {"arm", "sode", "elbow", "fore", "hand", "open"}) sided(b, chest, s);
        }
        if (legs != null) {
            for (int i = 0; i < Rig.panelAngles(legs).length; i++) b.add(legs + "/kz" + i);
            if (legs.equals("black") || legs.equals("emerald") || legs.equals("quartz") || skirt()) b.add(legs + "/tabard");
            if (skirt()) b.add("magma/cape");
            if (legs.equals("cyborg") || legs.equals("golem")) b.add(legs + "/hips");
            if (legs.equals("golem")) { b.add("golem/legx"); b.add("golem/legy"); }
            sided(b, legs, "leg");
        }
        if (feet != null) {
            if (feet.equals("golem")) for (String s : new String[] {"shinx", "shiny", "footx", "footy"}) b.add("golem/" + s);
            sided(b, feet, "shin");
            sided(b, feet, "foot");
        }
        if (katana()) b.add(swordMesh(sword));
        if (shield) b.add(SHIELD);
        return b;
    }

    private static void sided(List<String> b, String suit, String name) {
        b.add(suit + "/" + name);
        b.add(suit + "/" + name + "_r");
    }
}
