package unboundtech.client.gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Mouse;
import unboundtech.client.pda.PdaArt;
import unboundtech.client.pda.PdaData;
import unboundtech.client.pda.PdaHand;
import unboundtech.common.items.ItemMechanistPda;
import unboundtech.common.pda.PdaNet;
import unboundtech.common.rift.RiftKind;

/** Экран КПК: карта крупнее, список Разломов и кнопка «Вести». Панель рисует tools/gen_pda.py. */
@SideOnly(Side.CLIENT)
public class GuiMechanistPda extends GuiScreen {

    /** Точек на стороне карты. */
    public static final int MAP = 164;
    private static final int WIDTH = 316;
    private static final int HEIGHT = 208;
    private static final int MAP_AT = 14;
    private static final int LIST_X = 186;
    private static final int LIST_Y = 26;
    private static final int SIFT_Y = 10;
    private static final int SIFT_STEP = 15;
    private static final int SIZE_X = LIST_X + 5 * SIFT_STEP + 2;
    private static final int SIZE_W = 41;
    private static final String[] SIZES = {"any", "only_large", "only_small"};
    private static final int ROW_W = 118;
    private static final int ROW_H = 20;
    private static final int ROWS = 4;
    private static final int ABOUT_Y = LIST_Y + ROWS * ROW_H + 5;
    private static final int BUTTON_W = 58;
    private static final int BUTTON_H = 16;
    private static final int BUTTON_Y = 182;
    private static final int LEAD_X = LIST_X;
    private static final int ZOOM_X = LIST_X + 60;

    private static final int BRIGHT = 0xE8E2D0;
    private static final int DIM = 0x9A948A;
    private static final int GOLD = 0xFFC268;

    /** Отбор живёт до выхода из игры: открывать экран приходится часто. */
    private static int shop = -1;
    private static int sizes;

    /** Один на все открытия: у каждого своя текстура в видеопамяти. */
    private static final PdaArt ART = new PdaArt(MAP, GuiMechanistPda::sifted);

    private final EnumHand hand;
    @Nullable
    private BlockPos chosen;
    private int scroll;
    private int left;
    private int top;

    public GuiMechanistPda(EnumHand hand) {
        this.hand = hand;
    }

    @Override
    public void initGui() {
        this.left = (this.width - WIDTH) / 2;
        this.top = (this.height - HEIGHT) / 2;
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private ItemStack device() {
        return this.mc.player.getHeldItem(this.hand);
    }

    @Override
    public void updateScreen() {
        if (!(this.device().getItem() instanceof ItemMechanistPda)) {
            this.mc.displayGuiScreen(null);
        }
    }

    /** Работает ли прибор здесь и сейчас. */
    private boolean live() {
        return ItemMechanistPda.on(this.device()) && this.mc.player.dimension == 0;
    }

    @Nullable
    private PdaNet.Signal chosen() {
        for (PdaNet.Signal next : PdaData.signals()) {
            if (next.origin.equals(this.chosen)) {
                return next;
            }
        }
        return null;
    }

    /** Проходит ли Разлом отбор по цеху и размеру. */
    private static boolean sifted(PdaNet.Signal signal) {
        return (shop < 0 || signal.kind.ordinal() == shop)
                && (sizes == 0 || signal.small == (sizes == 2));
    }

    private static List<PdaNet.Signal> list() {
        List<PdaNet.Signal> out = new ArrayList<>(PdaData.signals());
        out.removeIf(signal -> !sifted(signal));
        return out;
    }

    // ================= рисование =================

    @Override
    public void drawScreen(int mouseX, int mouseY, float partial) {
        this.drawDefaultBackground();
        ItemStack stack = this.device();
        GlStateManager.pushMatrix();
        GlStateManager.translate(this.left, this.top, 0.0F);
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        this.sheet();
        drawModalRectWithCustomSizedTexture(0, 0, 0.0F, 0.0F, WIDTH, HEIGHT, PdaArt.SHEET_W, PdaArt.SHEET_H);
        if (stack.getItem() instanceof ItemMechanistPda) {
            int x = mouseX - this.left;
            int y = mouseY - this.top;
            if (this.live()) {
                this.drawMap(stack, partial);
                this.drawSift(x, y);
                this.drawList(x, y);
                this.drawAbout();
                this.drawButtons(stack, x, y);
            } else {
                String why = I18n.format(ItemMechanistPda.on(stack) ? "unboundtech.pda.no_signal"
                        : "unboundtech.pda.no_charge");
                this.drawCenteredString(this.fontRenderer, why, MAP_AT + MAP / 2, MAP_AT + MAP / 2 - 4, 0xE45A40);
            }
        }
        GlStateManager.popMatrix();
        PdaNet.Signal under = this.live() ? this.under(mouseX, mouseY) : null;
        if (under != null) {
            List<String> tip = new ArrayList<>();
            tip.add("§6" + I18n.format(under.kind.titleKey(under.small)));
            tip.add("§7" + this.whereabouts(under));
            this.drawHoveringText(tip, mouseX, mouseY);
        }
        int over = this.live() ? this.shopAt(mouseX - this.left, mouseY - this.top) : -1;
        if (over >= 0) {
            this.drawHoveringText(I18n.format(RiftKind.byIndex(over).titleKey(false)), mouseX, mouseY);
        }
    }

    private void sheet() {
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        this.mc.getTextureManager().bindTexture(PdaArt.SHEET);
        GlStateManager.enableBlend();
    }

    private void drawMap(ItemStack stack, float partial) {
        int zoom = ItemMechanistPda.zoom(stack);
        ItemMechanistPda.Goal goal = ItemMechanistPda.goal(stack);
        GlStateManager.pushMatrix();
        GlStateManager.translate(MAP_AT, MAP_AT, 0.0F);
        ART.draw(this.mc.player, zoom, goal, partial, this.chosen);
        GlStateManager.popMatrix();
        if (goal != null) {
            this.sheet();
            GlStateManager.pushMatrix();
            GlStateManager.translate(MAP_AT + 7.0F, 190.0F, 0.0F);
            PdaArt.needle(this.mc.player, goal.entrance, partial);
            GlStateManager.popMatrix();
            PdaHand.fit(this.fontRenderer, I18n.format("unboundtech.pda.goal",
                    I18n.format(goal.kind.titleKey(goal.small)), PdaHand.distance(this.mc.player, goal)),
                    MAP_AT + 16, 186, MAP - 16, GOLD);
        } else {
            PdaHand.fit(this.fontRenderer, I18n.format("unboundtech.pda.reach",
                    MAP * ItemMechanistPda.SCALE[zoom] / 2), MAP_AT, 186, MAP, DIM);
        }
    }

    /** Значок цеха над списком под этой точкой или −1. */
    private int shopAt(int x, int y) {
        return this.over(x, y, LIST_X, SIFT_Y, 5 * SIFT_STEP, 14) ? (x - LIST_X) / SIFT_STEP : -1;
    }

    /** Отбор: пять значков цехов и размер. */
    private void drawSift(int mouseX, int mouseY) {
        for (RiftKind kind : RiftKind.values()) {
            int x = LIST_X + kind.ordinal() * SIFT_STEP;
            boolean lit = shop == kind.ordinal();
            this.frame(x, 13, lit, this.shopAt(mouseX, mouseY) == kind.ordinal());
            this.sheet();
            if (!lit && shop >= 0) {
                GlStateManager.color(0.45F, 0.45F, 0.45F, 1.0F);
            }
            PdaArt.part(x + 1, SIFT_Y + 1, kind.ordinal() * 16, 0, 11, 11);
        }
        boolean under = this.over(mouseX, mouseY, SIZE_X, SIFT_Y, SIZE_W, 14);
        this.frame(SIZE_X, SIZE_W, sizes > 0, under);
        String text = I18n.format("unboundtech.pda." + SIZES[sizes]);
        int width = Math.min(SIZE_W - 6, this.fontRenderer.getStringWidth(text));
        PdaHand.fit(this.fontRenderer, text, SIZE_X + (SIZE_W - width) / 2, SIFT_Y + 3, SIZE_W - 6,
                sizes > 0 || under ? GOLD : BRIGHT);
    }

    /** Рамка маленькой кнопки отбора. */
    private void frame(int x, int width, boolean lit, boolean under) {
        drawRect(x, SIFT_Y, x + width, SIFT_Y + 13, lit ? 0xFFCBA64C : under ? 0xFF786234 : 0xFF3A3738);
        drawRect(x + 1, SIFT_Y + 1, x + width - 1, SIFT_Y + 12, lit ? 0xFF342D22 : 0xFF1C1B1E);
    }

    private void drawList(int mouseX, int mouseY) {
        List<PdaNet.Signal> all = list();
        this.scroll = MathHelper.clamp(this.scroll, 0, Math.max(0, all.size() - ROWS));
        for (int i = 0; i < ROWS && this.scroll + i < all.size(); i++) {
            PdaNet.Signal next = all.get(this.scroll + i);
            int y = LIST_Y + i * ROW_H;
            boolean under = this.over(mouseX, mouseY, LIST_X, y, ROW_W, ROW_H);
            this.sheet();
            PdaArt.part(LIST_X, y, 0, 64 + (next.origin.equals(this.chosen) ? 2 : under ? 1 : 0) * ROW_H,
                    ROW_W, ROW_H);
            PdaArt.sign(next, LIST_X + 10, y + 10);
            PdaHand.fit(this.fontRenderer, I18n.format(next.kind.titleKey(next.small)), LIST_X + 20, y + 2,
                    ROW_W - 24, BRIGHT);
            PdaHand.fit(this.fontRenderer, this.whereabouts(next), LIST_X + 20, y + 10, ROW_W - 24,
                    next.cleared || next.visited ? 0x6AD07C : DIM);
        }
        if (all.size() > ROWS) {   // ползунок справа
            int track = ROWS * ROW_H;
            int bar = Math.max(8, track * ROWS / all.size());
            int at = (track - bar) * this.scroll / (all.size() - ROWS);
            drawRect(LIST_X + ROW_W, LIST_Y, LIST_X + ROW_W + 2, LIST_Y + track, 0xFF141416);
            drawRect(LIST_X + ROW_W, LIST_Y + at, LIST_X + ROW_W + 2, LIST_Y + at + bar, 0xFFB08A3C);
        }
        if (all.isEmpty()) {
            String text = I18n.format(!PdaData.signals().isEmpty() ? "unboundtech.pda.none_such"
                    : !PdaData.heard() || PdaData.waiting() > 0 ? "unboundtech.pda.listening"
                    : "unboundtech.pda.nothing");
            this.fontRenderer.drawSplitString(text, LIST_X, LIST_Y + 4, ROW_W, DIM);
        }
    }

    /** «1240 бл., СВ», а у пройденного ещё и отметка словом. */
    private String whereabouts(PdaNet.Signal signal) {
        double dx = signal.entrance.getX() + 0.5 - this.mc.player.posX;
        double dz = signal.entrance.getZ() + 0.5 - this.mc.player.posZ;
        int side = MathHelper.floor(Math.toDegrees(Math.atan2(dx, -dz)) / 45.0 + 0.5) & 7;
        String text = I18n.format("unboundtech.pda.whereabouts", (int) Math.sqrt(dx * dx + dz * dz),
                I18n.format("unboundtech.pda.side." + side));
        return signal.cleared ? I18n.format("unboundtech.pda.cleared", text)
                : signal.visited ? I18n.format("unboundtech.pda.visited", text) : text;
    }

    private void drawAbout() {
        PdaNet.Signal signal = this.chosen();
        String text;
        if (signal != null) {
            text = I18n.format("unboundtech.rift." + signal.kind.key + ".about") + "\n"
                    + I18n.format(signal.small ? "unboundtech.pda.small" : "unboundtech.pda.large");
        } else if (PdaData.waiting() > 0) {
            text = I18n.format("unboundtech.pda.scanning", PdaData.waiting());
        } else {
            text = PdaData.signals().isEmpty() ? "" : I18n.format("unboundtech.pda.pick_list");
        }
        // русская строка длиннее английской: мельче ровно настолько, чтобы влезло
        int room = BUTTON_Y - 4 - ABOUT_Y;
        float size = 1.0F;
        while (size > 0.5F && this.fontRenderer.getWordWrappedHeight(text, (int) (ROW_W / size)) * size > room) {
            size -= 0.05F;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(LIST_X, ABOUT_Y, 0.0F);
        GlStateManager.scale(size, size, 1.0F);
        this.fontRenderer.drawSplitString(text, 0, 0, (int) (ROW_W / size), BRIGHT);
        GlStateManager.popMatrix();
    }

    private void drawButtons(ItemStack stack, int mouseX, int mouseY) {
        boolean leads = this.leads(stack);
        this.button(LEAD_X, I18n.format(leads ? "unboundtech.pda.stop" : "unboundtech.pda.lead"),
                this.chosen() != null || leads, leads, mouseX, mouseY);
        this.button(ZOOM_X, I18n.format(ItemMechanistPda.zoom(stack) == 0 ? "unboundtech.pda.closer"
                : "unboundtech.pda.wider"), true, false, mouseX, mouseY);
    }

    private void button(int x, String text, boolean enabled, boolean lit, int mouseX, int mouseY) {
        boolean under = enabled && this.over(mouseX, mouseY, x, BUTTON_Y, BUTTON_W, BUTTON_H);
        this.sheet();
        PdaArt.part(x, BUTTON_Y, lit ? 120 : under ? 60 : 0, 128, BUTTON_W, BUTTON_H);
        int width = Math.min(BUTTON_W - 8, this.fontRenderer.getStringWidth(text));
        PdaHand.fit(this.fontRenderer, text, x + (BUTTON_W - width) / 2, BUTTON_Y + 4, BUTTON_W - 8,
                !enabled ? 0x5E5A54 : under ? GOLD : BRIGHT);
    }

    /** Ведёт ли прибор к выбранному; если не выбрано ничего — ведёт ли вообще. */
    private boolean leads(ItemStack stack) {
        ItemMechanistPda.Goal goal = ItemMechanistPda.goal(stack);
        return goal != null && (this.chosen() == null || goal.origin.equals(this.chosen));
    }

    // ================= мышь =================

    private boolean over(int x, int y, int left, int top, int width, int height) {
        return x >= left && y >= top && x < left + width && y < top + height;
    }

    @Nullable
    private PdaNet.Signal under(int mouseX, int mouseY) {
        int x = mouseX - this.left - MAP_AT;
        int y = mouseY - this.top - MAP_AT;
        return this.over(x, y, 0, 0, MAP, MAP)
                ? ART.under(x, y, ItemMechanistPda.zoom(this.device())) : null;
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        super.mouseClicked(mouseX, mouseY, button);
        if (button != 0 || !this.live()) {
            return;
        }
        ItemStack stack = this.device();
        int x = mouseX - this.left;
        int y = mouseY - this.top;
        PdaNet.Signal under = this.under(mouseX, mouseY);
        int row = this.scroll + (y - LIST_Y) / ROW_H;
        List<PdaNet.Signal> all = list();
        if (under == null && this.over(x, y, LIST_X, LIST_Y, ROW_W, ROWS * ROW_H) && row < all.size()) {
            under = all.get(row);
        }
        int over = this.shopAt(x, y);
        if (under != null) {
            this.chosen = under.origin;
        } else if (over >= 0) {
            shop = shop == over ? -1 : over;
        } else if (this.over(x, y, SIZE_X, SIFT_Y, SIZE_W, 14)) {
            sizes = (sizes + 1) % SIZES.length;
        } else if (this.over(x, y, LEAD_X, BUTTON_Y, BUTTON_W, BUTTON_H)
                && (this.chosen() != null || this.leads(stack))) {
            this.lead(stack, this.leads(stack) ? null : this.chosen());
        } else if (this.over(x, y, ZOOM_X, BUTTON_Y, BUTTON_W, BUTTON_H)) {
            this.tell(stack, 1 - ItemMechanistPda.zoom(stack));
        } else {
            return;
        }
        this.mc.getSoundHandler().playSound(PositionedSoundRecord.getMasterRecord(
                SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    /** На клиенте меняем сразу, чтобы экран не ждал ответа сервера. */
    private void lead(ItemStack stack, @Nullable PdaNet.Signal to) {
        ItemMechanistPda.setGoal(stack, to == null ? null
                : new ItemMechanistPda.Goal(to.origin, to.entrance, to.kind, to.small));
        this.tell(stack, ItemMechanistPda.zoom(stack));
    }

    private void tell(ItemStack stack, int zoom) {
        ItemMechanistPda.Goal goal = ItemMechanistPda.goal(stack);
        ItemMechanistPda.setZoom(stack, zoom);
        PdaNet.NET.sendToServer(new PdaNet.Set(this.hand, zoom, goal == null ? null : goal.origin));
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            this.scroll -= Integer.signum(wheel);
        }
    }

    @Override
    protected void keyTyped(char typed, int key) throws IOException {
        if (key == this.mc.gameSettings.keyBindInventory.getKeyCode()) {
            this.mc.displayGuiScreen(null);
            return;
        }
        super.keyTyped(typed, key);
    }
}
