package unboundtech.client.gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.client.lib.UtilsFX;
import unboundtech.UnboundTech;
import unboundtech.common.gui.ContainerMachine;
import unboundtech.common.tiles.TileMachine;

/**
 * Экран машины (ХФ-7). Каркас рисует панель, имя, запас EU, зачем машина
 * нужна и что с ней сейчас; наследник рисует своё в {@link #drawMachine()}.
 *
 * <p>Наследник пользуется деталями: аспект с числом, стрелка, шкала, кнопка,
 * ячейка. Координаты у всех от угла панели, а подсказку и нажатие деталь
 * заводит сама, пока рисуется.
 *
 * <p>Панелей две: 176x166 для машин без ячеек и 184x193 с инвентарём. Картинки
 * делает tools/gen_gui_assets.py, места деталей на листе должны совпадать.
 */
@SideOnly(Side.CLIENT)
public abstract class GuiMachine extends GuiContainer {

    private static final ResourceLocation PANEL = texture("machine_frame");
    private static final ResourceLocation PANEL_SLOTS = texture("machine_panel_slots");
    private static final ResourceLocation WIDGETS = texture("machine_widgets");

    protected static final int TEXT = 0xD9D2C0;
    protected static final int DIM = 0x8F8A80;
    private static final int GAUGE_H = 52;

    protected final TileMachine tile;
    private final boolean withSlots;

    private final List<Tip> tips = new ArrayList<>();
    private final List<Button> buttons = new ArrayList<>();
    private int mouseX;
    private int mouseY;

    /** Место на экране с подсказкой. */
    private static class Tip {
        final int x;
        final int y;
        final int w;
        final int h;
        final List<String> lines;

        Tip(int x, int y, int w, int h, List<String> lines) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.lines = lines;
        }

        boolean holds(int px, int py) {
            return px >= this.x && px < this.x + this.w && py >= this.y && py < this.y + this.h;
        }
    }

    private static final class Button extends Tip {
        final int id;

        Button(int id, int x, int y, int w, int h) {
            super(x, y, w, h, Collections.<String>emptyList());
            this.id = id;
        }
    }

    protected GuiMachine(ContainerMachine container) {
        super(container);
        this.tile = container.getTile();
        this.withSlots = this.tile.slots() != null;
        this.xSize = this.withSlots ? 184 : 176;
        this.ySize = this.withSlots ? 193 : 166;
    }

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(UnboundTech.MODID, "textures/gui/" + name + ".png");
    }

    /** Содержимое машины; координаты от угла панели. */
    protected abstract void drawMachine();

    /** Перевод строки этой машины. */
    protected final String text(String key, Object... args) {
        return I18n.format("unboundtech.gui." + this.tile.key() + "." + key, args);
    }

    /** Как машиной пользоваться; видно в подсказке значка «i». */
    protected String help() {
        return this.text("help");
    }

    // ================= каркас =================

    @Override
    public void drawScreen(int mx, int my, float partialTicks) {
        this.drawDefaultBackground();
        super.drawScreen(mx, my, partialTicks);
        this.renderHoveredToolTip(mx, my);
        Slot under = this.getSlotUnderMouse();
        if (under != null && under.getHasStack()) {
            return;   // здесь уже подсказка самого предмета
        }
        for (Tip tip : this.tips) {
            if (tip.holds(mx - this.guiLeft, my - this.guiTop)) {
                List<String> wrapped = new ArrayList<>();
                for (String line : tip.lines) {
                    wrapped.addAll(this.fontRenderer.listFormattedStringToWidth(line, 200));
                }
                this.drawHoveringText(wrapped, mx, my);
                break;
            }
        }
    }

    @Override
    protected void drawGuiContainerBackgroundLayer(float partialTicks, int mx, int my) {
        this.tips.clear();
        this.buttons.clear();
        this.mouseX = mx - this.guiLeft;
        this.mouseY = my - this.guiTop;
        GlStateManager.pushMatrix();
        GlStateManager.translate(this.guiLeft, this.guiTop, 0);
        this.reset();
        this.mc.getTextureManager().bindTexture(this.withSlots ? PANEL_SLOTS : PANEL);
        this.drawTexturedModalRect(0, 0, 0, 0, this.xSize, this.ySize);
        this.drawHeader();
        int[] places = this.tile.slotPlaces();
        for (int i = 0; i < places.length; i += 2) {
            this.sprite(places[i] - 1, places[i + 1] - 1, 0, 0, 18, 18);
        }
        this.drawMachine();
        this.reset();
        GlStateManager.popMatrix();
    }

    private void drawHeader() {
        String title = this.tile.getBlockType().getLocalizedName();
        this.fontRenderer.drawString(title, (this.xSize - this.fontRenderer.getStringWidth(title)) / 2,
                10, 0xE6C87A);
        if (this.withSlots) {
            this.gauge(12, 21);
            this.sprite(this.xSize - 21, 9, 34, 100, 9, 9);
            this.tip(this.xSize - 21, 9, 9, 9, this.text("what"), "§7" + this.help());
            this.paragraph(this.tile.status().getFormattedText(), 12, 81, 160, 2, TEXT);
        } else {
            this.gauge(26, 26);
            this.sprite(140, 98, 34, 100, 9, 9);
            this.tip(140, 98, 9, 9, this.text("what"), "§7" + this.help());
            this.fontRenderer.drawString(this.text("what"), 26, 99, DIM);
            this.paragraph(this.tile.status().getFormattedText(), 26, 111, 124, 4, TEXT);
        }
        this.reset();
    }

    /** Шкала EU: запас, черта на цене одной операции и точные числа в подсказке. */
    private void gauge(int x, int y) {
        int energy = this.tile.viewEnergy();
        int capacity = this.tile.energyCapacity();
        int price = this.tile.viewPrice();
        this.sprite(x - 1, y - 1, 20, 0, 14, 54);
        int filled = energy <= 0 ? 0 : Math.max(1, (int) ((long) GAUGE_H * energy / capacity));
        filled = Math.min(GAUGE_H, filled);
        this.sprite(x, y + GAUGE_H - filled, 36, GAUGE_H - filled, 12, filled);
        List<String> lines = new ArrayList<>();
        lines.add(I18n.format("unboundtech.gui.energy", energy, capacity));
        if (price > 0) {
            int mark = y + GAUGE_H - (int) Math.ceil((double) GAUGE_H * price / capacity);
            boolean enough = energy >= price;
            drawRect(x, mark, x + 12, mark + 1, enough ? 0xFFFFFFFF : 0xFFFF5544);
            lines.add("§7" + I18n.format("unboundtech.gui.price", price));
        }
        this.tip(x - 1, y - 1, 14, 54, lines.toArray(new String[0]));
        this.reset();
    }

    /** Абзац с переносом; что не влезло, целиком видно в подсказке. */
    private void paragraph(String text, int x, int y, int width, int maxLines, int colour) {
        List<String> lines = this.fontRenderer.listFormattedStringToWidth(text, width);
        for (int i = 0; i < lines.size() && i < maxLines; i++) {
            this.fontRenderer.drawString(lines.get(i), x, y + i * 9, colour);
        }
        if (lines.size() > maxLines) {
            this.tip(x, y, width, maxLines * 9, text);
        }
    }

    @Override
    protected void mouseClicked(int mx, int my, int button) throws IOException {
        for (Button b : this.buttons) {
            if (button == 0 && b.holds(mx - this.guiLeft, my - this.guiTop)) {
                this.mc.getSoundHandler().playSound(
                        PositionedSoundRecord.getMasterRecord(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                // Ванильный канал кнопок контейнера, без своего пакета.
                this.mc.playerController.sendEnchantPacket(this.inventorySlots.windowId, b.id);
                return;
            }
        }
        super.mouseClicked(mx, my, button);
    }

    // ================= детали =================

    /** Состояние GL, в котором рисуются плоские детали; чужой код его сбивает. */
    private void reset() {
        GlStateManager.disableLighting();
        GlStateManager.alphaFunc(516, 0.1F);
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private void sprite(int x, int y, int u, int v, int w, int h) {
        this.mc.getTextureManager().bindTexture(WIDGETS);
        this.drawTexturedModalRect(x, y, u, v, w, h);
    }

    protected final void tip(int x, int y, int w, int h, String... lines) {
        this.tips.add(new Tip(x, y, w, h, Arrays.asList(lines)));
    }

    protected final void label(String text, int x, int y, int colour) {
        this.fontRenderer.drawString(text, x, y, colour);
        this.reset();
    }

    protected final void labelCentered(String text, int x, int y, int colour) {
        this.label(text, x - this.fontRenderer.getStringWidth(text) / 2, y, colour);
    }

    /** Ячейка аспекта: значок, число и подсказка с именем. Пустая, если аспекта нет. */
    protected final void aspect(int x, int y, Aspect aspect, int amount, String... more) {
        this.aspect(x, y, aspect, amount, false, more);
    }

    /** Вместо количества: значок без числа. */
    protected static final int NO_COUNT = -1;

    /** То же; ghost — бледный значок аспекта, который сюда попадёт. */
    protected final void aspect(int x, int y, Aspect aspect, int amount, boolean ghost, String... more) {
        this.sprite(x - 1, y - 1, 64, 0, 18, 18);
        if (aspect != null) {
            UtilsFX.drawTag(x, y, aspect, 0, 0, this.zLevel, 771, ghost ? 0.25F : 1.0F, false);
            this.reset();
            if (!ghost && amount != NO_COUNT) {
                this.count(x, y, amount);
            }
        }
        List<String> lines = new ArrayList<>();
        if (aspect != null) {
            lines.add(aspect.getName() + (ghost || amount == NO_COUNT ? "" : ": " + amount));
            lines.add("§8" + aspect.getLocalizedDescription());
        }
        for (String line : more) {
            lines.add("§7" + line);
        }
        if (!lines.isEmpty()) {
            this.tip(x - 1, y - 1, 18, 18, lines.toArray(new String[0]));
        }
    }

    /** Число в правом нижнем углу значка, как у стопки предметов. */
    private void count(int x, int y, int amount) {
        String text = String.valueOf(amount);
        this.fontRenderer.drawStringWithShadow(text,
                x + 17 - this.fontRenderer.getStringWidth(text), y + 9,
                amount > 0 ? 0xFFFFFF : 0xFF7766);
        this.reset();
    }

    /** Красная рамка ячейки: дальше не примет. */
    protected final void warn(int x, int y) {
        drawRect(x - 1, y - 1, x + 17, y, 0xFFE0483A);
        drawRect(x - 1, y + 16, x + 17, y + 17, 0xFFE0483A);
        drawRect(x - 1, y, x, y + 16, 0xFFE0483A);
        drawRect(x + 16, y, x + 17, y + 16, 0xFFE0483A);
        this.reset();
    }

    /** Стрелка от 9 до 40 пикселей; золото заливает её по ходу работы. */
    protected final void arrow(int x, int y, int width, double done) {
        this.sprite(x, y, 40 - width, 60, width, 9);
        int full = (int) Math.round(width * clamp(done));
        this.sprite(x, y, 40 - width, 70, full, 9);
    }

    /** Столбик жидкости заданного цвета, растёт снизу вверх. */
    protected final void tube(int x, int y, int w, int h, double part, int rgb, String... lines) {
        this.trough(x, y, w, h);
        int filled = part <= 0 ? 0 : Math.max(1, (int) Math.round(h * clamp(part)));
        this.tint(rgb);
        this.sprite(x, y + h - filled, 50, GAUGE_H - filled, w, filled);
        this.reset();
        this.tip(x - 1, y - 1, w + 2, h + 2, lines);
    }

    /** Полоса слева направо. */
    protected final void bar(int x, int y, int w, int h, double part, int rgb, String... lines) {
        this.trough(x, y, w, h);
        int filled = part <= 0 ? 0 : Math.max(1, (int) Math.round(w * clamp(part)));
        this.tint(rgb);
        for (int dx = 0; dx < filled; dx += 8) {
            this.sprite(x + dx, y, 52, 4, Math.min(8, filled - dx), h);
        }
        this.reset();
        if (lines.length > 0) {
            this.tip(x - 1, y - 1, w + 2, h + 2, lines);
        }
    }

    /** Тёмный цвет (Perditio) поднимаем, иначе столбик сливается с желобом. */
    private void tint(int rgb) {
        if ((rgb >> 16 & 255) + (rgb >> 8 & 255) + (rgb & 255) < 0xE0) {
            rgb = (rgb >> 1 & 0x7F7F7F) + 0x505050;
        }
        GlStateManager.color((rgb >> 16 & 255) / 255.0F, (rgb >> 8 & 255) / 255.0F,
                (rgb & 255) / 255.0F, 1.0F);
    }

    private void trough(int x, int y, int w, int h) {
        drawRect(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF545154);
        drawRect(x - 1, y - 1, x + w, y + h, 0xFF060608);
        drawRect(x, y, x + w, y + h, 0xFF19191C);
        this.reset();
    }

    private static double clamp(double part) {
        return Math.max(0, Math.min(1, part));
    }

    /** Лампа: 0 — погасла, 1 — зелёная, 2 — жёлтая, 3 — красная. */
    protected final void lamp(int x, int y, int colour) {
        this.sprite(x, y, colour * 8, 100, 8, 8);
    }

    /** Кнопка с подписью; выбранная латунная. */
    protected final void button(int id, int x, int y, int w, int h, String label, boolean chosen,
                                String... lines) {
        this.plate(id, x, y, w, h, chosen, lines);
        this.fontRenderer.drawStringWithShadow(label,
                x + (w - this.fontRenderer.getStringWidth(label)) / 2, y + (h - 7) / 2,
                chosen ? 0xFFF6D2 : TEXT);
        this.reset();
    }

    /** Кнопка со значком аспекта. */
    protected final void button(int id, int x, int y, Aspect aspect, boolean chosen, String... lines) {
        this.plate(id, x, y, 20, 20, chosen, lines);
        UtilsFX.drawTag(x + 2, y + 2, aspect, 0, 0, this.zLevel, 771, 1.0F, false);
        this.reset();
    }

    private void plate(int id, int x, int y, int w, int h, boolean chosen, String[] lines) {
        Button button = new Button(id, x, y, w, h);
        this.buttons.add(button);
        int u = chosen ? 48 : button.holds(this.mouseX, this.mouseY) ? 24 : 0;
        // Кромки берутся с листа как есть, середина повторяется.
        for (int dx = 0; dx < w; ) {
            boolean right = dx >= w - 3;
            int pw = dx == 0 || right ? 3 : Math.min(18, w - 3 - dx);
            int pu = u + (dx == 0 ? 0 : right ? 21 : 3);
            for (int dy = 0; dy < h; ) {
                boolean bottom = dy >= h - 3;
                int ph = dy == 0 || bottom ? 3 : Math.min(8, h - 3 - dy);
                this.sprite(x + dx, y + dy, pu, 84 + (dy == 0 ? 0 : bottom ? 11 : 3), pw, ph);
                dy += ph;
            }
            dx += pw;
        }
        if (lines.length > 0) {
            this.tip(x, y, w, h, lines);
        }
    }

    protected final void item(ItemStack stack, int x, int y) {
        RenderHelper.enableGUIStandardItemLighting();
        this.itemRender.renderItemIntoGUI(stack, x, y);
        RenderHelper.disableStandardItemLighting();
        this.reset();
    }

    /** Бледный предмет в пустой ячейке: что сюда класть. */
    protected final void hint(int slot, ItemStack stack) {
        Slot place = this.inventorySlots.getSlot(slot);
        if (place.getHasStack()) {
            return;
        }
        this.item(stack, place.xPos, place.yPos);
        GlStateManager.disableDepth();
        drawRect(place.xPos, place.yPos, place.xPos + 16, place.yPos + 16, 0xB4282829);
        GlStateManager.enableDepth();
        this.reset();
    }
}
