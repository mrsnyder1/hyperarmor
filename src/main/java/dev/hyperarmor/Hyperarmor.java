package dev.hyperarmor;

import dev.hyperarmor.combat.KatanaItem;
import dev.hyperarmor.combat.Kenjutsu;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ShieldItem;
import net.minecraft.item.ToolMaterial;
import net.minecraft.item.equipment.ArmorMaterial;
import net.minecraft.item.equipment.EquipmentAssetKeys;
import net.minecraft.item.equipment.EquipmentType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

public class Hyperarmor implements ModInitializer {
    public static final String ID = "hyperarmor";
    /** No texture layers are attached to this asset: the armour is drawn by the client part of the mod. */
    private static final ArmorMaterial SAMURAI = new ArmorMaterial(40, Map.of(EquipmentType.HELMET, 3, EquipmentType.CHESTPLATE, 8, EquipmentType.LEGGINGS, 6,
        EquipmentType.BOOTS, 3), 18, SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE, 3f, 0.1f, ItemTags.REPAIRS_IRON_ARMOR, RegistryKey.of(EquipmentAssetKeys.REGISTRY_KEY, id("samurai")));
    private static final ArmorMaterial CRYSTAL = new ArmorMaterial(45, Map.of(EquipmentType.HELMET, 3, EquipmentType.CHESTPLATE, 8, EquipmentType.LEGGINGS, 6,
        EquipmentType.BOOTS, 3), 22, SoundEvents.ITEM_ARMOR_EQUIP_DIAMOND, 3f, 0.1f, ItemTags.REPAIRS_DIAMOND_ARMOR, RegistryKey.of(EquipmentAssetKeys.REGISTRY_KEY, id("knight")));
    private static final ArmorMaterial GILDED = new ArmorMaterial(42, Map.of(EquipmentType.HELMET, 3, EquipmentType.CHESTPLATE, 8, EquipmentType.LEGGINGS, 6,
        EquipmentType.BOOTS, 3), 25, SoundEvents.ITEM_ARMOR_EQUIP_GOLD, 3f, 0.1f, ItemTags.REPAIRS_GOLD_ARMOR, RegistryKey.of(EquipmentAssetKeys.REGISTRY_KEY, id("gold")));
    private static final ArmorMaterial DREAD = new ArmorMaterial(48, Map.of(EquipmentType.HELMET, 3, EquipmentType.CHESTPLATE, 8, EquipmentType.LEGGINGS, 6,
        EquipmentType.BOOTS, 3), 20, SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE, 3f, 0.1f, ItemTags.REPAIRS_IRON_ARMOR, RegistryKey.of(EquipmentAssetKeys.REGISTRY_KEY, id("black")));
    private static final ArmorMaterial VERDANT = new ArmorMaterial(46, Map.of(EquipmentType.HELMET, 3, EquipmentType.CHESTPLATE, 8, EquipmentType.LEGGINGS, 6,
        EquipmentType.BOOTS, 3), 22, SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE, 3f, 0.1f, ItemTags.REPAIRS_DIAMOND_ARMOR, RegistryKey.of(EquipmentAssetKeys.REGISTRY_KEY, id("emerald")));
    private static final ArmorMaterial QUARTZ = new ArmorMaterial(46, Map.of(EquipmentType.HELMET, 3, EquipmentType.CHESTPLATE, 8, EquipmentType.LEGGINGS, 6,
        EquipmentType.BOOTS, 3), 24, SoundEvents.ITEM_ARMOR_EQUIP_DIAMOND, 3f, 0.1f, ItemTags.REPAIRS_DIAMOND_ARMOR, RegistryKey.of(EquipmentAssetKeys.REGISTRY_KEY, id("quartz")));
    private static final ArmorMaterial MAGMA = new ArmorMaterial(46, Map.of(EquipmentType.HELMET, 3, EquipmentType.CHESTPLATE, 8, EquipmentType.LEGGINGS, 6,
        EquipmentType.BOOTS, 3), 18, SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE, 3f, 0.1f, ItemTags.REPAIRS_NETHERITE_ARMOR, RegistryKey.of(EquipmentAssetKeys.REGISTRY_KEY, id("magma")));
    private static final ArmorMaterial CYBORG = new ArmorMaterial(46, Map.of(EquipmentType.HELMET, 3, EquipmentType.CHESTPLATE, 8, EquipmentType.LEGGINGS, 6,
        EquipmentType.BOOTS, 3), 18, SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE, 3f, 0.1f, ItemTags.REPAIRS_NETHERITE_ARMOR, RegistryKey.of(EquipmentAssetKeys.REGISTRY_KEY, id("cyborg")));
    private static final ArmorMaterial GOLEM = new ArmorMaterial(50, Map.of(EquipmentType.HELMET, 3, EquipmentType.CHESTPLATE, 8, EquipmentType.LEGGINGS, 6,
        EquipmentType.BOOTS, 3), 10, SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE, 3f, 0.2f, ItemTags.STONE_TOOL_MATERIALS, RegistryKey.of(EquipmentAssetKeys.REGISTRY_KEY, id("golem")));
    private static final Map<String, Item> ITEMS = new LinkedHashMap<>();

    public static final Item KABUTO = armor("samurai_kabuto", SAMURAI, EquipmentType.HELMET);
    public static final Item HORNED_KABUTO = armor("samurai_horned_kabuto", SAMURAI, EquipmentType.HELMET);
    public static final Item DO = armor("samurai_do", SAMURAI, EquipmentType.CHESTPLATE);
    public static final Item HAIDATE = armor("samurai_haidate", SAMURAI, EquipmentType.LEGGINGS);
    public static final Item SUNEATE = armor("samurai_suneate", SAMURAI, EquipmentType.BOOTS);
    public static final Item KATANA = register("katana", s -> new KatanaItem(ToolMaterial.NETHERITE, 4f, -2.2f, s.rarity(Rarity.RARE).fireproof()));

    public static final Item CROWN_HELM = armor("crystal_crown_helm", CRYSTAL, EquipmentType.HELMET);
    public static final Item CRYSTAL_CUIRASS = armor("crystal_cuirass", CRYSTAL, EquipmentType.CHESTPLATE);
    public static final Item CRYSTAL_TASSETS = armor("crystal_tassets", CRYSTAL, EquipmentType.LEGGINGS);
    public static final Item CRYSTAL_GREAVES = armor("crystal_greaves", CRYSTAL, EquipmentType.BOOTS);
    public static final Item GREATSWORD = register("crystal_greatsword", s -> new KatanaItem(ToolMaterial.NETHERITE, 7f, -3.1f, s.rarity(Rarity.EPIC).fireproof()));

    public static final Item WINGED_HELM = armor("gilded_winged_helm", GILDED, EquipmentType.HELMET);
    public static final Item GILDED_CUIRASS = armor("gilded_cuirass", GILDED, EquipmentType.CHESTPLATE);
    public static final Item GILDED_TASSETS = armor("gilded_tassets", GILDED, EquipmentType.LEGGINGS);
    public static final Item GILDED_GREAVES = armor("gilded_greaves", GILDED, EquipmentType.BOOTS);
    public static final Item LONGSWORD = register("gilded_longsword", s -> new KatanaItem(ToolMaterial.NETHERITE, 4f, -2.4f, s.rarity(Rarity.EPIC).fireproof()));

    public static final Item DREAD_HELM = armor("dread_helm", DREAD, EquipmentType.HELMET);
    public static final Item DREAD_CUIRASS = armor("dread_cuirass", DREAD, EquipmentType.CHESTPLATE);
    public static final Item DREAD_TASSETS = armor("dread_tassets", DREAD, EquipmentType.LEGGINGS);
    public static final Item DREAD_GREAVES = armor("dread_greaves", DREAD, EquipmentType.BOOTS);
    public static final Item DREAD_SWORD = register("dread_longsword", s -> new KatanaItem(ToolMaterial.NETHERITE, 5f, -2.6f, s.rarity(Rarity.EPIC).fireproof()));

    public static final Item EMERALD_HELM = armor("emerald_helm", VERDANT, EquipmentType.HELMET);
    public static final Item EMERALD_CUIRASS = armor("emerald_cuirass", VERDANT, EquipmentType.CHESTPLATE);
    public static final Item EMERALD_TASSETS = armor("emerald_tassets", VERDANT, EquipmentType.LEGGINGS);
    public static final Item EMERALD_GREAVES = armor("emerald_greaves", VERDANT, EquipmentType.BOOTS);
    public static final Item EMERALD_SWORD = register("emerald_sword", s -> new KatanaItem(ToolMaterial.NETHERITE, 4f, -2.4f, s.rarity(Rarity.EPIC).fireproof()));
    /** Blocks like the game's own shield; in the hand it is the great shield of the suit. */
    public static final Item EMERALD_SHIELD = register("emerald_shield", s -> new ShieldItem(s.maxCount(1).rarity(Rarity.EPIC).fireproof().equippableUnswappable(EquipmentSlot.OFFHAND)));

    public static final Item QUARTZ_HELM = armor("quartz_helm", QUARTZ, EquipmentType.HELMET);
    public static final Item QUARTZ_CUIRASS = armor("quartz_cuirass", QUARTZ, EquipmentType.CHESTPLATE);
    public static final Item QUARTZ_TASSETS = armor("quartz_tassets", QUARTZ, EquipmentType.LEGGINGS);
    public static final Item QUARTZ_GREAVES = armor("quartz_greaves", QUARTZ, EquipmentType.BOOTS);
    public static final Item QUARTZ_SWORD = register("quartz_sword", s -> new KatanaItem(ToolMaterial.NETHERITE, 5f, -2.6f, s.rarity(Rarity.EPIC).fireproof()));

    public static final Item MAGMA_HELM = armor("magma_helm", MAGMA, EquipmentType.HELMET);
    public static final Item MAGMA_CUIRASS = armor("magma_cuirass", MAGMA, EquipmentType.CHESTPLATE);
    public static final Item MAGMA_TASSETS = armor("magma_tassets", MAGMA, EquipmentType.LEGGINGS);
    public static final Item MAGMA_GREAVES = armor("magma_greaves", MAGMA, EquipmentType.BOOTS);
    public static final Item MAGMA_SWORD = register("magma_sword", s -> new KatanaItem(ToolMaterial.NETHERITE, 5f, -2.6f, s.rarity(Rarity.EPIC).fireproof()));
    public static final Item CYBER_HELM = armor("cyber_helm", CYBORG, EquipmentType.HELMET);
    public static final Item CYBER_CUIRASS = armor("cyber_cuirass", CYBORG, EquipmentType.CHESTPLATE);
    public static final Item CYBER_TASSETS = armor("cyber_tassets", CYBORG, EquipmentType.LEGGINGS);
    public static final Item CYBER_GREAVES = armor("cyber_greaves", CYBORG, EquipmentType.BOOTS);
    public static final Item CYBER_KATANA = register("cyber_katana", s -> new KatanaItem(ToolMaterial.NETHERITE, 4f, -2.3f, s.rarity(Rarity.EPIC).fireproof()));

    public static final Item GOLEM_HELM = armor("golem_helm", GOLEM, EquipmentType.HELMET);
    public static final Item GOLEM_CUIRASS = armor("golem_cuirass", GOLEM, EquipmentType.CHESTPLATE);
    public static final Item GOLEM_TASSETS = armor("golem_tassets", GOLEM, EquipmentType.LEGGINGS);
    public static final Item GOLEM_GREAVES = armor("golem_greaves", GOLEM, EquipmentType.BOOTS);

    /** The model a piece or sword belongs to, null for anything that is not ours. */
    public static String suit(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        String name = Registries.ITEM.getId(stack.getItem()).getNamespace().equals(ID) ? Registries.ITEM.getId(stack.getItem()).getPath() : "";
        return name.startsWith("crystal_") ? "knight" : name.startsWith("gilded_") ? "gold" : name.startsWith("dread_") ? "black" : name.startsWith("emerald_") ? "emerald" : name.startsWith("quartz_") ? "quartz" : name.startsWith("magma_") ? "magma" : name.startsWith("cyber_") ? "cyborg" : name.startsWith("golem_") ? "golem" : name.startsWith("samurai_") || name.equals("katana") ? "samurai" : null;
    }

    public static boolean isSword(ItemStack stack) { return stack != null && (stack.isOf(KATANA) || stack.isOf(GREATSWORD) || stack.isOf(LONGSWORD) || stack.isOf(DREAD_SWORD) || stack.isOf(EMERALD_SWORD) || stack.isOf(QUARTZ_SWORD) || stack.isOf(MAGMA_SWORD) || stack.isOf(CYBER_KATANA)); }

    public static boolean isShield(ItemStack stack) { return stack != null && stack.isOf(EMERALD_SHIELD); }

    public static Identifier id(String path) { return Identifier.of(ID, path); }

    private static Item armor(String name, ArmorMaterial material, EquipmentType type) {
        return register(name, s -> new ArmorItem(material, type, s.rarity(Rarity.RARE).fireproof()));
    }

    private static Item register(String name, Function<Item.Settings, Item> make) {
        RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, id(name));
        Item item = Registry.register(Registries.ITEM, key, make.apply(new Item.Settings().registryKey(key)));
        ITEMS.put(name, item);
        return item;
    }

    @Override
    public void onInitialize() {
        Kenjutsu.register();
        dev.hyperarmor.combat.StoneFists.register();
        Registry.register(Registries.ITEM_GROUP, id("armor"), FabricItemGroup.builder().displayName(Text.translatable("itemGroup.hyperarmor"))
            .icon(() -> new ItemStack(KABUTO)).entries((context, entries) -> List.copyOf(ITEMS.values()).forEach(entries::add)).build());
    }
}
