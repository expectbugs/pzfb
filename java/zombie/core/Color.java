/*
 * Decompiled with CFR 0.152.
 */
package zombie.core;

import java.io.IOException;
import java.io.Serializable;
import java.nio.ByteBuffer;
import zombie.UsedFromLua;
import zombie.core.Colors;
import zombie.core.math.PZMath;
import zombie.core.textures.ColorInfo;
import zombie.core.utils.Bits;

@UsedFromLua
public final class Color
implements Serializable {
    private static final long serialVersionUID = 1393939L;
    public static final Color transparent = new Color(0.0f, 0.0f, 0.0f, 0.0f);
    public static final Color white = new Color(1.0f, 1.0f, 1.0f, 1.0f);
    public static final Color yellow = new Color(1.0f, 1.0f, 0.0f, 1.0f);
    public static final Color red = new Color(1.0f, 0.0f, 0.0f, 1.0f);
    public static final Color purple = new Color(196.0f, 0.0f, 171.0f);
    public static final Color blue = new Color(0.0f, 0.0f, 1.0f, 1.0f);
    public static final Color green = new Color(0.0f, 1.0f, 0.0f, 1.0f);
    public static final Color black = new Color(0.0f, 0.0f, 0.0f, 1.0f);
    public static final Color gray = new Color(0.5f, 0.5f, 0.5f, 1.0f);
    public static final Color cyan = new Color(0.0f, 1.0f, 1.0f, 1.0f);
    public static final Color darkGray = new Color(0.3f, 0.3f, 0.3f, 1.0f);
    public static final Color lightGray = new Color(0.7f, 0.7f, 0.7f, 1.0f);
    public static final Color pink = new Color(255, 175, 175, 255);
    public static final Color orange = new Color(255, 200, 0, 255);
    public static final Color magenta = new Color(255, 0, 255, 255);
    public static final Color darkGreen = new Color(22, 113, 20, 255);
    public static final Color lightGreen = new Color(55, 148, 53, 255);
    public float a = 1.0f;
    public float b;
    public float g;
    public float r;

    public float getR() {
        return this.r;
    }

    public float getG() {
        return this.g;
    }

    public float getB() {
        return this.b;
    }

    public Color() {
    }

    public Color(Color color) {
        if (color == null) {
            this.r = 0.0f;
            this.g = 0.0f;
            this.b = 0.0f;
            this.a = 1.0f;
            return;
        }
        this.r = color.r;
        this.g = color.g;
        this.b = color.b;
        this.a = color.a;
    }

    public Color(float r, float g, float b) {
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = 1.0f;
    }

    public Color(float r, float g, float b, float a) {
        this.r = PZMath.clamp(r, 0.0f, 1.0f);
        this.g = PZMath.clamp(g, 0.0f, 1.0f);
        this.b = PZMath.clamp(b, 0.0f, 1.0f);
        this.a = PZMath.clamp(a, 0.0f, 1.0f);
    }

    public Color(Color colorA, Color colorB, float delta) {
        float r = (colorB.r - colorA.r) * delta;
        float g = (colorB.g - colorA.g) * delta;
        float b = (colorB.b - colorA.b) * delta;
        float a = (colorB.a - colorA.a) * delta;
        this.r = colorA.r + r;
        this.g = colorA.g + g;
        this.b = colorA.b + b;
        this.a = colorA.a + a;
    }

    public void setColor(Color colorA, Color colorB, float delta) {
        float r = (colorB.r - colorA.r) * delta;
        float g = (colorB.g - colorA.g) * delta;
        float b = (colorB.b - colorA.b) * delta;
        float a = (colorB.a - colorA.a) * delta;
        this.r = colorA.r + r;
        this.g = colorA.g + g;
        this.b = colorA.b + b;
        this.a = colorA.a + a;
    }

    public Color(int r, int g, int b) {
        this.r = (float)r / 255.0f;
        this.g = (float)g / 255.0f;
        this.b = (float)b / 255.0f;
        this.a = 1.0f;
    }

    public Color(int r, int g, int b, int a) {
        this.r = (float)r / 255.0f;
        this.g = (float)g / 255.0f;
        this.b = (float)b / 255.0f;
        this.a = (float)a / 255.0f;
    }

    public Color(int value) {
        int b = (value & 0xFF0000) >> 16;
        int g = (value & 0xFF00) >> 8;
        int r = value & 0xFF;
        int a = (value & 0xFF000000) >> 24;
        if (a < 0) {
            a += 256;
        }
        if (a == 0) {
            a = 255;
        }
        this.r = (float)r / 255.0f;
        this.g = (float)g / 255.0f;
        this.b = (float)b / 255.0f;
        this.a = (float)a / 255.0f;
    }

    @Deprecated
    public void fromColor(int valueABGR) {
        int b = (valueABGR & 0xFF0000) >> 16;
        int g = (valueABGR & 0xFF00) >> 8;
        int r = valueABGR & 0xFF;
        int a = (valueABGR & 0xFF000000) >> 24;
        if (a < 0) {
            a += 256;
        }
        if (a == 0) {
            a = 255;
        }
        this.r = (float)r / 255.0f;
        this.g = (float)g / 255.0f;
        this.b = (float)b / 255.0f;
        this.a = (float)a / 255.0f;
    }

    public void setABGR(int valueABGR) {
        Color.abgrToColor(valueABGR, this);
    }

    public static Color abgrToColor(int valueABGR, Color result) {
        int a = valueABGR >> 24 & 0xFF;
        int b = valueABGR >> 16 & 0xFF;
        int g = valueABGR >> 8 & 0xFF;
        int r = valueABGR & 0xFF;
        float byteToFloatChannel = 0.003921569f;
        float rc = 0.003921569f * (float)r;
        float gc = 0.003921569f * (float)g;
        float bc = 0.003921569f * (float)b;
        float ac = 0.003921569f * (float)a;
        result.r = rc;
        result.g = gc;
        result.b = bc;
        result.a = ac;
        return result;
    }

    public static int colorToABGR(Color val) {
        return Color.colorToABGR(val.r, val.g, val.b, val.a);
    }

    public static int colorToABGR(ColorInfo val) {
        return Color.colorToABGR(val.r, val.g, val.b, val.a);
    }

    public static int colorToABGR(float r, float g, float b, float a) {
        r = PZMath.clamp(r, 0.0f, 1.0f);
        g = PZMath.clamp(g, 0.0f, 1.0f);
        b = PZMath.clamp(b, 0.0f, 1.0f);
        a = PZMath.clamp(a, 0.0f, 1.0f);
        float floatChannelToByte = 255.0f;
        int byteR = (int)(r * 255.0f);
        int byteG = (int)(g * 255.0f);
        int byteB = (int)(b * 255.0f);
        int byteA = (int)(a * 255.0f);
        return (byteA & 0xFF) << 24 | (byteB & 0xFF) << 16 | (byteG & 0xFF) << 8 | byteR & 0xFF;
    }

    public static int multiplyABGR(int valueABGR, int multiplierABGR) {
        float rc = Color.getRedChannelFromABGR(valueABGR);
        float gc = Color.getGreenChannelFromABGR(valueABGR);
        float bc = Color.getBlueChannelFromABGR(valueABGR);
        float ac = Color.getAlphaChannelFromABGR(valueABGR);
        float mrc = Color.getRedChannelFromABGR(multiplierABGR);
        float mgc = Color.getGreenChannelFromABGR(multiplierABGR);
        float mbc = Color.getBlueChannelFromABGR(multiplierABGR);
        float mac = Color.getAlphaChannelFromABGR(multiplierABGR);
        return Color.colorToABGR(rc * mrc, gc * mgc, bc * mbc, ac * mac);
    }

    public static int multiplyBGR(int valueABGR, int multiplierABGR) {
        float rc = Color.getRedChannelFromABGR(valueABGR);
        float gc = Color.getGreenChannelFromABGR(valueABGR);
        float bc = Color.getBlueChannelFromABGR(valueABGR);
        float ac = Color.getAlphaChannelFromABGR(valueABGR);
        float mrc = Color.getRedChannelFromABGR(multiplierABGR);
        float mgc = Color.getGreenChannelFromABGR(multiplierABGR);
        float mbc = Color.getBlueChannelFromABGR(multiplierABGR);
        return Color.colorToABGR(rc * mrc, gc * mgc, bc * mbc, ac);
    }

    public static int blendBGR(int valueABGR, int targetABGR) {
        float r = Color.getRedChannelFromABGR(valueABGR);
        float g = Color.getGreenChannelFromABGR(valueABGR);
        float b = Color.getBlueChannelFromABGR(valueABGR);
        float a = Color.getAlphaChannelFromABGR(valueABGR);
        float tr = Color.getRedChannelFromABGR(targetABGR);
        float tg = Color.getGreenChannelFromABGR(targetABGR);
        float tb = Color.getBlueChannelFromABGR(targetABGR);
        float ta = Color.getAlphaChannelFromABGR(targetABGR);
        return Color.colorToABGR(r * (1.0f - ta) + tr * ta, g * (1.0f - ta) + tg * ta, b * (1.0f - ta) + tb * ta, a);
    }

    public static int blendABGR(int valueABGR, int targetABGR) {
        float r = Color.getRedChannelFromABGR(valueABGR);
        float g = Color.getGreenChannelFromABGR(valueABGR);
        float b = Color.getBlueChannelFromABGR(valueABGR);
        float a = Color.getAlphaChannelFromABGR(valueABGR);
        float tr = Color.getRedChannelFromABGR(targetABGR);
        float tg = Color.getGreenChannelFromABGR(targetABGR);
        float tb = Color.getBlueChannelFromABGR(targetABGR);
        float ta = Color.getAlphaChannelFromABGR(targetABGR);
        return Color.colorToABGR(r * (1.0f - ta) + tr * ta, g * (1.0f - ta) + tg * ta, b * (1.0f - ta) + tb * ta, a * (1.0f - ta) + ta * ta);
    }

    public static int tintABGR(int targetABGR, int tintABGR) {
        float r = Color.getRedChannelFromABGR(tintABGR);
        float g = Color.getGreenChannelFromABGR(tintABGR);
        float b = Color.getBlueChannelFromABGR(tintABGR);
        float a = Color.getAlphaChannelFromABGR(tintABGR);
        float tr = Color.getRedChannelFromABGR(targetABGR);
        float tg = Color.getGreenChannelFromABGR(targetABGR);
        float tb = Color.getBlueChannelFromABGR(targetABGR);
        float ta = Color.getAlphaChannelFromABGR(targetABGR);
        return Color.colorToABGR(r * a + tr * (1.0f - a), g * a + tg * (1.0f - a), b * a + tb * (1.0f - a), ta);
    }

    public static int lerpABGR(int colA, int colB, float alpha) {
        float r = Color.getRedChannelFromABGR(colA);
        float g = Color.getGreenChannelFromABGR(colA);
        float b = Color.getBlueChannelFromABGR(colA);
        float a = Color.getAlphaChannelFromABGR(colA);
        float tr = Color.getRedChannelFromABGR(colB);
        float tg = Color.getGreenChannelFromABGR(colB);
        float tb = Color.getBlueChannelFromABGR(colB);
        float ta = Color.getAlphaChannelFromABGR(colB);
        return Color.colorToABGR(r * (1.0f - alpha) + tr * alpha, g * (1.0f - alpha) + tg * alpha, b * (1.0f - alpha) + tb * alpha, a * (1.0f - alpha) + ta * alpha);
    }

    public static float getAlphaChannelFromABGR(int valueABGR) {
        int a = valueABGR >> 24 & 0xFF;
        float byteToFloatChannel = 0.003921569f;
        return 0.003921569f * (float)a;
    }

    public static float getBlueChannelFromABGR(int valueABGR) {
        int b = valueABGR >> 16 & 0xFF;
        float byteToFloatChannel = 0.003921569f;
        return 0.003921569f * (float)b;
    }

    public static float getGreenChannelFromABGR(int valueABGR) {
        int g = valueABGR >> 8 & 0xFF;
        float byteToFloatChannel = 0.003921569f;
        return 0.003921569f * (float)g;
    }

    public static float getRedChannelFromABGR(int valueABGR) {
        int r = valueABGR & 0xFF;
        float byteToFloatChannel = 0.003921569f;
        return 0.003921569f * (float)r;
    }

    public static int setAlphaChannelToABGR(int valueABGR, float a) {
        a = PZMath.clamp(a, 0.0f, 1.0f);
        float floatChannelToByte = 255.0f;
        int byteA = (int)(a * 255.0f);
        return (byteA & 0xFF) << 24 | valueABGR & 0xFFFFFF;
    }

    public static int setBlueChannelToABGR(int valueABGR, float b) {
        b = PZMath.clamp(b, 0.0f, 1.0f);
        float floatChannelToByte = 255.0f;
        int byteB = (int)(b * 255.0f);
        return (byteB & 0xFF) << 16 | valueABGR & 0xFF00FFFF;
    }

    public static int setGreenChannelToABGR(int valueABGR, float g) {
        g = PZMath.clamp(g, 0.0f, 1.0f);
        float floatChannelToByte = 255.0f;
        int byteG = (int)(g * 255.0f);
        return (byteG & 0xFF) << 8 | valueABGR & 0xFFFF00FF;
    }

    public static int setRedChannelToABGR(int valueABGR, float r) {
        r = PZMath.clamp(r, 0.0f, 1.0f);
        float floatChannelToByte = 255.0f;
        int byteR = (int)(r * 255.0f);
        return byteR & 0xFF | valueABGR & 0xFFFFFF00;
    }

    public static Color random() {
        return Colors.GetRandomColor();
    }

    public static Color decode(String nm) {
        return new Color(Integer.decode(nm));
    }

    public void add(Color c) {
        this.r += c.r;
        this.g += c.g;
        this.b += c.b;
        this.a += c.a;
    }

    public Color addToCopy(Color c) {
        Color copy = new Color(this.r, this.g, this.b, this.a);
        copy.r += c.r;
        copy.g += c.g;
        copy.b += c.b;
        copy.a += c.a;
        return copy;
    }

    public Color brighter() {
        return this.brighter(0.2f);
    }

    public Color brighter(float scale) {
        this.r += scale;
        this.g += scale;
        this.b += scale;
        return this;
    }

    public Color darker() {
        return this.darker(0.5f);
    }

    public Color darker(float scale) {
        this.r -= scale;
        this.g -= scale;
        this.b -= scale;
        return this;
    }

    public boolean equals(Object other) {
        if (other instanceof Color) {
            Color o = (Color)other;
            return o.r == this.r && o.g == this.g && o.b == this.b && o.a == this.a;
        }
        return false;
    }

    public boolean equalBytes(Color other) {
        if (other == null) {
            return false;
        }
        return this.getRedByte() == other.getRedByte() && this.getBlueByte() == other.getBlueByte() && this.getGreenByte() == other.getGreenByte() && this.getAlphaByte() == other.getAlphaByte();
    }

    public Color set(Color other) {
        this.r = other.r;
        this.g = other.g;
        this.b = other.b;
        this.a = other.a;
        return this;
    }

    public Color set(float r, float g, float b) {
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = 1.0f;
        return this;
    }

    public Color set(float r, float g, float b, float a) {
        this.r = r;
        this.g = g;
        this.b = b;
        this.a = a;
        return this;
    }

    public void save(ByteBuffer output) {
        output.putFloat(this.r);
        output.putFloat(this.g);
        output.putFloat(this.b);
        output.putFloat(this.a);
    }

    public void load(ByteBuffer input, int worldVersion) {
        this.r = input.getFloat();
        this.g = input.getFloat();
        this.b = input.getFloat();
        this.a = input.getFloat();
    }

    public int getAlpha() {
        return (int)(this.a * 255.0f);
    }

    public float getAlphaFloat() {
        return this.a;
    }

    public float getRedFloat() {
        return this.r;
    }

    public float getGreenFloat() {
        return this.g;
    }

    public float getBlueFloat() {
        return this.b;
    }

    public int getAlphaByte() {
        return (int)(this.a * 255.0f);
    }

    public int getBlue() {
        return (int)(this.b * 255.0f);
    }

    public int getBlueByte() {
        return (int)(this.b * 255.0f);
    }

    public int getGreen() {
        return (int)(this.g * 255.0f);
    }

    public int getGreenByte() {
        return (int)(this.g * 255.0f);
    }

    public int getRed() {
        return (int)(this.r * 255.0f);
    }

    public int getRedByte() {
        return (int)(this.r * 255.0f);
    }

    public int hashCode() {
        return (int)(this.r + this.g + this.b + this.a) * 255;
    }

    public Color multiply(Color c) {
        return new Color(this.r * c.r, this.g * c.g, this.b * c.b, this.a * c.a);
    }

    public Color scale(float value) {
        this.r *= value;
        this.g *= value;
        this.b *= value;
        this.a *= value;
        return this;
    }

    public Color scaleCopy(float value) {
        Color copy = new Color(this.r, this.g, this.b, this.a);
        copy.r *= value;
        copy.g *= value;
        copy.b *= value;
        copy.a *= value;
        return copy;
    }

    public String toString() {
        return "Color (" + this.r + "," + this.g + "," + this.b + "," + this.a + ")";
    }

    public void interp(Color to, float delta, Color dest) {
        float r = to.r - this.r;
        float g = to.g - this.g;
        float b = to.b - this.b;
        float a = to.a - this.a;
        dest.r = this.r + (r *= delta);
        dest.g = this.g + (g *= delta);
        dest.b = this.b + (b *= delta);
        dest.a = this.a + (a *= delta);
    }

    public void changeHSBValue(float hFactor, float sFactor, float bFactor) {
        float[] hsb = java.awt.Color.RGBtoHSB(this.getRedByte(), this.getGreenByte(), this.getBlueByte(), null);
        int newValue = java.awt.Color.HSBtoRGB(hsb[0] * hFactor, hsb[1] * sFactor, hsb[2] * bFactor);
        this.r = (float)(newValue >> 16 & 0xFF) / 255.0f;
        this.g = (float)(newValue >> 8 & 0xFF) / 255.0f;
        this.b = (float)(newValue & 0xFF) / 255.0f;
    }

    public static Color HSBtoRGB(float hue, float saturation, float brightness, Color result) {
        int r = 0;
        int g = 0;
        int b = 0;
        if (saturation == 0.0f) {
            g = b = (int)(brightness * 255.0f + 0.5f);
            r = b;
        } else {
            float h = (hue - (float)Math.floor(hue)) * 6.0f;
            float f = h - (float)Math.floor(h);
            float p = brightness * (1.0f - saturation);
            float q = brightness * (1.0f - saturation * f);
            float t = brightness * (1.0f - saturation * (1.0f - f));
            switch ((int)h) {
                case 0: {
                    r = (int)(brightness * 255.0f + 0.5f);
                    g = (int)(t * 255.0f + 0.5f);
                    b = (int)(p * 255.0f + 0.5f);
                    break;
                }
                case 1: {
                    r = (int)(q * 255.0f + 0.5f);
                    g = (int)(brightness * 255.0f + 0.5f);
                    b = (int)(p * 255.0f + 0.5f);
                    break;
                }
                case 2: {
                    r = (int)(p * 255.0f + 0.5f);
                    g = (int)(brightness * 255.0f + 0.5f);
                    b = (int)(t * 255.0f + 0.5f);
                    break;
                }
                case 3: {
                    r = (int)(p * 255.0f + 0.5f);
                    g = (int)(q * 255.0f + 0.5f);
                    b = (int)(brightness * 255.0f + 0.5f);
                    break;
                }
                case 4: {
                    r = (int)(t * 255.0f + 0.5f);
                    g = (int)(p * 255.0f + 0.5f);
                    b = (int)(brightness * 255.0f + 0.5f);
                    break;
                }
                case 5: {
                    r = (int)(brightness * 255.0f + 0.5f);
                    g = (int)(p * 255.0f + 0.5f);
                    b = (int)(q * 255.0f + 0.5f);
                }
            }
        }
        return result.set((float)r / 255.0f, (float)g / 255.0f, (float)b / 255.0f);
    }

    public static Color HSBtoRGB(float hue, float saturation, float brightness) {
        return Color.HSBtoRGB(hue, saturation, brightness, new Color());
    }

    public void saveCompactNoAlpha(ByteBuffer output) throws IOException {
        this.saveCompact(output, false);
    }

    public void loadCompactNoAlpha(ByteBuffer input) throws IOException {
        this.loadCompact(input, false);
    }

    public void saveCompact(ByteBuffer output) throws IOException {
        this.saveCompact(output, true);
    }

    public void loadCompact(ByteBuffer input) throws IOException {
        this.loadCompact(input, true);
    }

    private void saveCompact(ByteBuffer output, boolean saveAlpha) throws IOException {
        output.put(Bits.packFloatUnitToByte(this.r));
        output.put(Bits.packFloatUnitToByte(this.g));
        output.put(Bits.packFloatUnitToByte(this.b));
        if (saveAlpha) {
            output.put(Bits.packFloatUnitToByte(this.a));
        }
    }

    private void loadCompact(ByteBuffer input, boolean loadAlpha) throws IOException {
        this.r = Bits.unpackByteToFloatUnit(input.get());
        this.g = Bits.unpackByteToFloatUnit(input.get());
        this.b = Bits.unpackByteToFloatUnit(input.get());
        if (loadAlpha) {
            this.a = Bits.unpackByteToFloatUnit(input.get());
        }
    }

    // === PZFB — Video Framebuffer Extension ===
    // Multi-framebuffer support. All GL calls via RenderThread.queueInvokeOnRenderContext().
    // No reflection. No manual glGenTextures. Uses PZ's own Texture GL allocation.
    //
    // Pixel uploads (1.8.0): the RGBA data is copied into LWJGL native memory
    // (MemoryUtil.memAlloc) on the caller thread and freed with MemoryUtil.memFree on the
    // render thread immediately after glTexSubImage2D returns. Without a pixel-unpack buffer
    // bound (PZ never binds GL_PIXEL_UNPACK_BUFFER), glTexSubImage2D copies the client memory
    // before returning, so the free is safe. This replaces ByteBuffer.allocateDirect, whose
    // native memory was only reclaimed by the GC and caused OutOfMemoryError in long sessions.

    private static final String PZFB_VERSION = "1.9.0";
    private static final int PZFB_API_LEVEL = 2;

    // Per-framebuffer state. Value = number of uploads queued to the render thread that have
    // not executed yet. A texture is "ours" iff it has an entry.
    private static final java.util.concurrent.ConcurrentHashMap<zombie.core.textures.Texture, java.util.concurrent.atomic.AtomicInteger> _fbState =
        new java.util.concurrent.ConcurrentHashMap<>();

    // Native memory bound: if the render thread falls behind, uploads beyond this many
    // in-flight per texture are dropped (and their buffers freed immediately).
    private static final int FB_MAX_PENDING_UPLOADS = 3;

    public static String fbPing() {
        return "PZFB " + PZFB_VERSION;
    }

    public static String fbVersion() {
        return PZFB_VERSION;
    }

    /** API level of the deployed class files. 2 = 1.8.0 session API. Absent in <= 1.7.x (Lua treats absence as 1). */
    public static int fbApiLevel() {
        return PZFB_API_LEVEL;
    }

    /**
     * 1.9.0: how these class files were loaded. PZFB's loader (pzfb.Boot, started by the game
     * launcher since 1.9.0) sets the "pzfb.boot" system property to its one-line report, e.g.
     * "1.9.0 ok moddir 10 classes". "" means the classes came from loose zombie/core/Color*.class
     * files (the pre-1.9 install, which stops a signed PZ 42.22+ game from starting).
     */
    public static String fbBootInfo() {
        String s = System.getProperty("pzfb.boot");
        return s == null ? "" : s;
    }

    public static zombie.core.textures.Texture fbCreate(int width, int height) {
        // flags=3: bit 0 = min nearest, bit 1 = mag nearest (pixel-perfect for emulators)
        zombie.core.textures.Texture tex = new zombie.core.textures.Texture(width, height, 3);
        _fbState.put(tex, new java.util.concurrent.atomic.AtomicInteger());
        return tex;
    }

    public static zombie.core.textures.Texture fbCreateLinear(int width, int height) {
        // flags=0: linear filtering (smoother, better for video playback)
        zombie.core.textures.Texture tex = new zombie.core.textures.Texture(width, height, 0);
        _fbState.put(tex, new java.util.concurrent.atomic.AtomicInteger());
        return tex;
    }

    public static boolean fbIsReady(zombie.core.textures.Texture tex) {
        if (tex == null) return false;
        if (!_fbState.containsKey(tex)) return false;
        // TextureID.getID() returns -1 until the render thread allocates the GL texture.
        // The Texture constructor queues GL allocation; our check runs after.
        zombie.core.textures.TextureID tid = tex.getTextureId();
        return tid != null && tid.getID() != -1;
    }

    /** True iff len is exactly width*height*4 (RGBA8) with sane dimensions. Pure; package-visible for tests. */
    static boolean fbFrameSizeOk(int width, int height, int len) {
        if (width <= 0 || height <= 0 || len <= 0) return false;
        return (long) width * (long) height * 4L == (long) len;
    }

    /** RGBA8 byte size of a texture, or -1 if it does not fit in an int. */
    private static int fbTexByteSize(zombie.core.textures.Texture tex) {
        long size = (long) tex.getWidth() * (long) tex.getHeight() * 4L;
        if (size <= 0 || size > Integer.MAX_VALUE) return -1;
        return (int) size;
    }

    private static java.nio.ByteBuffer fbAllocNative(int size) {
        try {
            return org.lwjgl.system.MemoryUtil.memAlloc(size); // throws OutOfMemoryError if the allocator fails
        } catch (Throwable t) {
            return null;
        }
    }

    private static void fbFreeNative(java.nio.ByteBuffer buf) {
        if (buf == null) return;
        try { org.lwjgl.system.MemoryUtil.memFree(buf); } catch (Throwable ignore) {}
    }

    /**
     * Queue a GL upload of buf (position 0, limit = width*height*4 of tex) into tex.
     * Takes ownership of buf: it is freed on every path (on the render thread after
     * glTexSubImage2D, or immediately if the upload is refused).
     * Refuses when the texture is not ours / not ready, the size does not match, or
     * FB_MAX_PENDING_UPLOADS uploads are already in flight for this texture.
     */
    private static boolean fbQueueUpload(final zombie.core.textures.Texture tex, final java.nio.ByteBuffer buf) {
        if (buf == null) return false;
        if (tex == null) { fbFreeNative(buf); return false; }
        final java.util.concurrent.atomic.AtomicInteger pending = _fbState.get(tex);
        final zombie.core.textures.TextureID tid = tex.getTextureId();
        final int w = tex.getWidth();
        final int h = tex.getHeight();
        final int glId = (tid != null) ? tid.getID() : -1;
        if (pending == null || glId == -1 || !fbFrameSizeOk(w, h, buf.remaining())) {
            fbFreeNative(buf);
            return false;
        }
        if (pending.incrementAndGet() > FB_MAX_PENDING_UPLOADS) {
            pending.decrementAndGet();
            fbFreeNative(buf);
            return false;
        }
        try {
            zombie.core.opengl.RenderThread.queueInvokeOnRenderContext(new Runnable() {
                public void run() {
                    try {
                        org.lwjgl.opengl.GL11.glBindTexture(0x0DE1, glId);
                        org.lwjgl.opengl.GL11.glTexSubImage2D(
                            0x0DE1, 0, 0, 0, w, h, 0x1908, 0x1401, buf
                        );
                    } finally {
                        // No PBO is bound, so GL has copied the pixels by now.
                        fbFreeNative(buf);
                        pending.decrementAndGet();
                    }
                }
            });
        } catch (Throwable t) {
            pending.decrementAndGet();
            fbFreeNative(buf);
            return false;
        }
        return true;
    }

    /** Copy len bytes of heap data into native memory and queue the upload. Validates len == w*h*4. */
    private static boolean fbUploadBytes(zombie.core.textures.Texture tex, byte[] data, int off, int len) {
        if (!fbIsReady(tex) || data == null) return false;
        if (!fbFrameSizeOk(tex.getWidth(), tex.getHeight(), len)) return false;
        if (off < 0 || len < 0 || (long) off + (long) len > (long) data.length) return false;
        java.nio.ByteBuffer buf = fbAllocNative(len);
        if (buf == null) return false;
        buf.put(data, off, len);
        buf.flip();
        return fbQueueUpload(tex, buf);
    }

    public static void fbFill(zombie.core.textures.Texture tex, int r, int g, int b, int a) {
        if (!fbIsReady(tex)) return;
        final int size = fbTexByteSize(tex);
        if (size < 0) return;
        java.nio.ByteBuffer buf = fbAllocNative(size);
        if (buf == null) return;
        // Bytes must land as R,G,B,A — write big-endian ints regardless of native order.
        buf.order(java.nio.ByteOrder.BIG_ENDIAN);
        final int px = ((r & 0xFF) << 24) | ((g & 0xFF) << 16) | ((b & 0xFF) << 8) | (a & 0xFF);
        final int pixels = size / 4;
        for (int i = 0; i < pixels; i++) {
            buf.putInt(px);
        }
        buf.flip();
        fbQueueUpload(tex, buf);
    }

    public static boolean fbLoadRaw(zombie.core.textures.Texture tex, String path) {
        if (!fbIsReady(tex)) return false;
        java.nio.ByteBuffer buf = null;
        try {
            java.io.File file = new java.io.File(path);
            if (!file.isFile()) return false;
            final int size = fbTexByteSize(tex);
            if (size < 0 || file.length() != size) return false;
            buf = fbAllocNative(size);
            if (buf == null) return false;
            // Read straight into native memory — no intermediate byte[].
            try (java.nio.channels.FileChannel ch = java.nio.channels.FileChannel.open(file.toPath(), java.nio.file.StandardOpenOption.READ)) {
                long pos = 0;
                while (buf.hasRemaining()) {
                    int n = ch.read(buf, pos);
                    if (n < 0) break;
                    pos += n;
                }
            }
            if (buf.hasRemaining()) { fbFreeNative(buf); return false; }
            buf.flip();
            boolean queued = fbQueueUpload(tex, buf);
            buf = null; // ownership transferred
            return queued;
        } catch (Exception e) {
            fbFreeNative(buf);
            return false;
        }
    }

    public static boolean fbLoadRawFrame(zombie.core.textures.Texture tex, String path, int frameIndex) {
        if (!fbIsReady(tex)) return false;
        if (frameIndex < 0) return false;
        java.nio.ByteBuffer buf = null;
        try {
            final int frameSize = fbTexByteSize(tex);
            if (frameSize < 0) return false;
            final long offset = (long) frameIndex * (long) frameSize;
            java.io.File file = new java.io.File(path);
            if (!file.isFile() || offset + frameSize > file.length()) return false;
            buf = fbAllocNative(frameSize);
            if (buf == null) return false;
            try (java.nio.channels.FileChannel ch = java.nio.channels.FileChannel.open(file.toPath(), java.nio.file.StandardOpenOption.READ)) {
                long pos = offset;
                while (buf.hasRemaining()) {
                    int n = ch.read(buf, pos);
                    if (n < 0) break;
                    pos += n;
                }
            }
            if (buf.hasRemaining()) { fbFreeNative(buf); return false; }
            buf.flip();
            boolean queued = fbQueueUpload(tex, buf);
            buf = null; // ownership transferred
            return queued;
        } catch (Exception e) {
            fbFreeNative(buf);
            return false;
        }
    }

    public static long fbFileSize(String path) {
        try {
            java.io.File file = new java.io.File(path);
            if (!file.exists()) return -1;
            return file.length();
        } catch (Exception e) {
            return -1;
        }
    }

    public static void fbDestroy(final zombie.core.textures.Texture tex) {
        if (tex == null) return;
        _fbState.remove(tex);
        // Always queue the destroy. RenderThread's invoke queue is FIFO and the TextureID
        // constructor queued the GL allocation through the same queue, so by the time this
        // runs the id is known even if fbIsReady() was still false when fbDestroy was called.
        // (<= 1.7.x only queued when the id was already != -1 and leaked the texture otherwise.)
        try {
            zombie.core.opengl.RenderThread.queueInvokeOnRenderContext(new Runnable() {
                public void run() {
                    zombie.core.textures.TextureID tid = tex.getTextureId();
                    if (tid != null && tid.getID() != -1) {
                        tid.destroy();
                    }
                }
            });
        } catch (Throwable ignore) {}
    }

    // === PZFB Audio — Direct FMOD playback (bypasses sound bank system) ===

    private static long _fbAudioSound = 0;
    private static long _fbAudioChannel = 0;

    public static boolean fbAudioLoad(String path) {
        fbAudioStop();
        try {
            java.io.File f = new java.io.File(path);
            if (!f.exists()) return false;
            // flags: FMOD_LOOP_OFF(0x1) | FMOD_2D(0x8) | FMOD_CREATESTREAM(0x80) | FMOD_ACCURATETIME(0x2000)
            // CREATESTREAM: plays from disk without loading entire file into memory
            // ACCURATETIME: enables seeking within streamed sounds
            long sound = fmod.javafmod.FMOD_System_CreateSound(path, 0x2089);
            if (sound == 0) return false;
            _fbAudioSound = sound;
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean fbAudioPlay() {
        if (_fbAudioSound == 0) return false;
        try {
            if (_fbAudioChannel != 0) {
                try { fmod.javafmod.FMOD_Channel_Stop(_fbAudioChannel); } catch (Exception ignore) {}
                _fbAudioChannel = 0;
            }
            long channel = fmod.javafmod.FMOD_System_PlaySound(_fbAudioSound, false);
            if (channel == 0) return false;
            _fbAudioChannel = channel;
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static void fbAudioPause() {
        if (_fbAudioChannel != 0) {
            try { fmod.javafmod.FMOD_Channel_SetPaused(_fbAudioChannel, true); } catch (Exception ignore) {}
        }
    }

    public static void fbAudioResume() {
        if (_fbAudioChannel != 0) {
            try { fmod.javafmod.FMOD_Channel_SetPaused(_fbAudioChannel, false); } catch (Exception ignore) {}
        }
    }

    public static void fbAudioStop() {
        if (_fbAudioChannel != 0) {
            try { fmod.javafmod.FMOD_Channel_Stop(_fbAudioChannel); } catch (Exception ignore) {}
            _fbAudioChannel = 0;
        }
        if (_fbAudioSound != 0) {
            try { fmod.javafmod.FMOD_Sound_Release(_fbAudioSound); } catch (Exception ignore) {}
            _fbAudioSound = 0;
        }
    }

    public static void fbAudioSetVolume(float volume) {
        if (_fbAudioChannel != 0) {
            try { fmod.javafmod.FMOD_Channel_SetVolume(_fbAudioChannel, volume); } catch (Exception ignore) {}
        }
    }

    public static void fbAudioSeek(long positionMs) {
        if (_fbAudioChannel != 0) {
            try { fmod.javafmod.FMOD_Channel_SetPosition(_fbAudioChannel, positionMs); } catch (Exception ignore) {}
        }
    }

    // Reliable seek: stop current channel, play fresh from position (paused), then unpause.
    // Avoids issues with SetPosition on active channels.
    public static boolean fbAudioPlayFrom(long positionMs) {
        if (_fbAudioSound == 0) return false;
        try {
            // Stop current channel
            if (_fbAudioChannel != 0) {
                try { fmod.javafmod.FMOD_Channel_Stop(_fbAudioChannel); } catch (Exception ignore) {}
                _fbAudioChannel = 0;
            }
            // Create new channel, start paused
            long channel = fmod.javafmod.FMOD_System_PlaySound(_fbAudioSound, true);
            if (channel == 0) return false;
            _fbAudioChannel = channel;
            // Seek while paused
            if (positionMs > 0) {
                fmod.javafmod.FMOD_Channel_SetPosition(channel, positionMs);
            }
            // Unpause
            fmod.javafmod.FMOD_Channel_SetPaused(channel, false);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    // Diagnostic: test what SetPosition actually does
    public static String fbAudioSeekDiag(long positionMs) {
        if (_fbAudioChannel == 0) return "no_channel";
        try {
            long beforeMs = fmod.javafmod.FMOD_Channel_GetPosition(_fbAudioChannel, 1);
            int result = fmod.javafmod.FMOD_Channel_SetPosition(_fbAudioChannel, positionMs);
            long afterMs = fmod.javafmod.FMOD_Channel_GetPosition(_fbAudioChannel, 1);
            return "before=" + beforeMs + " target=" + positionMs + " result=" + result + " after=" + afterMs;
        } catch (Exception e) {
            return "error=" + e.getMessage();
        }
    }

    public static long fbAudioGetPosition() {
        if (_fbAudioChannel == 0) return 0;
        try {
            return fmod.javafmod.FMOD_Channel_GetPosition(_fbAudioChannel, 1); // FMOD_TIMEUNIT_MS
        } catch (Exception e) {
            return 0;
        }
    }

    public static long fbAudioGetLength() {
        if (_fbAudioSound == 0) return 0;
        try {
            return fmod.javafmod.FMOD_Sound_GetLength(_fbAudioSound, 1); // FMOD_TIMEUNIT_MS
        } catch (Exception e) {
            return 0;
        }
    }

    public static boolean fbAudioIsPlaying() {
        if (_fbAudioChannel == 0) return false;
        try {
            return fmod.javafmod.FMOD_Channel_IsPlaying(_fbAudioChannel);
        } catch (Exception e) {
            return false;
        }
    }

    // === PZFB Convert — FFmpeg video conversion via ProcessBuilder ===

    // If true, we're inside Steam's pressure-vessel container on a LINUX JVM and must launch
    // children through the host dynamic linker (see buildHostProcess).
    private static boolean _fbUseHostSpawn = false;
    private static boolean _fbHostSpawnChecked = false;

    private static boolean useHostSpawn() {
        if (!_fbHostSpawnChecked) {
            _fbHostSpawnChecked = true;
            _fbUseHostSpawn = fbShouldUseHostSpawn(
                new java.io.File("/usr/bin/flatpak-spawn").exists(),
                System.getenv("PRESSURE_VESSEL_RUNTIME") != null,
                System.getProperty("os.name"),
                java.io.File.separatorChar);
        }
        return _fbUseHostSpawn;
    }

    /**
     * Pure decision helper (package-visible for unit tests).
     * The host-linker path (/run/host/lib64/ld-linux-x86-64.so.2) only makes sense for a
     * Linux JVM inside pressure-vessel. Windows PZ running under Proton sees the same
     * container environment (PRESSURE_VESSEL_RUNTIME is inherited and Wine maps "/usr/bin/..."
     * onto Z:\), but its Windows JVM cannot exec an ELF linker — that produced
     * "CreateProcess error=193". So the JVM itself must be Unix-like as well.
     */
    static boolean fbShouldUseHostSpawn(boolean flatpakSpawnExists, boolean pressureVesselEnv,
                                        String osName, char separatorChar) {
        if (!flatpakSpawnExists || !pressureVesselEnv) return false;
        return fbIsUnixLike(osName, separatorChar);
    }

    /** True for a Unix-like JVM: '/' path separator and os.name not starting with "windows". */
    static boolean fbIsUnixLike(String osName, char separatorChar) {
        if (separatorChar != '/') return false;
        if (osName != null && osName.toLowerCase(java.util.Locale.ROOT).startsWith("windows")) return false;
        return true;
    }

    private static boolean fbIsUnixJvm() {
        return fbIsUnixLike(System.getProperty("os.name"), java.io.File.separatorChar);
    }

    // Create a ProcessBuilder that works inside pressure-vessel containers.
    // Uses host dynamic linker + LD_LIBRARY_PATH for host lib directories.
    // mergeStderr: true for commands where we read text output (ffprobe, ffmpeg -version)
    //             false for streaming where stdout carries binary data (raw video/audio)
    private static ProcessBuilder buildHostProcess(boolean mergeStderr, String... args) {
        ProcessBuilder pb;
        if (useHostSpawn()) {
            String hostLinker = "/run/host/lib64/ld-linux-x86-64.so.2";
            // Absolute paths (e.g. game binaries) use as-is; relative names resolve on host
            String hostBin = args[0].startsWith("/") ? args[0] : "/run/host/usr/bin/" + args[0];
            String[] cmd = new String[args.length + 1];
            cmd[0] = hostLinker;
            cmd[1] = hostBin;
            for (int i = 1; i < args.length; i++) {
                cmd[i + 1] = args[i];
            }
            pb = new ProcessBuilder(cmd);
            pb.environment().put("LD_LIBRARY_PATH", buildHostLibPath());
        } else {
            pb = new ProcessBuilder(args);
        }
        pb.environment().remove("LD_PRELOAD");
        if (mergeStderr) {
            pb.redirectErrorStream(true);
        } else {
            // Discard stderr so it doesn't block the process
            pb.redirectError(ProcessBuilder.Redirect.DISCARD);
        }
        return pb;
    }

    // Convenience: merge stderr (for text commands like ffprobe, ffmpeg -version)
    private static ProcessBuilder buildHostProcess(String... args) {
        return buildHostProcess(true, args);
    }

    // Split a command-line string by whitespace, respecting "..." quoted tokens.
    // Backward compatible: unquoted strings split identically to String.split("\\s+").
    private static java.util.List<String> splitQuotedArgs(String s) {
        java.util.ArrayList<String> args = new java.util.ArrayList<>();
        int len = s.length();
        int i = 0;
        while (i < len) {
            while (i < len && Character.isWhitespace(s.charAt(i))) i++;
            if (i >= len) break;
            StringBuilder arg = new StringBuilder();
            if (s.charAt(i) == '"') {
                i++; // skip opening quote
                while (i < len && s.charAt(i) != '"') { arg.append(s.charAt(i)); i++; }
                if (i < len) i++; // skip closing quote
            } else {
                while (i < len && !Character.isWhitespace(s.charAt(i))) { arg.append(s.charAt(i)); i++; }
            }
            if (arg.length() > 0) args.add(arg.toString());
        }
        return args;
    }

    // Read last N non-empty lines from a file (for stderr diagnostics).
    private static String readLastLines(java.io.File f, int maxLines) {
        if (f == null || !f.exists() || f.length() == 0) return "";
        try {
            byte[] data = java.nio.file.Files.readAllBytes(f.toPath());
            if (data.length > 8192) {
                byte[] tail = new byte[8192];
                System.arraycopy(data, data.length - 8192, tail, 0, 8192);
                data = tail;
            }
            String text = new String(data, java.nio.charset.StandardCharsets.UTF_8);
            String[] lines = text.split("\\r?\\n");
            StringBuilder sb = new StringBuilder();
            int start = Math.max(0, lines.length - maxLines);
            for (int j = start; j < lines.length; j++) {
                String line = lines[j].trim();
                if (!line.isEmpty()) {
                    if (sb.length() > 0) sb.append("; ");
                    sb.append(line);
                }
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    // Build comprehensive LD_LIBRARY_PATH from host's /etc/ld.so.conf + common dirs
    private static String _cachedHostLibPath = null;
    private static String buildHostLibPath() {
        if (_cachedHostLibPath != null) return _cachedHostLibPath;
        java.util.LinkedHashSet<String> paths = new java.util.LinkedHashSet<>();
        // Read host's ld.so.conf
        try {
            readLdConf("/run/host/etc/ld.so.conf", paths);
        } catch (Exception ignore) {}
        // Always include standard paths
        String[] standard = {"/lib64", "/usr/lib64", "/usr/lib", "/lib",
            "/usr/local/lib64", "/usr/local/lib"};
        for (String s : standard) paths.add("/run/host" + s);
        // Common private library subdirectories
        String[] privDirs = {"pulseaudio", "pipewire-0.3", "alsa-lib"};
        for (String d : privDirs) {
            String p = "/run/host/usr/lib64/" + d;
            if (new java.io.File(p).isDirectory()) paths.add(p);
        }
        StringBuilder sb = new StringBuilder();
        for (String p : paths) {
            if (sb.length() > 0) sb.append(":");
            sb.append(p);
        }
        _cachedHostLibPath = sb.toString();
        return _cachedHostLibPath;
    }

    // Parse ld.so.conf, following includes
    private static void readLdConf(String path, java.util.LinkedHashSet<String> paths) {
        try {
            java.io.File f = new java.io.File(path);
            if (!f.exists()) return;
            java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader(f));
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                if (line.startsWith("include ")) {
                    String pattern = line.substring(8).trim();
                    // Resolve relative to the conf file's directory
                    String dir = f.getParent();
                    if (!pattern.startsWith("/")) pattern = dir + "/" + pattern;
                    // Simple glob: only handle *.conf in a directory
                    java.io.File globDir = new java.io.File(pattern).getParentFile();
                    if (globDir != null && globDir.isDirectory()) {
                        java.io.File[] files = globDir.listFiles();
                        if (files != null) {
                            for (java.io.File cf : files) {
                                if (cf.getName().endsWith(".conf")) {
                                    readLdConf(cf.getAbsolutePath(), paths);
                                }
                            }
                        }
                    }
                } else {
                    // It's a library path — prefix with /run/host
                    paths.add("/run/host" + line);
                }
            }
            br.close();
        } catch (Exception ignore) {}
    }

    private static volatile int _fbConvertStatus = 0; // 0=idle 1=running 2=done 3=error
    private static volatile String _fbConvertError = "";

    public static boolean fbConvertStart(String inputPath, String outputDir, int width, int height) {
        if (_fbConvertStatus == 1) return false;
        java.io.File inFile = new java.io.File(inputPath);
        if (!inFile.exists()) {
            _fbConvertError = "Input file not found: " + inputPath;
            _fbConvertStatus = 3;
            return false;
        }
        _fbConvertStatus = 1;
        _fbConvertError = "";
        final String inPath = inputPath;
        final String outDir = outputDir;
        final int w = width;
        final int h = height;
        new Thread(new Runnable() {
            public void run() {
                try {
                    java.io.File dir = new java.io.File(outDir);
                    dir.mkdirs();
                    String rawPath = outDir + java.io.File.separator + "video.raw";
                    String audioPath = outDir + java.io.File.separator + "audio.ogg";

                    // Convert video to raw RGBA
                    ProcessBuilder pb1 = buildHostProcess(
                        "ffmpeg", "-y", "-i", inPath,
                        "-vf", "scale=" + w + ":" + h,
                        "-pix_fmt", "rgba", "-f", "rawvideo", rawPath
                    );
                    Process p1 = pb1.start();
                    // Drain output to prevent blocking
                    java.io.InputStream is1 = p1.getInputStream();
                    byte[] drain = new byte[4096];
                    while (is1.read(drain) != -1) {}
                    int exit1 = p1.waitFor();
                    if (exit1 != 0) {
                        _fbConvertError = "ffmpeg video conversion failed (exit " + exit1 + ")";
                        _fbConvertStatus = 3;
                        return;
                    }

                    // Extract audio (non-fatal if fails — video may have no audio)
                    boolean hasAudio = false;
                    try {
                        ProcessBuilder pb2 = buildHostProcess(
                            "ffmpeg", "-y", "-i", inPath,
                            "-vn", "-acodec", "libvorbis", "-q:a", "5", audioPath
                        );
                        Process p2 = pb2.start();
                        java.io.InputStream is2 = p2.getInputStream();
                        while (is2.read(drain) != -1) {}
                        int exit2 = p2.waitFor();
                        hasAudio = (exit2 == 0) && new java.io.File(audioPath).length() > 0;
                    } catch (Exception ignore) {}

                    // Get FPS via ffprobe
                    String fpsStr = "24";
                    try {
                        ProcessBuilder pb3 = buildHostProcess(
                            "ffprobe", "-v", "0", "-select_streams", "v",
                            "-of", "csv=p=0", "-show_entries", "stream=r_frame_rate", inPath
                        );
                        Process p3 = pb3.start();
                        java.io.BufferedReader br = new java.io.BufferedReader(
                            new java.io.InputStreamReader(p3.getInputStream())
                        );
                        String line = br.readLine();
                        p3.waitFor();
                        if (line != null && !line.trim().isEmpty()) {
                            // May have multiple streams, take first; may be "24000/1001"
                            String raw = line.trim().split(",")[0].trim();
                            if (raw.contains("/")) {
                                String[] parts = raw.split("/");
                                double num = Double.parseDouble(parts[0]);
                                double den = Double.parseDouble(parts[1]);
                                if (den > 0) fpsStr = String.valueOf(num / den);
                            } else {
                                fpsStr = raw;
                            }
                        }
                    } catch (Exception ignore) {}

                    // Calculate frame count
                    java.io.File rawFile = new java.io.File(rawPath);
                    long frames = rawFile.length() / ((long) w * h * 4);

                    // Write meta.txt
                    java.io.FileWriter fw = new java.io.FileWriter(
                        outDir + java.io.File.separator + "meta.txt"
                    );
                    fw.write("width=" + w + "\n");
                    fw.write("height=" + h + "\n");
                    fw.write("frames=" + frames + "\n");
                    fw.write("fps=" + fpsStr + "\n");
                    fw.write("audio=" + (hasAudio ? audioPath : "") + "\n");
                    fw.write("raw=" + rawPath + "\n");
                    fw.close();

                    _fbConvertStatus = 2;
                } catch (Exception e) {
                    _fbConvertError = e.getMessage();
                    _fbConvertStatus = 3;
                }
            }
        }).start();
        return true;
    }

    public static int fbConvertStatus() {
        return _fbConvertStatus;
    }

    public static String fbConvertError() {
        return _fbConvertError;
    }

    public static void fbConvertReset() {
        if (_fbConvertStatus != 1) {
            _fbConvertStatus = 0;
            _fbConvertError = "";
        }
    }

    public static boolean fbFFmpegAvailable() {
        try {
            ProcessBuilder pb = buildHostProcess("ffmpeg", "-version");
            Process p = pb.start();
            java.io.InputStream is = p.getInputStream();
            byte[] drain = new byte[4096];
            while (is.read(drain) != -1) {}
            int exit = p.waitFor();
            return exit == 0;
        } catch (Exception e) {
            return false;
        }
    }

    public static String fbFFmpegDiag() {
        StringBuilder sb = new StringBuilder();
        sb.append("pv=").append(useHostSpawn()).append("; ");
        try {
            ProcessBuilder pb = buildHostProcess("ffmpeg", "-version");
            Process p = pb.start();
            java.io.InputStream is = p.getInputStream();
            byte[] buf = new byte[200];
            int n = is.read(buf);
            int exit = p.waitFor();
            String out = n > 0 ? new String(buf, 0, Math.min(n, 80)).split("\n")[0] : "";
            sb.append("exit=").append(exit).append("; out=").append(out);
        } catch (Exception e) {
            sb.append("err=").append(e.getClass().getSimpleName()).append(": ").append(e.getMessage());
        }
        return sb.toString();
    }

    // === PZFB Stream — Streaming video/audio playback ===
    //
    // SHARED SLOT + SESSIONS (1.8.0)
    // The ring buffer below is ONE shared slot used by both streaming (fbStreamStart) and
    // game (fbGameStart*) sessions. Every start claims the slot with a new session id from a
    // single shared counter; _fbSessionId is the id that currently owns the slot (0 = none).
    // Background threads capture their session id (video writers also a generation number)
    // and re-check it under _fbStreamLock before touching the buffer or any status field, so a
    // thread left over from an ended session can never write into a newer session. Because of
    // that, stopping never joins threads: ending a session is a lock-protected state flip plus
    // a daemon reaper thread for the child processes. The Lua/main thread never blocks.

    private static final int FB_SESSION_NONE = 0;
    private static final int FB_SESSION_GAME = 1;
    private static final int FB_SESSION_STREAM = 2;
    /** Grace period between the cooperative stop (EOF / EPIPE / SIGTERM) and destroyForcibly(). */
    private static final long FB_STOP_GRACE_MS = 1500;

    private static final Object _fbStreamLock = new Object();
    private static int _fbSessionCounter = 0;              // guarded by _fbStreamLock
    private static volatile int _fbSessionId = 0;          // slot owner, 0 = none (written under _fbStreamLock)
    private static volatile int _fbSessionKind = 0;        // FB_SESSION_* (written under _fbStreamLock)

    // Stream processes/threads (guarded by _fbStreamLock)
    private static Process _fbStreamVideoProc = null;
    private static Process _fbStreamAudioProc = null;
    private static int _fbStreamVideoGen = 0;              // bumps on every (re)start of the video writer (seek)
    private static volatile int _fbStreamStatus = 0; // 0=idle 1=probing 2=buffering 3=ready 4=done 5=error
    private static volatile String _fbStreamError = "";
    private static String _fbStreamInputPath = null;

    // Video info (from ffprobe, or the game's requested size)
    private static volatile int _fbStreamWidth = 0;
    private static volatile int _fbStreamHeight = 0;
    private static volatile double _fbStreamFps = 24;
    private static volatile double _fbStreamDuration = 0;

    // Video ring buffer (guarded by _fbStreamLock)
    private static byte[][] _fbStreamBuffer = null;
    private static int _fbStreamBufCapacity = 300;
    private static volatile int _fbStreamBufStart = 0;
    private static volatile int _fbStreamBufCount = 0;
    private static int _fbStreamFrameSize = 0;

    // Audio
    private static volatile String _fbStreamAudioPath = null;
    private static volatile boolean _fbStreamAudioReady = false;
    private static volatile boolean _fbStreamAudioDone = false;

    // --- Session plumbing ---

    /** Id of the session currently occupying the shared ring buffer, 0 if none. */
    public static int fbSessionId() {
        return _fbSessionId;
    }

    /**
     * Claim the shared slot for a new session: ends whatever session occupies it (reaping its
     * processes on a daemon thread) and returns the new id (> 0). Called from the starter thread.
     */
    private static int fbBeginSession(int kind) {
        Thread reaper;
        int id;
        synchronized (_fbStreamLock) {
            reaper = fbEndSessionLocked();
            if (_fbSessionCounter >= Integer.MAX_VALUE - 1) _fbSessionCounter = 0;
            id = ++_fbSessionCounter;
            _fbSessionId = id;
            _fbSessionKind = kind;
        }
        if (reaper != null) reaper.start();
        return id;
    }

    /**
     * Caller holds _fbStreamLock. Ends the session that occupies the slot (if any): session id
     * -> 0, buffer detached, status fields reset, process handles captured. Returns an
     * UNSTARTED daemon reaper thread for the captured processes/temp files, or null.
     */
    private static Thread fbEndSessionLocked() {
        final Process gameProc = _fbGameProc;
        final java.io.OutputStream gameStdin = _fbGameStdin;
        final java.io.InputStream gameStdout = _fbGameStdout;
        final java.io.File stderrLog = _fbGameStderrLog;
        final Process videoProc = _fbStreamVideoProc;
        final Process audioProc = _fbStreamAudioProc;
        final String audioPath = _fbStreamAudioPath;

        _fbSessionId = 0;
        _fbSessionKind = FB_SESSION_NONE;

        _fbGameProc = null;
        _fbGameStdin = null;
        _fbGameStdout = null;
        _fbGameStderrLog = null;
        _fbGameReaderThread = null;
        _fbGameStatus = 0;
        _fbGameError = "";

        _fbStreamVideoProc = null;
        _fbStreamAudioProc = null;
        _fbStreamVideoGen++;
        _fbStreamStatus = 0;
        _fbStreamError = "";
        _fbStreamInputPath = null;
        _fbStreamWidth = 0;
        _fbStreamHeight = 0;
        _fbStreamFrameSize = 0;
        _fbStreamBuffer = null;
        _fbStreamBufCount = 0;
        _fbStreamBufStart = 0;
        _fbStreamAudioPath = null;
        _fbStreamAudioReady = false;
        _fbStreamAudioDone = false;

        if (gameProc == null && videoProc == null && audioProc == null && stderrLog == null && audioPath == null) {
            return null;
        }
        return fbMakeReaper(gameProc, gameStdin, gameStdout, videoProc, audioProc, stderrLog, audioPath);
    }

    /** Scoped stop: end the session only if id owns the slot. */
    private static boolean fbStopSession(int id) {
        Thread reaper;
        synchronized (_fbStreamLock) {
            if (id == 0 || id != _fbSessionId) return false;
            reaper = fbEndSessionLocked();
        }
        if (reaper != null) reaper.start();
        return true;
    }

    /** Legacy unconditional stop: end the current session if it is of the given kind. */
    private static void fbStopKind(int kind) {
        Thread reaper;
        synchronized (_fbStreamLock) {
            if (_fbSessionId == 0 || _fbSessionKind != kind) return;
            reaper = fbEndSessionLocked();
        }
        if (reaper != null) reaper.start();
    }

    /** Build (but do not start) the daemon thread that stops a session's child processes (Contract C2). */
    private static Thread fbMakeReaper(final Process gameProc, final java.io.OutputStream gameStdin,
                                       final java.io.InputStream gameStdout, final Process videoProc,
                                       final Process audioProc, final java.io.File stderrLog,
                                       final String audioPath) {
        Thread t = new Thread(new Runnable() {
            public void run() {
                // ffmpeg helpers have nothing to save: forcible kill.
                if (videoProc != null) { try { videoProc.destroyForcibly(); } catch (Throwable ignore) {} }
                if (audioProc != null) { try { audioProc.destroyForcibly(); } catch (Throwable ignore) {} }
                if (gameProc != null) {
                    fbStopGameProcess(gameProc, gameStdin, gameStdout);
                }
                if (videoProc != null) { try { videoProc.waitFor(2000, java.util.concurrent.TimeUnit.MILLISECONDS); } catch (Throwable ignore) {} }
                if (audioProc != null) { try { audioProc.waitFor(2000, java.util.concurrent.TimeUnit.MILLISECONDS); } catch (Throwable ignore) {} }
                if (stderrLog != null) { try { stderrLog.delete(); } catch (Throwable ignore) {} }
                if (audioPath != null) { try { new java.io.File(audioPath).delete(); } catch (Throwable ignore) {} }
            }
        }, "PZFB-Reaper");
        t.setDaemon(true);
        return t;
    }

    /**
     * Graceful stop of a game child (Contract C2). Runs on a reaper thread — it may block,
     * the Lua/main thread never does.
     *   1. close the child's stdin (EOF)                      -> cooperative child saves and exits
     *   2. close OUR read end of the child's stdout            -> a child blocked writing a frame into a
     *                                                             full pipe gets EPIPE/SIGPIPE instead of hanging
     *   3. Unix only: Process.destroy() = SIGTERM              -> (Windows: destroy() is TerminateProcess, as
     *                                                             abrupt as the forced kill, so it is skipped)
     *   4. wait up to FB_STOP_GRACE_MS, then destroyForcibly() -> SIGKILL / TerminateProcess
     */
    private static void fbStopGameProcess(Process proc, java.io.OutputStream stdin, java.io.InputStream stdout) {
        if (stdin != null) { try { stdin.close(); } catch (Throwable ignore) {} }
        if (stdout != null) { try { stdout.close(); } catch (Throwable ignore) {} }
        if (fbIsUnixJvm()) {
            try { proc.destroy(); } catch (Throwable ignore) {}
        }
        boolean exited = false;
        try {
            exited = proc.waitFor(FB_STOP_GRACE_MS, java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        } catch (Throwable ignore) {}
        if (!exited) {
            try { proc.destroyForcibly(); } catch (Throwable ignore) {}
            try { proc.waitFor(2000, java.util.concurrent.TimeUnit.MILLISECONDS); } catch (Throwable ignore) {}
        }
    }

    /** Record a stream error, but only if session still owns the slot. */
    private static void fbSetStreamError(int session, String msg) {
        synchronized (_fbStreamLock) {
            if (_fbSessionId != session) return;
            _fbStreamError = msg;
            _fbStreamStatus = 5;
        }
    }

    // --- Streaming ---

    /**
     * Start streaming a video file (probing + decoding happen on background threads).
     * Returns the new session id (> 0). The id stays current until another start or a stop,
     * so callers can scope status checks / stop / frame reads to it.
     */
    public static int fbStreamStart(final String inputPath, final double qualityScale, final int bufferFrames) {
        final int session = fbBeginSession(FB_SESSION_STREAM);
        final int capacity = (bufferFrames > 10) ? bufferFrames : 60;
        synchronized (_fbStreamLock) {
            if (_fbSessionId != session) return session;
            _fbStreamInputPath = inputPath;
            _fbStreamBufCapacity = capacity;
            _fbStreamStatus = 1; // probing
            _fbStreamError = "";
        }

        Thread probe = new Thread(new Runnable() {
            public void run() {
                try {
                    // 1. Probe source video with ffprobe
                    ProcessBuilder pbProbe = buildHostProcess(
                        "ffprobe", "-v", "0", "-select_streams", "v:0",
                        "-show_entries", "stream=width,height,r_frame_rate",
                        "-of", "csv=p=0", inputPath
                    );
                    Process probeProc = pbProbe.start();
                    java.io.BufferedReader probeReader = new java.io.BufferedReader(
                        new java.io.InputStreamReader(probeProc.getInputStream())
                    );
                    String probeLine = probeReader.readLine();
                    probeProc.waitFor();

                    if (probeLine == null || probeLine.trim().isEmpty()) {
                        fbSetStreamError(session, "ffprobe returned no data");
                        return;
                    }

                    // Parse: "1920,1080,24000/1001"
                    String[] parts = probeLine.trim().split(",");
                    if (parts.length < 3) {
                        fbSetStreamError(session, "ffprobe unexpected format: " + probeLine);
                        return;
                    }
                    int srcW = Integer.parseInt(parts[0].trim());
                    int srcH = Integer.parseInt(parts[1].trim());
                    String fpsRaw = parts[2].trim();

                    // Parse FPS (may be fraction)
                    double fps = 24;
                    if (fpsRaw.contains("/")) {
                        String[] fp = fpsRaw.split("/");
                        double num = Double.parseDouble(fp[0]);
                        double den = Double.parseDouble(fp[1]);
                        if (den > 0) fps = num / den;
                    } else {
                        fps = Double.parseDouble(fpsRaw);
                    }

                    // 2. Get duration
                    ProcessBuilder pbDur = buildHostProcess(
                        "ffprobe", "-v", "0",
                        "-show_entries", "format=duration",
                        "-of", "csv=p=0", inputPath
                    );
                    Process durProc = pbDur.start();
                    java.io.BufferedReader durReader = new java.io.BufferedReader(
                        new java.io.InputStreamReader(durProc.getInputStream())
                    );
                    String durLine = durReader.readLine();
                    durProc.waitFor();
                    double duration = 0;
                    if (durLine != null && !durLine.trim().isEmpty()) {
                        try { duration = Double.parseDouble(durLine.trim()); } catch (Exception ignore) {}
                    }

                    // 3. Compute scaled dimensions from source * quality scale
                    double scale = Math.max(0.1, Math.min(1.0, qualityScale));
                    int scaledW = (int) Math.round(srcW * scale);
                    int scaledH = (int) Math.round(srcH * scale);
                    // Ensure even (ffmpeg requires even dimensions)
                    scaledW = scaledW + (scaledW % 2);
                    scaledH = scaledH + (scaledH % 2);
                    if (!fbFrameSizeOk(scaledW, scaledH, (int) Math.min(Integer.MAX_VALUE, (long) scaledW * scaledH * 4L))) {
                        fbSetStreamError(session, "Invalid video dimensions: " + scaledW + "x" + scaledH);
                        return;
                    }

                    final String audioPath = System.getProperty("java.io.tmpdir")
                        + java.io.File.separator + "pzvp_audio_" + System.currentTimeMillis() + ".wav";

                    // 4. Publish info + allocate ring buffer (only if we still own the slot)
                    synchronized (_fbStreamLock) {
                        if (_fbSessionId != session) return;
                        _fbStreamWidth = scaledW;
                        _fbStreamHeight = scaledH;
                        _fbStreamFps = fps;
                        _fbStreamDuration = duration;
                        _fbStreamFrameSize = scaledW * scaledH * 4;
                        _fbStreamBuffer = new byte[_fbStreamBufCapacity][];
                        _fbStreamBufStart = 0;
                        _fbStreamBufCount = 0;
                        _fbStreamStatus = 2; // buffering
                        _fbStreamAudioReady = false;
                        _fbStreamAudioDone = false;
                        _fbStreamAudioPath = audioPath;
                    }

                    // 5. Start audio extraction (WAV temp file)
                    fbStartAudioStream(session, inputPath, audioPath);

                    // 6. Start video streaming
                    fbStartVideoStream(session, inputPath, scaledW, scaledH, fps, 0);

                } catch (Exception e) {
                    fbSetStreamError(session, "Stream start failed: " + e.getMessage());
                }
            }
        }, "PZFB-StreamProbe");
        probe.setDaemon(true);
        probe.start();
        return session;
    }

    /** Audio extraction thread: ffmpeg -> s16le PCM -> WAV temp file, flagged ready after ~2 s of data. */
    private static void fbStartAudioStream(final int session, final String inputPath, final String audioPath) {
        Thread audioThread = new Thread(new Runnable() {
            public void run() {
                java.io.RandomAccessFile wavFile = null;
                Process ap = null;
                try {
                    wavFile = new java.io.RandomAccessFile(audioPath, "rw");
                    int sampleRate = 48000;
                    int channels = 2;
                    int bitsPerSample = 16;
                    int byteRate = sampleRate * channels * bitsPerSample / 8;
                    int blockAlign = channels * bitsPerSample / 8;
                    int dataSize = 0x7FFFFFFF; // streaming placeholder

                    // RIFF header
                    wavFile.writeBytes("RIFF");
                    wavFile.writeInt(Integer.reverseBytes(dataSize + 36)); // file size - 8
                    wavFile.writeBytes("WAVE");
                    // fmt chunk
                    wavFile.writeBytes("fmt ");
                    wavFile.writeInt(Integer.reverseBytes(16)); // chunk size
                    wavFile.writeShort(Short.reverseBytes((short) 1)); // PCM format
                    wavFile.writeShort(Short.reverseBytes((short) channels));
                    wavFile.writeInt(Integer.reverseBytes(sampleRate));
                    wavFile.writeInt(Integer.reverseBytes(byteRate));
                    wavFile.writeShort(Short.reverseBytes((short) blockAlign));
                    wavFile.writeShort(Short.reverseBytes((short) bitsPerSample));
                    // data chunk
                    wavFile.writeBytes("data");
                    wavFile.writeInt(Integer.reverseBytes(dataSize));

                    // Start ffmpeg for audio (mergeStderr=false: stdout carries binary PCM)
                    ProcessBuilder pbAudio = buildHostProcess(false,
                        "ffmpeg", "-i", inputPath,
                        "-vn", "-ac", String.valueOf(channels),
                        "-ar", String.valueOf(sampleRate),
                        "-f", "s16le", "pipe:1"
                    );
                    ap = pbAudio.start();
                    synchronized (_fbStreamLock) {
                        if (_fbSessionId != session) {
                            try { ap.destroyForcibly(); } catch (Throwable ignore) {}
                            return;
                        }
                        _fbStreamAudioProc = ap;
                    }
                    java.io.InputStream audioIn = ap.getInputStream();

                    byte[] audioBuf = new byte[8192];
                    long totalWritten = 0;
                    boolean ready = false;
                    int n;
                    while ((n = audioIn.read(audioBuf)) != -1) {
                        if (_fbSessionId != session) return; // session ended — reaper kills ffmpeg
                        wavFile.write(audioBuf, 0, n);
                        totalWritten += n;
                        if (!ready && totalWritten >= sampleRate * channels * 2 * 2) {
                            // ~2 seconds of audio data
                            ready = true;
                            synchronized (_fbStreamLock) {
                                if (_fbSessionId == session) _fbStreamAudioReady = true;
                            }
                        }
                    }

                    // Update WAV header with actual size
                    long actualDataSize = totalWritten;
                    wavFile.seek(4);
                    wavFile.writeInt(Integer.reverseBytes((int) (actualDataSize + 36)));
                    wavFile.seek(40);
                    wavFile.writeInt(Integer.reverseBytes((int) actualDataSize));
                    wavFile.close();
                    wavFile = null;

                    synchronized (_fbStreamLock) {
                        if (_fbSessionId == session) {
                            _fbStreamAudioDone = true;
                            _fbStreamAudioReady = true;
                        }
                    }
                } catch (Exception e) {
                    // Audio failure is non-fatal
                    synchronized (_fbStreamLock) {
                        if (_fbSessionId == session) _fbStreamAudioDone = true;
                    }
                } finally {
                    if (wavFile != null) { try { wavFile.close(); } catch (Throwable ignore) {} }
                    // If our session is gone, the WAV is garbage: remove it now that it is closed
                    // (the reaper's delete can fail on Windows while the file is still open).
                    if (_fbSessionId != session) {
                        try { new java.io.File(audioPath).delete(); } catch (Throwable ignore) {}
                    }
                }
            }
        }, "PZFB-StreamAudio");
        audioThread.setDaemon(true);
        audioThread.start();
    }

    /**
     * (Re)start the ffmpeg video decoder + writer thread for a session. Each call bumps the
     * writer generation, which retires the previous writer without joining it.
     */
    private static void fbStartVideoStream(final int session, String inputPath, int w, int h, double fps, double seekSec) {
        final int gen;
        Process old;
        synchronized (_fbStreamLock) {
            if (_fbSessionId != session) return;
            gen = ++_fbStreamVideoGen;
            old = _fbStreamVideoProc;
            _fbStreamVideoProc = null;
        }
        if (old != null) {
            // Retire the previous decoder off-thread (never block the caller).
            fbMakeReaper(null, null, null, old, null, null, null).start();
        }

        try {
            // Build ffmpeg command
            java.util.ArrayList<String> args = new java.util.ArrayList<>();
            if (seekSec > 0) {
                args.add("ffmpeg");
                args.add("-ss");
                args.add(String.valueOf(seekSec));
                args.add("-i");
                args.add(inputPath);
            } else {
                args.add("ffmpeg");
                args.add("-i");
                args.add(inputPath);
            }
            args.add("-vf");
            args.add("scale=" + w + ":" + h);
            args.add("-pix_fmt");
            args.add("rgba");
            args.add("-f");
            args.add("rawvideo");
            args.add("pipe:1");

            // mergeStderr=false: stdout carries binary RGBA frames
            ProcessBuilder pbVideo = buildHostProcess(false, args.toArray(new String[0]));
            final Process proc = pbVideo.start();

            synchronized (_fbStreamLock) {
                if (_fbSessionId != session || _fbStreamVideoGen != gen) {
                    fbMakeReaper(null, null, null, proc, null, null, null).start();
                    return;
                }
                _fbStreamVideoProc = proc;
            }

            final int frameSize = w * h * 4;
            final int seekFrame = (seekSec > 0) ? (int) Math.floor(seekSec * fps) : 0;

            Thread writer = new Thread(new Runnable() {
                public void run() {
                    try {
                        java.io.InputStream videoIn = proc.getInputStream();
                        int frameIndex = seekFrame;

                        for (;;) {
                            // Wait if buffer is full — throttles ffmpeg to playback speed.
                            // Bail out as soon as this writer is retired (seek) or the session ended.
                            for (;;) {
                                synchronized (_fbStreamLock) {
                                    if (_fbSessionId != session || _fbStreamVideoGen != gen) return;
                                    if (_fbStreamBufCount < _fbStreamBufCapacity) break;
                                }
                                try { Thread.sleep(5); } catch (InterruptedException ie) { return; }
                            }

                            byte[] frame = new byte[frameSize];
                            int read = 0;
                            while (read < frameSize) {
                                int n = videoIn.read(frame, read, frameSize - read);
                                if (n == -1) break;
                                read += n;
                            }
                            if (read != frameSize) break; // EOF or incomplete

                            synchronized (_fbStreamLock) {
                                if (_fbSessionId != session || _fbStreamVideoGen != gen || _fbStreamBuffer == null) return;
                                int slot = (_fbStreamBufStart + _fbStreamBufCount) % _fbStreamBufCapacity;
                                _fbStreamBuffer[slot] = frame;
                                _fbStreamBufCount++;
                                frameIndex++;
                                // Transition to ready when enough frames buffered
                                int threshold = (seekFrame > 0) ? 30 : 60;
                                if (_fbStreamStatus == 2 && _fbStreamBufCount >= threshold) {
                                    _fbStreamStatus = 3; // ready
                                }
                            }
                        }

                        // EOF — all frames decoded
                        synchronized (_fbStreamLock) {
                            if (_fbSessionId != session || _fbStreamVideoGen != gen) return;
                            if (_fbStreamStatus == 3 || _fbStreamStatus == 2) {
                                _fbStreamStatus = 4; // done
                            }
                        }
                    } catch (Exception e) {
                        synchronized (_fbStreamLock) {
                            if (_fbSessionId != session || _fbStreamVideoGen != gen) return;
                            if (_fbStreamStatus != 0) {
                                _fbStreamError = "Video read error: " + e.getMessage();
                                _fbStreamStatus = 5;
                            }
                        }
                    }
                }
            }, "PZFB-StreamVideo");
            writer.setDaemon(true);
            writer.start();

        } catch (Exception e) {
            fbSetStreamError(session, "Video stream start failed: " + e.getMessage());
        }
    }

    /**
     * Upload ring-buffer frame frameIndex into tex. scoped=true additionally requires id to own
     * the slot. The frame must be exactly tex.width*tex.height*4 bytes (refused otherwise — a
     * mismatched consumer would otherwise make the render thread read past the buffer).
     */
    private static boolean fbStreamFrameImpl(zombie.core.textures.Texture tex, int frameIndex, int id, boolean scoped) {
        if (!fbIsReady(tex)) return false;
        // Copy the reference out of the synchronized block — keep lock time minimal.
        // Ring slots are never mutated in place (each frame is a fresh byte[]), so reading
        // the array after releasing the lock is safe.
        byte[] data;
        synchronized (_fbStreamLock) {
            if (scoped && (id == 0 || id != _fbSessionId)) return false;
            if (_fbStreamBuffer == null || _fbStreamBufCount == 0) return false;
            if (frameIndex < _fbStreamBufStart || frameIndex >= _fbStreamBufStart + _fbStreamBufCount) {
                return false;
            }
            int slot = frameIndex % _fbStreamBufCapacity;
            data = _fbStreamBuffer[slot];
            if (data == null) return false;

            // Advance buffer start — discard frames we've passed (keep 10 behind for safety)
            int behind = frameIndex - _fbStreamBufStart;
            if (behind > 10) {
                int discard = behind - 10;
                _fbStreamBufStart += discard;
                _fbStreamBufCount -= discard;
            }
        }
        if (!fbFrameSizeOk(tex.getWidth(), tex.getHeight(), data.length)) return false;
        return fbUploadBytes(tex, data, 0, data.length);
    }

    /** Legacy/unscoped: upload frame frameIndex of whatever session owns the slot. */
    public static boolean fbStreamFrame(zombie.core.textures.Texture tex, int frameIndex) {
        return fbStreamFrameImpl(tex, frameIndex, 0, false);
    }

    /** Scoped: false if id does not own the slot, otherwise same as fbStreamFrame. */
    public static boolean fbStreamFrameSession(zombie.core.textures.Texture tex, int frameIndex, int id) {
        return fbStreamFrameImpl(tex, frameIndex, id, true);
    }

    public static void fbStreamSeek(double timeSec) {
        int session;
        String path;
        int w, h;
        double fps;
        synchronized (_fbStreamLock) {
            if (_fbSessionId == 0 || _fbSessionKind != FB_SESSION_STREAM) return;
            if (_fbStreamInputPath == null || _fbStreamWidth == 0) return;
            session = _fbSessionId;
            path = _fbStreamInputPath;
            w = _fbStreamWidth;
            h = _fbStreamHeight;
            fps = _fbStreamFps;
            int newStart = (int) Math.floor(timeSec * fps);
            _fbStreamBufStart = newStart;
            _fbStreamBufCount = 0;
            _fbStreamStatus = 2; // buffering
        }
        fbStartVideoStream(session, path, w, h, fps, timeSec);
    }

    /** Legacy unconditional stop: ends the current session if it is a stream session (no-op for a game session). */
    public static void fbStreamStop() {
        fbStopKind(FB_SESSION_STREAM);
    }

    /** Scoped stop: ends the session only if id owns the slot. Returns true if it did. */
    public static boolean fbStreamStopSession(int id) {
        return fbStopSession(id);
    }

    public static int fbStreamStatus() { return _fbStreamStatus; }
    public static String fbStreamError() { return _fbStreamError; }
    public static int fbStreamWidth() { return _fbStreamWidth; }
    public static int fbStreamHeight() { return _fbStreamHeight; }
    public static double fbStreamFps() { return _fbStreamFps; }
    public static double fbStreamDuration() { return _fbStreamDuration; }
    public static String fbStreamAudioPath() {
        String p = _fbStreamAudioPath;
        return (_fbStreamAudioReady && p != null) ? p : "";
    }
    public static boolean fbStreamAudioReady() { return _fbStreamAudioReady; }
    public static boolean fbStreamAudioDone() { return _fbStreamAudioDone; }
    public static int fbStreamTotalFrames() { return (int) Math.floor(_fbStreamDuration * _fbStreamFps); }
    public static int fbStreamBufferStart() {
        synchronized (_fbStreamLock) { return _fbStreamBufStart; }
    }
    public static int fbStreamBufferCount() {
        synchronized (_fbStreamLock) { return _fbStreamBufCount; }
    }

    // === PZFB Utilities ===

    public static String fbListDir(String dirPath) {
        try {
            java.io.File dir = new java.io.File(dirPath);
            if (!dir.exists() || !dir.isDirectory()) return "";
            java.io.File[] files = dir.listFiles();
            if (files == null || files.length == 0) return "";
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < files.length; i++) {
                if (files[i].isFile()) {
                    if (sb.length() > 0) sb.append("\n");
                    sb.append(files[i].getName());
                }
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    public static String fbReadTextFile(String path) {
        try {
            java.io.File f = new java.io.File(path);
            if (!f.exists()) return "";
            byte[] data = java.nio.file.Files.readAllBytes(f.toPath());
            return new String(data, java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    /** Copy a file from src to dst. Creates parent directories if needed. Returns true on success. */
    public static boolean fbCopyFile(String src, String dst) {
        try {
            java.io.File srcFile = new java.io.File(src);
            java.io.File dstFile = new java.io.File(dst);
            if (!srcFile.exists()) return false;
            java.io.File parent = dstFile.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            java.nio.file.Files.copy(srcFile.toPath(), dstFile.toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    // === PZFB Game — Bidirectional process I/O for interactive applications ===

    // Game process state (guarded by _fbStreamLock; volatile where read lock-free by getters)
    private static volatile Process _fbGameProc = null;
    private static volatile java.io.OutputStream _fbGameStdin = null;
    private static java.io.InputStream _fbGameStdout = null;
    private static Thread _fbGameReaderThread = null;
    private static volatile int _fbGameStatus = 0; // 0=idle 1=starting 2=running 3=exited 4=error
    private static volatile String _fbGameError = "";
    private static java.io.File _fbGameStderrLog = null;
    private static volatile boolean _fbShutdownHookRegistered = false;

    /**
     * Register a JVM shutdown hook the first time a game process is launched.
     * On normal JVM exit (and SIGTERM) it ends the current session with the same graceful
     * sequence as fbGameStop() and waits — bounded — for the reaper, so a cooperative child
     * (emulator saving SRAM) gets its chance before the JVM disappears.
     *
     * Limitation: shutdown hooks do NOT run on SIGKILL, power loss, or Windows
     * "End task" — those still require the user to clean up manually.
     */
    private static void ensureShutdownHookRegistered() {
        if (_fbShutdownHookRegistered) return;
        synchronized (Color.class) {
            if (_fbShutdownHookRegistered) return;
            try {
                Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
                    public void run() {
                        try {
                            Thread reaper;
                            synchronized (_fbStreamLock) {
                                reaper = fbEndSessionLocked();
                            }
                            if (reaper != null) {
                                reaper.start();
                                reaper.join(FB_STOP_GRACE_MS + 3000);
                            }
                        } catch (Throwable ignore) {}
                    }
                }, "PZFB-GameShutdown"));
                _fbShutdownHookRegistered = true;
            } catch (Throwable ignore) {
                // JVM already shutting down — best effort
            }
        }
    }

    /**
     * Launch a game process with bidirectional I/O. Legacy string-based overload.
     * Accepts a single whitespace-separated args string; arguments containing
     * spaces MUST be wrapped in double quotes. Only simple `"..."` quoting is
     * supported — no nested quotes, no backslash escapes.
     *
     * For any args derived from user input (paths that may contain spaces,
     * apostrophes, Unicode, OneDrive redirects, etc.), prefer
     * fbGameStartArgv(...) instead, which bypasses parsing entirely.
     *
     * stdout: read into ring buffer as raw RGBA frames (reuses fbStreamFrame for upload)
     * stdin: writable via fbGameSendInput for keyboard events
     * Shares the stream ring buffer — cannot run simultaneously with fbStreamStart.
     *
     * @param binaryPath Absolute path to the game binary
     * @param width      Frame width in pixels
     * @param height     Frame height in pixels
     * @param extraArgs  Additional command line arguments (space-separated; use "quotes" for paths with spaces)
     * @return the new session id (> 0) — 1.8.0; returned void before (Kahlua callers may ignore it)
     */
    public static int fbGameStart(String binaryPath, int width, int height, String extraArgs) {
        java.util.ArrayList<String> parsed = new java.util.ArrayList<String>();
        if (extraArgs != null && !extraArgs.trim().isEmpty()) {
            parsed.addAll(splitQuotedArgs(extraArgs));
        }
        return fbGameStartInternal(binaryPath, width, height, parsed);
    }

    /**
     * Launch a game process with bidirectional I/O. Argv-array overload (1.7.0+).
     * Each element of extraArgv is passed verbatim to the child process — no
     * string splitting, no quote parsing, no escaping. Recommended for any
     * paths that may contain spaces, quotes, backslashes, or Unicode.
     *
     * @param binaryPath Absolute path to the game binary
     * @param width      Frame width in pixels
     * @param height     Frame height in pixels
     * @param extraArgv  Additional command-line arguments as a String[] (null elements skipped)
     * @return the new session id (> 0) — 1.8.0; returned void before (Kahlua callers may ignore it)
     */
    public static int fbGameStartArgv(String binaryPath, int width, int height, String[] extraArgv) {
        java.util.ArrayList<String> parsed = new java.util.ArrayList<String>();
        if (extraArgv != null) {
            for (String a : extraArgv) {
                if (a != null) parsed.add(a);
            }
        }
        return fbGameStartInternal(binaryPath, width, height, parsed);
    }

    /**
     * Shared implementation — called by both the legacy string overload and
     * the new array overload. Registers the JVM shutdown hook on first call.
     * Ends whatever session (game or stream) occupies the shared slot first.
     * Always returns the new session id, even when the launch fails: the id then owns a
     * session in status 4 whose fbGameError() explains the failure.
     */
    private static int fbGameStartInternal(final String binaryPath, final int width, final int height,
                                           java.util.List<String> extraArgs) {
        ensureShutdownHookRegistered();

        final int session = fbBeginSession(FB_SESSION_GAME);

        final long frameBytes = (long) width * (long) height * 4L;
        if (width <= 0 || height <= 0 || frameBytes > Integer.MAX_VALUE) {
            synchronized (_fbStreamLock) {
                if (_fbSessionId == session) {
                    _fbGameError = "Invalid frame size " + width + "x" + height;
                    _fbGameStatus = 4;
                }
            }
            return session;
        }
        final int frameSize = (int) frameBytes;
        final int capacity = 60; // ~2 seconds at 35fps

        synchronized (_fbStreamLock) {
            if (_fbSessionId != session) return session;
            _fbGameError = "";
            _fbGameStatus = 1; // starting
            // Frame dimensions (reuse stream infrastructure) + ring buffer
            _fbStreamWidth = width;
            _fbStreamHeight = height;
            _fbStreamFrameSize = frameSize;
            _fbStreamBufCapacity = capacity;
            _fbStreamBuffer = new byte[capacity][];
            _fbStreamBufStart = 0;
            _fbStreamBufCount = 0;
        }

        // Fix permissions (Workshop may strip +x)
        try { new java.io.File(binaryPath).setExecutable(true); } catch (Exception ignore) {}

        // Build args: [binaryPath, ...extraArgs]
        java.util.ArrayList<String> argList = new java.util.ArrayList<>();
        argList.add(binaryPath);
        if (extraArgs != null) {
            for (String a : extraArgs) argList.add(a);
        }

        try {
            // mergeStderr=false: stdout carries binary RGBA frames
            ProcessBuilder pb = buildHostProcess(false, argList.toArray(new String[0]));

            // Set working directory to binary's parent (ensures DLLs are found,
            // config files can be written, and avoids UAC issues on Windows)
            java.io.File binDir = new java.io.File(binaryPath).getParentFile();
            if (binDir != null && binDir.isDirectory()) {
                pb.directory(binDir);
            }

            // Capture stderr to temp file for diagnostics (overrides DISCARD from buildHostProcess)
            java.io.File stderrLogTmp = null;
            try {
                stderrLogTmp = java.io.File.createTempFile("pzfb_game_", ".log");
                stderrLogTmp.deleteOnExit();
                pb.redirectError(stderrLogTmp);
            } catch (Exception ignore) {
                // Fall through with DISCARD if temp file creation fails
            }
            final java.io.File stderrLog = stderrLogTmp;

            final Process proc = pb.start();
            final java.io.OutputStream stdin = proc.getOutputStream();
            final java.io.InputStream stdout = proc.getInputStream();

            synchronized (_fbStreamLock) {
                if (_fbSessionId != session) {
                    // Session ended while we were launching (e.g. JVM shutdown) — reap it.
                    fbMakeReaper(proc, stdin, stdout, null, null, stderrLog, null).start();
                    return session;
                }
                _fbGameProc = proc;
                _fbGameStdin = stdin;
                _fbGameStdout = stdout;
                _fbGameStderrLog = stderrLog;
            }

            // Reader thread — reads frames from stdout into the ring buffer.
            // Everything it publishes is gated on `session` still owning the slot.
            Thread reader = new Thread(new Runnable() {
                public void run() {
                    int frameIndex = 0;
                    try {
                        for (;;) {
                            // Wait for ring-buffer space; leave as soon as the session ended
                            for (;;) {
                                synchronized (_fbStreamLock) {
                                    if (_fbSessionId != session) return;
                                    if (_fbStreamBufCount < _fbStreamBufCapacity) break;
                                }
                                try { Thread.sleep(5); } catch (InterruptedException ie) { return; }
                            }

                            // Read one complete frame
                            byte[] frame = new byte[frameSize];
                            int read = 0;
                            while (read < frameSize) {
                                int n = stdout.read(frame, read, frameSize - read);
                                if (n == -1) break;
                                read += n;
                            }
                            if (read != frameSize) break; // EOF or incomplete

                            // Push to ring buffer — never into a newer session's buffer
                            synchronized (_fbStreamLock) {
                                if (_fbSessionId != session || _fbStreamBuffer == null) return;
                                int slot = (_fbStreamBufStart + _fbStreamBufCount) % _fbStreamBufCapacity;
                                _fbStreamBuffer[slot] = frame;
                                _fbStreamBufCount++;
                                frameIndex++;
                                // Transition to running after first frame
                                if (_fbGameStatus == 1) {
                                    _fbGameStatus = 2; // running
                                }
                            }
                        }

                        // stdout EOF: the child exited (or is about to)
                        if (_fbSessionId != session) return;
                        int exitCode = -1;
                        String detail = "";
                        if (frameIndex == 0) {
                            try {
                                if (proc.waitFor(2000, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                                    exitCode = proc.exitValue();
                                }
                            } catch (Exception ignore) {}
                            detail = readLastLines(stderrLog, 5);
                        }
                        synchronized (_fbStreamLock) {
                            if (_fbSessionId != session) return;
                            if (frameIndex == 0) {
                                // Never produced a frame — report as error with diagnostics
                                _fbGameError = "Process exited immediately (code " + exitCode + ")"
                                    + (detail.isEmpty() ? "" : ": " + detail);
                                _fbGameStatus = 4; // error
                            } else {
                                _fbGameStatus = 3; // normal exit
                            }
                        }
                    } catch (Exception e) {
                        synchronized (_fbStreamLock) {
                            if (_fbSessionId != session) return; // stream closed by a stop — expected
                            _fbGameError = "Game read error: " + e.getMessage();
                            _fbGameStatus = 4; // error
                        }
                    }
                }
            }, "PZFB-GameReader");
            reader.setDaemon(true);
            synchronized (_fbStreamLock) {
                if (_fbSessionId == session) _fbGameReaderThread = reader;
            }
            reader.start();

        } catch (Exception e) {
            synchronized (_fbStreamLock) {
                if (_fbSessionId == session) {
                    _fbGameError = "Game start failed: " + e.getMessage();
                    _fbGameStatus = 4;
                }
            }
        }
        return session;
    }

    /**
     * Send a key event to the running game process via stdin.
     * Protocol: 2 bytes [pressed, keycode]
     */
    public static void fbGameSendInput(int keycode, int pressed) {
        java.io.OutputStream os = _fbGameStdin;
        if (os == null) return;
        try {
            synchronized (os) {
                os.write(pressed & 0xFF);
                os.write(keycode & 0xFF);
                os.flush();
            }
        } catch (Exception ignore) {
            // Process may have exited — silently ignore
        }
    }

    /** Check if the game process is still alive. */
    public static boolean fbGameIsRunning() {
        Process p = _fbGameProc;
        return p != null && p.isAlive();
    }

    /** Get game process status: 0=idle 1=starting 2=running 3=exited 4=error */
    public static int fbGameStatus() { return _fbGameStatus; }

    /** Get error message (empty string if no error). */
    public static String fbGameError() { return _fbGameError; }

    /**
     * Legacy unconditional stop: ends the current session if it is a game session and
     * stops its process gracefully (Contract C2) on a daemon reaper thread. Returns
     * immediately. No-op when the slot is owned by a stream session.
     */
    public static void fbGameStop() {
        fbStopKind(FB_SESSION_GAME);
    }

    /** Scoped stop: ends the session only if id owns the slot. Returns true if it did. */
    public static boolean fbGameStopSession(int id) {
        return fbStopSession(id);
    }

    // === END PZFB EXTENSION ===
}
