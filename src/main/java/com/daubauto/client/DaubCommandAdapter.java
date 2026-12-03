package com.daubauto.client;

import net.minecraft.client.Minecraft;

/**
 * Real adapter for the Daub easel on the server.
 *
 * Color: sends "/daub color #RRGGBB" through the client connection.
 * Painting: the player turns the camera to the canvas pixel and holds right-click.
 *   The canvas is mapped by two calibrated corners:
 *   top-left (/daubauto calib tl) and bottom-right (/daubauto calib br),
 *   stored as yaw/pitch of the player at the moment of calibration.
 *   The brush size is sent as "/daub brush N" (plugin range 1-24).
 */
public final class DaubCommandAdapter implements DaubAdapter {
    private float tlYaw, tlPitch, brYaw, brPitch;
    private boolean hasTl, hasBr;
    private int lastColor = -1;
    private boolean holding;
    private int lastBrush = -1;
    private boolean canvasOpen;

    /** Saves the current view as a canvas corner. Returns false if there is no player. */
    public boolean calibrate(boolean topLeft) {
        var player = Minecraft.getInstance().player;
        if (player == null) return false;
        if (topLeft) {
            tlYaw = player.getYRot();
            tlPitch = player.getXRot();
            hasTl = true;
        } else {
            brYaw = player.getYRot();
            brPitch = player.getXRot();
            hasBr = true;
        }
        return true;
    }

    public boolean isCalibrated() { return hasTl && hasBr; }

    @Override
    public boolean isReady() {
        return Minecraft.getInstance().player != null && isCalibrated();
    }

    @Override
    public String describe() {
        if (Minecraft.getInstance().player == null) return "нет игрока в мире";
        return "не выполнена калибровка: /daubauto calib tl и /daubauto calib br";
    }

    @Override
    public void selectColor(int paletteIndex) {
        if (paletteIndex == lastColor) return;
        var player = Minecraft.getInstance().player;
        if (player == null || player.connection == null) {
            throw new IllegalStateException("нет подключения к серверу");
        }
        player.connection.sendCommand(String.format("daub color #%06X", DaubPalette.RGB[paletteIndex]));
        lastColor = paletteIndex;
    }

    @Override
    public void openCanvas(int easelSize) {
        if (canvasOpen) return;
        var player = Minecraft.getInstance().player;
        if (player == null || player.connection == null) {
            throw new IllegalStateException("нет подключения к серверу");
        }
        player.connection.sendCommand("daub open " + easelSize);
        canvasOpen = true;
        lastBrush = -1; // a new canvas starts with the default brush
    }

    @Override
    public void closeCanvas() {
        if (!canvasOpen) return;
        canvasOpen = false;
        lastColor = -1;
        var player = Minecraft.getInstance().player;
        if (player != null && player.connection != null) {
            player.connection.sendCommand("daub close");
        }
    }

    @Override
    public void setBrush(int brushSize) {
        int size = Math.max(1, Math.min(24, brushSize)); // plugin range is 1-24
        if (size == lastBrush) return;
        var player = Minecraft.getInstance().player;
        if (player == null || player.connection == null) return;
        player.connection.sendCommand("daub brush " + size);
        lastBrush = size;
    }

    @Override
    public void paint(int x, int y, int canvasSize, int brushSize) {
        var player = Minecraft.getInstance().player;
        if (player == null) throw new IllegalStateException("нет игрока в мире");

        float u = canvasSize <= 1 ? 0f : x / (float) (canvasSize - 1);
        float v = canvasSize <= 1 ? 0f : y / (float) (canvasSize - 1);

        float yaw = tlYaw + wrap(brYaw - tlYaw) * u;
        float pitch = tlPitch + (brPitch - tlPitch) * v;

        player.setYRot(yaw);
        player.setXRot(pitch);
        setUse(true);
    }

    @Override
    public void release() {
        setUse(false);
    }

    private void setUse(boolean down) {
        if (holding == down) return;
        Minecraft.getInstance().options.keyUse.setDown(down);
        holding = down;
    }

    /** Normalizes a yaw difference to [-180, 180). */
    private static float wrap(float degrees) {
        return ((degrees % 360f) + 540f) % 360f - 180f;
    }
}
