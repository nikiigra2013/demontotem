package com.example.demontotem;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributeModifier.Operation;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;
import net.minecraft.util.math.Vec3d;

public class DemonTotemMod implements ModInitializer {
    public static final String MOD_ID = "demontotem";

    // ====== НАСТРОЙКИ ======
    /** +2 к урону (1 сердце). */
    private static final double DAMAGE_BONUS = 2.0;
    /** -15% к силе прыжка. */
    private static final double JUMP_MULT = -0.15;
    /** -2% к скорости. */
    private static final double SPEED_MULT = -0.02;
    /** Вертикальная скорость рывка. ~1.34 даёт примерно 10 блоков высоты. Подкрути при желании. */
    private static final double LEAP_VELOCITY = 1.34;
    /** Перезарядка рывка в тиках (240 = 12 секунд). */
    private static final int LEAP_COOLDOWN_TICKS = 240;
    // =======================

    private static final Identifier DAMAGE_ID = Identifier.of(MOD_ID, "totem_damage");
    private static final Identifier JUMP_ID = Identifier.of(MOD_ID, "totem_jump");
    private static final Identifier SPEED_ID = Identifier.of(MOD_ID, "totem_speed");

    public static Item DEMON_TOTEM;

    @Override
    public void onInitialize() {
        Identifier id = Identifier.of(MOD_ID, "demon_totem");
        RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, id);
        DEMON_TOTEM = Registry.register(Registries.ITEM, key,
                new Item(new Item.Settings().registryKey(key).maxCount(1).rarity(Rarity.EPIC)));

        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> entries.add(DEMON_TOTEM));

        // Эффекты, пока тотем в руке (основной или второй)
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                boolean holding = holdingTotem(player) != null;
                apply(player, EntityAttributes.ATTACK_DAMAGE, DAMAGE_ID, DAMAGE_BONUS, Operation.ADD_VALUE, holding);
                apply(player, EntityAttributes.JUMP_STRENGTH, JUMP_ID, JUMP_MULT, Operation.ADD_MULTIPLIED_TOTAL, holding);
                apply(player, EntityAttributes.MOVEMENT_SPEED, SPEED_ID, SPEED_MULT, Operation.ADD_MULTIPLIED_TOTAL, holding);
            }
        });

        // Нажатие Z
        PayloadTypeRegistry.playC2S().register(LeapPayload.ID, LeapPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(LeapPayload.ID, (payload, context) -> {
            ServerPlayerEntity player = context.player();
            ItemStack totem = holdingTotem(player);
            if (totem == null) return;
            if (!player.isOnGround()) return;
            if (player.getItemCooldownManager().isCoolingDown(totem)) return;

            Vec3d v = player.getVelocity();
            player.setVelocity(v.x, LEAP_VELOCITY, v.z);
                        player.networkHandler.sendPacket(new EntityVelocityUpdateS2CPacket(player));
            player.getItemCooldownManager().set(totem, LEAP_COOLDOWN_TICKS);
        });
    }

    private static ItemStack holdingTotem(ServerPlayerEntity player) {
        if (player.getMainHandStack().isOf(DEMON_TOTEM)) return player.getMainHandStack();
        if (player.getOffHandStack().isOf(DEMON_TOTEM)) return player.getOffHandStack();
        return null;
    }

    private static void apply(ServerPlayerEntity player, RegistryEntry<EntityAttribute> attr,
                              Identifier id, double value, Operation op, boolean active) {
        EntityAttributeInstance inst = player.getAttributeInstance(attr);
        if (inst == null) return;
        boolean has = inst.hasModifier(id);
        if (active && !has) {
            inst.addTemporaryModifier(new EntityAttributeModifier(id, value, op));
        } else if (!active && has) {
            inst.removeModifier(id);
        }
    }
}
