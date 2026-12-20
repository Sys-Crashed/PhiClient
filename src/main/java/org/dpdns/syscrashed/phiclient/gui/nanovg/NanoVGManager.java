package org.dpdns.syscrashed.phiclient.gui.nanovg;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

import org.dpdns.syscrashed.phiclient.PhiClient;
import org.dpdns.syscrashed.phiclient.gui.layout.PhiSkew;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.Font;
import org.dpdns.syscrashed.phiclient.gui.nanovg.font.FontManager;
import org.dpdns.syscrashed.phiclient.i18n.PhiI18n;
import org.dpdns.syscrashed.phiclient.logger.PhiLogger;
import org.lwjgl.BufferUtils;
import org.lwjgl.nanovg.NSVGImage;
import org.lwjgl.nanovg.NVGColor;
import org.lwjgl.nanovg.NVGPaint;
import org.lwjgl.nanovg.NanoSVG;
import org.lwjgl.nanovg.NanoVG;
import org.lwjgl.nanovg.NanoVGGL2;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.system.MemoryUtil;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
/**
 * The facade of the NanoVG layer
 * (package {@code org.dpdns.syscrashed.phiclient.gui.nanovg}).
 *
 * <p>Every public method of this class is a delegation to one of the four collaborators:</p>
 * <ul>
 *   <li>{@link NvgContextLifecycle} - the lazily created context and the GL state protection.</li>
 *   <li>{@link NvgStateScope} - the save / restore pair, the transformations and the clips.</li>
 *   <li>{@link NvgShapeRenderer} - the shapes, the paths and the images.</li>
 *   <li>{@link NvgTextRenderer} - the text, its measurement and its shortening.</li>
 * </ul>
 *
 * <p>The signatures of this class are the ones the whole interface uses, so no caller has to know
 * about the split. The context stays lazy: it is created at the moment the GUI draws its first
 * frame and never during {@code Minecraft#startGame}.</p>
 */
public final class NanoVGManager implements NvgScope.State {

    /** The lifecycle of the NanoVG context. */
    private final NvgContextLifecycle lifecycle = new NvgContextLifecycle();

    /** The reusable color objects (shared by the shape and the text renderer). */
    private final NvgColors colors = new NvgColors();

    /** The state helpers (save / restore / transform / clip). */
    private final NvgStateScope state = new NvgStateScope(this.lifecycle);

    /** The shapes, the paths and the images. */
    private final NvgShapeRenderer shapes = new NvgShapeRenderer(this.lifecycle, this.colors, this.state);

    /** The text. */
    private final NvgTextRenderer texts = new NvgTextRenderer(this.lifecycle, this.colors);

    public NanoVGManager() {
        // The images live in the shape renderer, but they have to be released before the context
        // is destroyed - the lifecycle owns that order.
        this.lifecycle.setImageCleanup(this.shapes::dispose);
    }

    public boolean ensureReady() {
        return this.lifecycle.ensureReady();
    }

    public boolean isReady() {
        return this.lifecycle.isReady();
    }

    public long getContext() {
        return this.lifecycle.getContext();
    }

    public void shutdown() {
        this.lifecycle.shutdown();
    }

    public void setupAndDraw(Runnable task, boolean scale) {
        this.lifecycle.setupAndDraw(task, scale);
    }

    public void save() {
        this.state.save();
    }

    public void restore() {
        this.state.restore();
    }

    public void translate(float x, float y) {
        this.state.translate(x, y);
    }

    public void scale(float x, float y) {
        this.state.scale(x, y);
    }

    public void skewX(float degrees) {
        this.state.skewX(degrees);
    }

    public void rotate(float degrees) {
        this.state.rotate(degrees);
    }

    public void scissor(float x, float y, float width, float height) {
        this.state.scissor(x, y, width, height);
    }

    public void intersectScissor(float x, float y, float width, float height) {
        this.state.intersectScissor(x, y, width, height);
    }

    public void resetScissor() {
        this.state.resetScissor();
    }

    public void drawRect(float x, float y, float width, float height, int argb) {
        this.shapes.drawRect(x, y, width, height, argb);
    }

    public void drawRoundedRect(float x, float y, float width, float height, float radius, int argb) {
        this.shapes.drawRoundedRect(x, y, width, height, radius, argb);
    }

    public void drawRoundedRectOutline(float x, float y, float width, float height, float radius, float lineWidth, int argb) {
        this.shapes.drawRoundedRectOutline(x, y, width, height, radius, lineWidth, argb);
    }

    public void drawRoundedRectVarying(float x, float y, float width, float height, float topLeft, float topRight, float bottomRight, float bottomLeft, int argb) {
        this.shapes.drawRoundedRectVarying(x, y, width, height, topLeft, topRight, bottomRight, bottomLeft, argb);
    }

    public void drawGradientRoundedRect(float x, float y, float width, float height, float radius, int from, int to) {
        this.shapes.drawGradientRoundedRect(x, y, width, height, radius, from, to);
    }

    public void beginPath() {
        this.shapes.beginPath();
    }

    public void moveTo(float x, float y) {
        this.shapes.moveTo(x, y);
    }

    public void lineTo(float x, float y) {
        this.shapes.lineTo(x, y);
    }

    /**
     * Appends a quadratic Bezier segment to the current path.
     *
     * @param controlX the control point x.
     * @param controlY the control point y.
     * @param x        the end point x.
     * @param y        the end point y.
     */
    public void quadTo(float controlX, float controlY, float x, float y) {
        this.shapes.quadTo(controlX, controlY, x, y);
    }

    /**
     * Appends a cubic Bezier segment to the current path.
     *
     * @param control1X the first control point x.
     * @param control1Y the first control point y.
     * @param control2X the second control point x.
     * @param control2Y the second control point y.
     * @param x         the end point x.
     * @param y         the end point y.
     */
    public void bezierTo(float control1X, float control1Y, float control2X, float control2Y,
                         float x, float y) {
        this.shapes.bezierTo(control1X, control1Y, control2X, control2Y, x, y);
    }

    /**
     * Sets the winding of the most recently closed sub-path.
     *
     * @param winding {@code NanoVG.NVG_SOLID} or {@code NanoVG.NVG_HOLE}.
     */
    public void pathWinding(int winding) {
        this.shapes.pathWinding(winding);
    }

    public void closePath() {
        this.shapes.closePath();
    }

    public void addRoundedRect(float x, float y, float width, float height, float radius) {
        this.shapes.addRoundedRect(x, y, width, height, radius);
    }

    public void arc(float centerX, float centerY, float radius, float startAngle, float endAngle, int direction) {
        this.shapes.arc(centerX, centerY, radius, startAngle, endAngle, direction);
    }

    public void fillPath(int argb) {
        this.shapes.fillPath(argb);
    }

    public void fillPathRadialGradient(float centerX, float centerY, float radius, int inner, int outer) {
        this.shapes.fillPathRadialGradient(centerX, centerY, radius, inner, outer);
    }

    public void fillPathGradient(int from, int to, float x1, float y1, float x2, float y2) {
        this.shapes.fillPathGradient(from, to, x1, y1, x2, y2);
    }

    public void strokePath(int argb, float lineWidth) {
        this.shapes.strokePath(argb, lineWidth);
    }

    public void drawCircle(float centerX, float centerY, float radius, int argb) {
        this.shapes.drawCircle(centerX, centerY, radius, argb);
    }

    public void drawLine(float x1, float y1, float x2, float y2, int argb, float lineWidth) {
        this.shapes.drawLine(x1, y1, x2, y2, argb, lineWidth);
    }

    public void drawSkewRect(float x, float y, float width, float height, float radius, int argb) {
        this.shapes.drawSkewRect(x, y, width, height, radius, argb);
    }

    public void drawSkewRectGradient(float x, float y, float width, float height, float radius, int from, int to) {
        this.shapes.drawSkewRectGradient(x, y, width, height, radius, from, to);
    }

    public void setGlobalAlpha(float alpha) {
        this.state.setGlobalAlpha(alpha);
    }

    public void resetGlobalAlpha() {
        this.state.resetGlobalAlpha();
    }

    public int createImageFromHandle(int glTexture, int width, int height) {
        return this.shapes.createImageFromHandle(glTexture, width, height);
    }

    public int getImageFromHandle(int glTexture, int width, int height) {
        return this.shapes.getImageFromHandle(glTexture, width, height);
    }

    public void deleteImage(int image) {
        this.shapes.deleteImage(image);
    }

    public void drawImage(int image, float x, float y, float width, float height, float alpha) {
        this.shapes.drawImage(image, x, y, width, height, alpha);
    }

    public int getSvgImage(String resourcePath, float size, int tint) {
        return this.shapes.getSvgImage(resourcePath, size, tint);
    }

    public int getRasterImage(String resourcePath) {
        return this.shapes.getRasterImage(resourcePath);
    }

    public int getFileImage(File file) {
        return this.shapes.getFileImage(file);
    }

    /**
     * Returns the image handle of a file decoded down to {@code maxEdge} pixels.
     *
     * @param file    the image file.
     * @param maxEdge the largest allowed edge of the decoded texture.
     * @return the NanoVG image handle (0 on failure).
     */
    public int getFileImage(File file, int maxEdge) {
        return this.shapes.getFileImage(file, maxEdge);
    }

    public int[] getFileImageSize(File file) {
        return this.shapes.getFileImageSize(file);
    }

    /**
     * Returns the pixel size of a file that was uploaded at the given maximum edge.
     *
     * @param file    the image file.
     * @param maxEdge the maximum edge the file was uploaded with.
     * @return the size as {@code {width, height}}, or {@code null} when it was not uploaded yet.
     */
    public int[] getFileImageSize(File file, int maxEdge) {
        return this.shapes.getFileImageSize(file, maxEdge);
    }

    /**
     * Releases every cached texture of a file that was deleted from the gallery.
     *
     * @param file the deleted file.
     */
    public void releaseFileImages(File file) {
        this.shapes.releaseFileImages(file);
    }

    /**
     * Forgets the verified stamp of the textures of a file, so the next lookup re-reads the file
     * and re-uploads it when it was replaced under the same name. The textures are kept, because
     * the owner may still be drawing them in the frame the change was noticed.
     *
     * @param file the file that changed on disk.
     */
    public void invalidateFileImages(File file) {
        this.shapes.invalidateFileImages(file);
    }

    public void drawText(String text, float x, float y, int argb, float size, Font font) {
        this.texts.drawText(text, x, y, argb, size, font);
    }

    public void drawTextAligned(String text, float x, float y, int align, int argb, float size, Font font) {
        this.texts.drawTextAligned(text, x, y, align, argb, size, font);
    }

    public void drawTextCentered(String text, float centerX, float y, int argb, float size, Font font) {
        this.texts.drawTextCentered(text, centerX, y, argb, size, font);
    }

    public float textWidth(String text, float size, Font font) {
        return this.texts.textWidth(text, size, font);
    }

    public String limitText(String text, float size, Font font, float maxWidth) {
        return this.texts.limitText(text, size, font, maxWidth);
    }

    public void addRoundedRectVarying(float x, float y, float width, float height,
                                      float topLeft, float topRight, float bottomRight, float bottomLeft) {
        this.shapes.addRoundedRectVarying(x, y, width, height,
                topLeft, topRight, bottomRight, bottomLeft);
    }

    public void drawSkewRectGradientDiagonal(float x, float y, float width, float height, float radius,
                                             int from, int to) {
        this.shapes.drawSkewRectGradientDiagonal(x, y, width, height, radius, from, to);
    }

    public void drawImageRegion(int image, float x, float y, float width, float height, float radius,
                                float regionX, float regionY, float regionWidth, float regionHeight,
                                float textureWidth, float textureHeight, float alpha) {
        this.shapes.drawImageRegion(image, x, y, width, height, radius,
                regionX, regionY, regionWidth, regionHeight, textureWidth, textureHeight, alpha);
    }
}
