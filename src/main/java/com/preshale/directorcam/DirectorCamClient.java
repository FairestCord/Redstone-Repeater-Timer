package com.preshale.directorcam;

import com.mojang.blaze3d.platform.InputConstants;
import com.preshale.directorcam.replay.Editor;
import com.preshale.directorcam.replay.PyroLink;
import com.preshale.directorcam.replay.Recorder;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

public class DirectorCamClient implements ClientModInitializer {
    private static final String CAT = "category.directorcam";

    public static KeyMapping open;
    private static KeyMapping record, edPlay, edBack, edForward, edSlower, edFaster;
    private static KeyMapping stop, playSelected, addKeyframe, zoomIn, zoomOut, rollLeft, rollRight, reset, crash, shake;
    private static final KeyMapping[] shotKeys = new KeyMapping[9];
    private static final KeyMapping[] moveKeys = new KeyMapping[9];

    private static KeyMapping key(String name, int glfwKey) {
        return KeyBindingHelper.registerKeyBinding(new KeyMapping("key.directorcam." + name,
                InputConstants.Type.KEYSYM, glfwKey, CAT));
    }

    @Override
    public void onInitializeClient() {
        DirectorCam.data = DirectorData.load();

        open = key("open", GLFW.GLFW_KEY_K);
        record = key("record", GLFW.GLFW_KEY_F6);
        edPlay = key("editor_play", GLFW.GLFW_KEY_O);
        edBack = key("editor_back", GLFW.GLFW_KEY_LEFT);
        edForward = key("editor_forward", GLFW.GLFW_KEY_RIGHT);
        edSlower = key("editor_slower", GLFW.GLFW_KEY_DOWN);
        edFaster = key("editor_faster", GLFW.GLFW_KEY_UP);
        stop = key("stop", GLFW.GLFW_KEY_KP_0);
        playSelected = key("play_selected", GLFW.GLFW_KEY_KP_ENTER);
        addKeyframe = key("add_keyframe", GLFW.GLFW_KEY_KP_DECIMAL);
        zoomIn = key("zoom_in", GLFW.GLFW_KEY_KP_ADD);
        zoomOut = key("zoom_out", GLFW.GLFW_KEY_KP_SUBTRACT);
        rollLeft = key("roll_left", GLFW.GLFW_KEY_LEFT_BRACKET);
        rollRight = key("roll_right", GLFW.GLFW_KEY_RIGHT_BRACKET);
        reset = key("reset", GLFW.GLFW_KEY_BACKSLASH);
        crash = key("crash", GLFW.GLFW_KEY_KP_DIVIDE);
        shake = key("shake", GLFW.GLFW_KEY_KP_MULTIPLY);
        for (int i = 0; i < 9; i++) {
            shotKeys[i] = key("shot" + (i + 1), GLFW.GLFW_KEY_KP_1 + i);
            moveKeys[i] = key("move" + (i + 1), InputConstants.UNKNOWN.getValue());
        }

        ClientTickEvents.END_CLIENT_TICK.register(DirectorCamClient::tick);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            Editor.tick(mc);
            Recorder.tick(mc);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> {
            Recorder.stop();
            Editor.forget();
            DirectorCam.stop();
        });
        HudRenderCallback.EVENT.register(Hud::render);
        PyroLink.setup();
    }

    private static void tick(Minecraft mc) {
        DirectorData.Settings s = DirectorCam.data.settings;
        DirectorCam.zoomLogPrev = DirectorCam.zoomLog;
        DirectorCam.rollPrev = DirectorCam.roll;

        while (open.consumeClick()) mc.setScreen(new DirectorScreen());
        while (stop.consumeClick()) DirectorCam.stop();
        while (playSelected.consumeClick()) DirectorCam.playMove(DirectorCam.data.selectedMove);
        while (addKeyframe.consumeClick()) DirectorCam.addKeyframe();
        while (reset.consumeClick()) {
            DirectorCam.zoomLog = DirectorCam.zoomLogPrev = 0;
            DirectorCam.roll = DirectorCam.rollPrev = 0;
            DirectorCam.say("Zoom and roll reset");
        }
        while (crash.consumeClick()) DirectorCam.crashZoom();
        while (shake.consumeClick()) DirectorCam.toggleShake();
        while (record.consumeClick()) Recorder.toggle();
        while (edPlay.consumeClick()) if (Editor.isOpen()) Editor.togglePlay();
        while (edBack.consumeClick()) if (Editor.isOpen()) Editor.nudge(Screen.hasShiftDown() ? -5 : -1);
        while (edForward.consumeClick()) if (Editor.isOpen()) Editor.nudge(Screen.hasShiftDown() ? 5 : 1);
        while (edSlower.consumeClick()) if (Editor.isOpen()) Editor.changeSpeed(-1);
        while (edFaster.consumeClick()) if (Editor.isOpen()) Editor.changeSpeed(1);
        for (int i = 0; i < 9; i++) {
            while (shotKeys[i].consumeClick()) DirectorCam.cutToShot(i);
            while (moveKeys[i].consumeClick()) DirectorCam.playMove(i);
        }

        if (mc.screen == null) {
            double zoomStep = 0.06 * s.zoomSpeed;
            if (zoomIn.isDown()) DirectorCam.zoomLog -= zoomStep;
            if (zoomOut.isDown()) DirectorCam.zoomLog += zoomStep;
            DirectorCam.zoomLog = Mth.clamp(DirectorCam.zoomLog, -3.5, 0.9);
            float rollStep = (float) (s.rollSpeed * 0.05);
            if (rollLeft.isDown()) DirectorCam.roll -= rollStep;
            if (rollRight.isDown()) DirectorCam.roll += rollStep;
            DirectorCam.roll = Mth.clamp(DirectorCam.roll, -180f, 180f);
        }
    }
}
