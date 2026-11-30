package com.example.demontotem;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class DemonTotemClient implements ClientModInitializer {
    private static KeyBinding leapKey;

    @Override
    public void onInitializeClient() {
        leapKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.demontotem.leap",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_Z,
                KeyBinding.Category.create(Identifier.of(DemonTotemMod.MOD_ID, "main"))));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (leapKey.wasPressed()) {
                if (client.player != null) {
                    ClientPlayNetworking.send(new LeapPayload());
                }
            }
        });
    }
}
