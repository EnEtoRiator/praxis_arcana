package ru.enetoriator.praxis_arcana.client.gui.skill_tree;

import net.minecraft.util.Mth;

public final class SkillTreeViewport {

    public static final float MIN_ZOOM = 0.45f;
    public static final float MAX_ZOOM = 2.20f;
    private static final double DRAG_THRESHOLD_PX = 4.0;

    private final int sidebarWidth;
    private int screenWidth;
    private int screenHeight;

    private double panX = 0.0;
    private double panY = 0.0;
    private float zoom = 1.0f;

    private boolean dragging = false;
    private int dragButton = -1;
    private double dragDistance = 0.0;

    public SkillTreeViewport(int sidebarWidth) {
        this.sidebarWidth = sidebarWidth;
    }

    public void updateBounds(int width, int height) {
        this.screenWidth = width;
        this.screenHeight = height;
    }

    public int canvasLeft() {
        return this.sidebarWidth;
    }

    public int screenWidth() {
        return this.screenWidth;
    }

    public int screenHeight() {
        return this.screenHeight;
    }

    public double panX() {
        return this.panX;
    }

    public double panY() {
        return this.panY;
    }

    public float zoom() {
        return this.zoom;
    }

    public double centerX() {
        return canvasLeft() + (this.screenWidth - canvasLeft()) / 2.0 + this.panX;
    }

    public double centerY() {
        return this.screenHeight / 2.0 + this.panY;
    }

    public int worldToScreenX(double worldX) {
        return (int) Math.round(centerX() + worldX * this.zoom);
    }

    public int worldToScreenY(double worldY) {
        return (int) Math.round(centerY() + worldY * this.zoom);
    }

    public boolean isRectVisible(int centerX, int centerY, int halfExtent) {
        return centerX + halfExtent >= canvasLeft()
                && centerX - halfExtent <= this.screenWidth
                && centerY + halfExtent >= 0
                && centerY - halfExtent <= this.screenHeight;
    }

    public void resetView() {
        this.panX = 0.0;
        this.panY = 0.0;
        this.zoom = 1.0f;
    }

    public void beginDrag(int button) {
        this.dragging = true;
        this.dragButton = button;
        this.dragDistance = 0.0;
    }

    public boolean isDragging(int button) {
        return this.dragging && this.dragButton == button;
    }

    public void panBy(double dragX, double dragY) {
        this.panX += dragX;
        this.panY += dragY;
        this.dragDistance += Math.hypot(dragX, dragY);
    }

    public boolean endDrag() {
        boolean wasSignificantDrag = this.dragDistance >= DRAG_THRESHOLD_PX;
        this.dragging = false;
        this.dragButton = -1;
        this.dragDistance = 0.0;
        return wasSignificantDrag;
    }

    public void zoomAt(double mouseX, double mouseY, double scrollDelta) {
        float prevZoom = this.zoom;
        float nextZoom = Mth.clamp(prevZoom + (float) scrollDelta * 0.12f, MIN_ZOOM, MAX_ZOOM);
        if (nextZoom == prevZoom) return;

        double ratio = nextZoom / prevZoom;
        double pivotX = canvasLeft() + (this.screenWidth - canvasLeft()) / 2.0;
        double pivotY = this.screenHeight / 2.0;

        this.panX = (this.panX - (mouseX - pivotX)) * ratio + (mouseX - pivotX);
        this.panY = (this.panY - (mouseY - pivotY)) * ratio + (mouseY - pivotY);
        this.zoom = nextZoom;
    }
}