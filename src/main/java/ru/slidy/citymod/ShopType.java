package ru.slidy.citymod;

import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.text.Text;
import net.minecraft.village.VillagerProfession;

/**
 * City shopkeepers. Every shopkeeper is a vanilla villager with a matching profession
 * (that gives the right outfit) and a custom name; the name + profession pair identifies
 * a city NPC, so the player can't get our shop screen from random villagers.
 */
public enum ShopType {
    WEAPONSMITH("Оружейник", "ОРУЖЕЙНИК", VillagerProfession.WEAPONSMITH, 110),
    KEYMAKER("Мастер ключей", "МАСТЕР КЛЮЧЕЙ", VillagerProfession.TOOLSMITH, 100),
    BUYER("Скупщик", "СКУПЩИК", VillagerProfession.BUTCHER, 125);

    private final String npcName;
    private final String signText;
    private final VillagerProfession profession;
    private final int sellPercent;

    ShopType(String npcName, String signText, VillagerProfession profession, int sellPercent) {
        this.npcName = npcName;
        this.signText = signText;
        this.profession = profession;
        this.sellPercent = sellPercent;
    }

    public String npcName() {
        return npcName;
    }

    public String signText() {
        return signText;
    }

    public VillagerProfession profession() {
        return profession;
    }

    /** Percent of the base price this shopkeeper pays when buying items from the player. */
    public int sellPercent() {
        return sellPercent;
    }

    public static ShopType fromVillager(VillagerEntity villager) {
        if (!villager.hasCustomName()) {
            return null;
        }
        Text customName = villager.getCustomName();
        if (customName == null) {
            return null;
        }
        String name = customName.getString();
        VillagerProfession profession = villager.getVillagerData().getProfession();
        for (ShopType type : values()) {
            if (type.npcName.equals(name) && type.profession == profession) {
                return type;
            }
        }
        return null;
    }
}
