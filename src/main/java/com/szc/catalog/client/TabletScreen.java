package com.szc.catalog.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.szc.catalog.ModSounds;
import com.szc.catalog.OpenCatalogPacket;
import com.szc.catalog.SzcCatalog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

import java.util.List;
import java.util.Locale;

/**
 * O Tablet SZC.
 * Ligando: som + tela piscando -> logo. Na primeira vez mostra a introdução com as opções.
 * Depois: menu inicial (opções) -> Catálogo de Anomalias.
 */
public class TabletScreen extends Screen {

    private enum View { BOOT, WELCOME, HOME, CATALOG, CLASSES }

    private static final ResourceLocation FRAME = new ResourceLocation(SzcCatalog.MODID, "textures/gui/tablet_frame.png");
    private static final ResourceLocation LOGO = new ResourceLocation(SzcCatalog.MODID, "textures/gui/logo.png");

    // tamanho da imagem da moldura e posição da tela (preta) dentro dela
    private static final int FRAME_W = 512, FRAME_H = 384;
    private static final int SX = 80, SY = 88, SW = 352, SH = 248;

    private static final float BOOT_END = 74F;     // ticks até terminar a abertura

    private static final int WHITE = 0xFFE6E8EB;
    private static final int GRAY = 0xFF8A8D91;
    private static final int DIM = 0xFF5A5C60;
    private static final int RED = 0xFFD6242A;
    private static final int LINE = 0xFF3A3C40;

    private final List<OpenCatalogPacket.Entry> entries;
    private final boolean firstBoot;

    private View view = View.BOOT;
    private int ticks = 0;
    private int viewTicks = 0;
    private boolean soundPlayed = false;

    private int fx, fy, frameW, frameH;
    private int sl, st, sr, sb;      // retângulo da tela, em coordenadas da GUI

    private int selected = 0;
    private int scroll = 0;
    private int classSel = 0;

    private static final String[] CLS = {"ECO", "SOMBRA", "ABISMO", "SENTINELA", "FIM", "CINZA", "REVELADO", "FARSA"};
    private static final int[] CLS_LEVEL = {1, 3, 5, 2, 5, 0, 1, 0};

    public TabletScreen(List<OpenCatalogPacket.Entry> entries, boolean firstBoot) {
        super(Component.translatable("gui.szcatalog.title"));
        this.entries = entries;
        this.firstBoot = firstBoot;
    }

    // ------------------------------------------------------------------ setup

    @Override
    protected void init() {
        float scale = Math.min((this.width - 16F) / FRAME_W, (this.height - 16F) / FRAME_H);
        frameW = (int) (FRAME_W * scale);
        frameH = (int) (FRAME_H * scale);
        fx = (this.width - frameW) / 2;
        fy = (this.height - frameH) / 2;
        sl = fx + (int) (SX * scale);
        st = fy + (int) (SY * scale);
        sr = sl + (int) (SW * scale);
        sb = st + (int) (SH * scale);
        if (!soundPlayed) {
            soundPlayed = true;
            play(ModSounds.TABLET_ON.get());
        }
    }

    private void play(SoundEvent sound) {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(sound, 1.0F));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;   // o ESC é tratado em keyPressed
    }

    @Override
    public void onClose() {
        play(ModSounds.TABLET_OFF.get());
        super.onClose();
    }

    @Override
    public void tick() {
        ticks++;
        viewTicks++;
        if (view == View.BOOT && ticks >= BOOT_END) {
            setView(firstBoot ? View.WELCOME : View.HOME);
        }
    }

    private void setView(View v) {
        view = v;
        viewTicks = 0;
    }

    private static int argb(int a, int r, int g, int b) {
        return (Mth.clamp(a, 0, 255) << 24) | (r << 16) | (g << 8) | b;
    }

    // ------------------------------------------------------------------ render

    @Override
    public void render(PoseStack ps, int mouseX, int mouseY, float pt) {
        this.renderBackground(ps);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        RenderSystem.setShaderTexture(0, FRAME);
        blit(ps, fx, fy, frameW, frameH, 0F, 0F, FRAME_W, FRAME_H, FRAME_W, FRAME_H);

        // tudo da tela fica recortado dentro da área preta
        double gs = this.minecraft.getWindow().getGuiScale();
        int winH = this.minecraft.getWindow().getHeight();
        RenderSystem.enableScissor((int) (sl * gs), (int) (winH - sb * gs), (int) ((sr - sl) * gs), (int) ((sb - st) * gs));

        float t = ticks + pt;
        switch (view) {
            case BOOT -> renderBoot(ps, t);
            case WELCOME -> renderWelcome(ps, t);
            case HOME -> renderHome(ps, mouseX, mouseY);
            case CATALOG -> renderCatalog(ps);
            case CLASSES -> renderClasses(ps);
        }

        RenderSystem.disableScissor();
        super.render(ps, mouseX, mouseY, pt);
    }

    /** Liga: linha de luz abrindo, tela piscando, logo aparecendo. */
    private void renderBoot(PoseStack ps, float t) {
        int w = sr - sl, h = sb - st, cx = (sl + sr) / 2, cy = (st + sb) / 2;
        fill(ps, sl, st, sr, sb, 0xFF060608);

        if (t < 8F) {
            float open = Mth.clamp(t / 8F, 0F, 1F);
            int half = Math.max(1, (int) (open * h / 2F));
            fill(ps, sl, cy - half, sr, cy + half, argb((int) (255 * (1F - open * 0.6F)), 225, 230, 240));
        } else if (t < 30F) {
            float f = (float) (0.5D + 0.5D * Math.sin(t * 2.9D) * Math.sin(t * 7.7D + 1.3D));
            int a = (int) (Mth.clamp(f, 0F, 1F) * (t < 22F ? 150 : 60));
            fill(ps, sl, st, sr, sb, argb(a, 210, 215, 225));
            for (int i = 0; i < 4; i++) {
                int by = st + (int) ((t * 9F + i * 37F) % h);
                fill(ps, sl, by, sr, Math.min(sb, by + 2), argb(90, 255, 255, 255));
            }
        }

        // logo
        float la = Mth.clamp((t - 24F) / 12F, 0F, 1F) * (1F - Mth.clamp((t - (BOOT_END - 8F)) / 8F, 0F, 1F));
        if (la > 0F) {
            int size = (int) (h * 0.66F);
            int lx = cx - size / 2, ly = cy - size / 2 - 6;
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderTexture(0, LOGO);
            if (t < 34F) {   // falha de imagem logo que o logo aparece
                RenderSystem.setShaderColor(1F, 0.25F, 0.25F, la * 0.5F);
                blit(ps, lx + 2, ly, size, size, 0F, 0F, 256, 256, 256, 256);
            }
            RenderSystem.setShaderColor(1F, 1F, 1F, la);
            blit(ps, lx, ly, size, size, 0F, 0F, 256, 256, 256, 256);
            RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        }

        // barra de inicialização
        if (t >= 24F) {
            int bw = (int) (w * 0.5F), bx = cx - bw / 2, by = sb - 14;
            fill(ps, bx - 1, by - 1, bx + bw + 1, by + 5, 0xFF8A8D91);
            fill(ps, bx, by, bx + bw, by + 4, 0xFF060608);
            fill(ps, bx, by, bx + (int) (bw * Mth.clamp((t - 24F) / (BOOT_END - 24F), 0F, 1F)), by + 4, 0xFFE6E8EB);
            drawCenteredString(ps, this.font, "INICIALIZANDO...", cx, by - 12, GRAY);
        }
    }

    /** Primeira vez: introdução digitando, listando as opções. */
    private void renderWelcome(PoseStack ps, float t) {
        fill(ps, sl, st, sr, sb, 0xFF060608);
        String name = this.minecraft.player != null ? this.minecraft.player.getName().getString() : "AGENTE";
        String[] lines = {
                "SZC // REGISTRO DE AGENTE",
                "BEM-VINDO, " + name.toUpperCase(Locale.ROOT) + ".",
                "",
                "AGENTE ....... " + name.toUpperCase(Locale.ROOT),
                "ACESSO ....... NÍVEL 1 // CONCEDIDO",
                "TERMINAL ..... TABLET SZC-000",
                "",
                "OPÇÕES DISPONÍVEIS:",
                "  [1] CATÁLOGO DE ANOMALIAS",
                "  [2] CLASSES DE RISCO",
                "  [3] ENCERRAR SESSÃO"
        };
        int chars = (int) ((viewTicks + (t - ticks)) * 2.2F);
        int y = st + 12;
        boolean done = true;
        for (String line : lines) {
            if (chars <= 0) { done = false; break; }
            String shown = line.length() <= chars ? line : line.substring(0, chars);
            this.font.draw(ps, shown, sl + 12, y, (line.startsWith("SZC") || line.startsWith("BEM")) ? WHITE : (line.startsWith("  [") ? WHITE : GRAY));
            if (line.length() > chars) { done = false; break; }
            chars -= line.length() + 2;
            y += 11;
        }
        fill(ps, sl + 8, st + 22, sr - 8, st + 23, LINE);
        if (done && ((int) (t / 10F)) % 2 == 0) {
            drawCenteredString(ps, this.font, "[ CLIQUE PARA CONTINUAR ]", (sl + sr) / 2, sb - 16, WHITE);
        }
    }

    /** Menu inicial com as opções. */
    private void renderHome(PoseStack ps, int mx, int my) {
        fill(ps, sl, st, sr, sb, 0xFF060608);
        int cx = (sl + sr) / 2;
        drawCenteredString(ps, this.font, "SZC // TERMINAL", cx, st + 8, WHITE);
        fill(ps, sl + 8, st + 20, sr - 8, st + 21, LINE);
        String[] opts = {"[1] CATÁLOGO DE ANOMALIAS", "[2] CLASSES DE RISCO", "[3] ENCERRAR SESSÃO"};
        for (int i = 0; i < opts.length; i++) {
            int x0 = sl + 24, x1 = sr - 24, y0 = st + 36 + i * 26, y1 = y0 + 20;
            boolean hover = mx >= x0 && mx < x1 && my >= y0 && my < y1;
            fill(ps, x0, y0, x1, y1, hover ? 0xFF2A2C30 : 0xFF0E0E10);
            fill(ps, x0, y0, x1, y0 + 1, LINE); fill(ps, x0, y1 - 1, x1, y1, LINE);
            fill(ps, x0, y0, x0 + 1, y1, LINE); fill(ps, x1 - 1, y0, x1, y1, LINE);
            if (hover) fill(ps, x0, y0, x0 + 3, y1, RED);
            this.font.draw(ps, opts[i], x0 + 10, y0 + 6, hover ? 0xFFFFFFFF : WHITE);
        }
        this.font.draw(ps, "ESC SAIR", sl + 8, sb - 12, DIM);
        long done = entries.stream().filter(e -> e.stage() >= 2).count();
        String info = "ANOMALIAS CATALOGADAS: " + done + "/" + entries.size();
        this.font.draw(ps, info, sr - 8 - this.font.width(info), sb - 12, GRAY);
    }

    private void drawBackButton(PoseStack ps) {
        int x0 = sl + 8, y0 = sb - 16, x1 = sl + 68, y1 = sb - 4;
        fill(ps, x0, y0, x1, y1, 0xFF0E0E10);
        fill(ps, x0, y0, x1, y0 + 1, LINE);
        fill(ps, x0, y1 - 1, x1, y1, LINE);
        fill(ps, x0, y0, x0 + 1, y1, LINE);
        fill(ps, x1 - 1, y0, x1, y1, LINE);
        this.font.draw(ps, "< VOLTAR", x0 + 6, y0 + 2, GRAY);
    }

    // ------------------------------------------------------------------ classes de risco

    private void drawClassIcon(PoseStack ps, String name, int x, int y, int size) {
        ResourceLocation icon = new ResourceLocation(SzcCatalog.MODID, "textures/gui/class/" + name.toLowerCase(Locale.ROOT) + ".png");
        RenderSystem.enableBlend();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        RenderSystem.setShaderTexture(0, icon);
        blit(ps, x, y, size, size, 0F, 0F, 128, 128, 128, 128);
    }

    private void renderClasses(PoseStack ps) {
        fill(ps, sl, st, sr, sb, 0xFF060608);
        drawCenteredString(ps, this.font, "CLASSES DE RISCO", (sl + sr) / 2, st + 6, WHITE);
        fill(ps, sl + 8, st + 20, sr - 8, st + 21, LINE);
        for (int i = 0; i < CLS.length; i++) {
            int ix = sl + 10 + i * 24, iy = st + 26;
            if (i == classSel) {
                fill(ps, ix - 2, iy - 2, ix + 22, iy + 22, 0xFF2A2C30);
                fill(ps, ix - 2, iy + 21, ix + 22, iy + 22, RED);
            }
            drawClassIcon(ps, CLS[i], ix, iy, 20);
        }
        String key = CLS[classSel];
        int dx = sl + 64;
        fill(ps, sl + 8, st + 52, sr - 8, st + 53, LINE);
        drawClassIcon(ps, key, sl + 10, st + 58, 44);
        this.font.draw(ps, key, dx, st + 58, classColor(key));
        this.font.draw(ps, "AGRESSIVIDADE", dx, st + 70, 0xFF6A6D71);
        for (int i = 0; i < 5; i++) {
            int bx = dx + i * 10;
            fill(ps, bx, st + 81, bx + 8, st + 85, i < CLS_LEVEL[classSel] ? classColor(key) : 0xFF1E1F22);
        }
        int y = st + 92;
        Component desc = Component.translatable("class.szcatalog." + key.toLowerCase(Locale.ROOT) + ".desc");
        for (FormattedCharSequence line : this.font.split(desc, sr - 10 - dx)) {
            if (y > sb - 22) break;
            this.font.draw(ps, line, dx, y, 0xFFD8DADC);
            y += 10;
        }
        y += 6;
        if (y < sb - 40) {
            fill(ps, sl + 8, y - 4, sr - 8, y - 3, LINE);
            this.font.draw(ps, "ANOMALIAS DESTA CLASSE", sl + 10, y, 0xFF6A6D71);
            y += 12;
            boolean any = false;
            for (OpenCatalogPacket.Entry e : entries) {
                if (!e.classification().equalsIgnoreCase(key)) continue;
                if (y > sb - 22) break;
                any = true;
                boolean known = e.stage() >= 2;
                fill(ps, sl + 10, y + 1, sl + 12, y + 8, known ? classColor(key) : DIM);
                Component nm = known ? Component.translatable(nameKey(e.entity())) : Component.literal("???");
                this.font.draw(ps, nm, sl + 18, y, known ? WHITE : DIM);
                if (known) {
                    String tag = "CATALOGADO";
                    this.font.draw(ps, tag, sr - 10 - this.font.width(tag), y, GRAY);
                }
                y += 12;
            }
            if (!any) {
                this.font.draw(ps, "NENHUM REGISTRO", sl + 18, y, DIM);
            }
        }
        drawBackButton(ps);
    }

    // ------------------------------------------------------------------ catálogo

    private static String nameKey(ResourceLocation id) {
        return "anomaly.szcatalog." + id.getNamespace() + "." + id.getPath() + ".name";
    }

    private static String descKey(ResourceLocation id) {
        return "anomaly.szcatalog." + id.getNamespace() + "." + id.getPath() + ".desc";
    }

    private static int classColor(String cls) {
        switch (cls.toUpperCase(Locale.ROOT)) {
            case "ZAYIN": return 0xFF57C7A8;
            case "TETH": return 0xFF4F8FE8;
            case "HE": return 0xFFE8D14F;
            case "WAW": return 0xFFB06AE8;
            case "ALEPH": return 0xFFE8483C;
            case "ECO": return 0xFF3CA019;
            case "SOMBRA": return 0xFFD4D41E;
            case "ABISMO": return 0xFFC30F0F;
            case "CINZA": return 0xFF198273;
            case "SENTINELA": return 0xFF2D32F0;
            case "FIM": return 0xFFFFFFFF;
            case "REVELADO": return 0xFFBE28AF;
            case "FARSA": return 0xFF7323B9;
            default: return 0xFFFFFFFF;
        }
    }

    private static final int ROW_H = 12;

    private int listX() { return sl + 8; }
    private int listW() { return (int) ((sr - sl) * 0.38F); }
    private int listTop() { return st + 26; }
    private int visibleRows() { return Math.max(1, (sb - st - 26 - 16) / ROW_H); }

    private void renderCatalog(PoseStack ps) {
        fill(ps, sl, st, sr, sb, 0xFF060608);
        drawCenteredString(ps, this.font, "CATÁLOGO DE ANOMALIAS", (sl + sr) / 2, st + 6, WHITE);
        long done = entries.stream().filter(e -> e.stage() >= 2).count();
        String counter = done + "/" + entries.size();
        this.font.draw(ps, counter, sr - 8 - this.font.width(counter), st + 6, GRAY);
        fill(ps, sl + 8, st + 18, sr - 8, st + 19, LINE);
        drawBackButton(ps);

        // lista
        int x = listX(), w = listW();
        for (int i = 0; i < visibleRows(); i++) {
            int idx = scroll + i;
            if (idx >= entries.size()) break;
            OpenCatalogPacket.Entry e = entries.get(idx);
            int y = listTop() + i * ROW_H;
            if (idx == selected) {
                fill(ps, x, y, x + w, y + ROW_H - 1, 0xFF2A2C30);
                fill(ps, x, y, x + 2, y + ROW_H - 1, RED);
            }
            Component label = e.stage() >= 2 ? Component.translatable(nameKey(e.entity()))
                    : Component.translatable(e.stage() == 1 ? "gui.szcatalog.unknown" : "gui.szcatalog.not_registered");
            int color = e.stage() >= 2 ? 0xFFFFFFFF : (e.stage() == 1 ? 0xFFB5B8BC : DIM);
            this.font.draw(ps, String.format("%03d", idx + 1), x + 5, y + 2, 0xFF6A6D71);
            this.font.draw(ps, this.font.plainSubstrByWidth(label.getString(), w - 30), x + 26, y + 2, color);
        }

        // detalhe
        if (entries.isEmpty()) {
            this.font.draw(ps, Component.translatable("gui.szcatalog.empty"), x + w + 12, listTop(), GRAY);
            return;
        }
        OpenCatalogPacket.Entry e = entries.get(Mth.clamp(selected, 0, entries.size() - 1));
        int dx = x + w + 10, right = sr - 8, y = listTop();
        int photo = Math.min(72, (int) ((sr - sl) * 0.22F));
        int photoX = right - photo;
        fill(ps, dx - 5, listTop() - 2, dx - 4, sb - 18, LINE);

        fill(ps, photoX - 1, y - 1, photoX + photo + 1, y + photo + 1, 0xFF96999C);
        fill(ps, photoX, y, photoX + photo, y + photo, 0xFF050506);
        if (e.stage() >= 2) {
            ResourceLocation tex = new ResourceLocation(SzcCatalog.MODID,
                    "textures/anomalies/" + e.entity().getNamespace() + "/" + e.entity().getPath() + ".png");
            if (Minecraft.getInstance().getResourceManager().getResource(tex).isPresent()) {
                RenderSystem.setShader(GameRenderer::getPositionTexShader);
                RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
                RenderSystem.setShaderTexture(0, tex);
                blit(ps, photoX, y, photo, photo, 0F, 0F, 128, 128, 128, 128);
            } else {
                drawCenteredString(ps, this.font, "[SEM FOTO]", photoX + photo / 2, y + photo / 2 - 4, DIM);
            }
        } else {
            drawCenteredString(ps, this.font, "?", photoX + photo / 2, y + photo / 2 - 4, LINE);
        }

        Component name = e.stage() >= 2 ? Component.translatable(nameKey(e.entity()))
                : Component.translatable(e.stage() == 1 ? "gui.szcatalog.unknown" : "gui.szcatalog.not_registered");
        this.font.draw(ps, name, dx, y, 0xFFFFFFFF);
        y += 11;
        this.font.draw(ps, Component.translatable(e.stage() >= 2 ? "gui.szcatalog.stage2"
                : (e.stage() == 1 ? "gui.szcatalog.stage1" : "gui.szcatalog.stage0")), dx, y, GRAY);
        y += 13;
        if (e.stage() >= 1) {
            this.font.draw(ps, Component.translatable("gui.szcatalog.class"), dx, y, 0xFF6A6D71);
            y += 10;
            if (e.classification().isEmpty()) {
                this.font.draw(ps, Component.translatable("gui.szcatalog.restricted"), dx, y, GRAY);
            } else {
                String cls = e.classification().toLowerCase(Locale.ROOT);
                ResourceLocation icon = new ResourceLocation(SzcCatalog.MODID, "textures/gui/class/" + cls + ".png");
                int tx = dx;
                if (Minecraft.getInstance().getResourceManager().getResource(icon).isPresent()) {
                    RenderSystem.enableBlend();
                    RenderSystem.setShader(GameRenderer::getPositionTexShader);
                    RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
                    RenderSystem.setShaderTexture(0, icon);
                    blit(ps, dx, y - 4, 20, 20, 0F, 0F, 128, 128, 128, 128);
                    tx = dx + 24;
                }
                this.font.draw(ps, e.classification(), tx, y + 2, classColor(e.classification()));
            }
        }

        int descY = listTop() + photo + 8;
        fill(ps, dx, descY - 4, right, descY - 3, LINE);
        Component desc = e.stage() >= 1 ? Component.translatable(descKey(e.entity()))
                : Component.translatable("gui.szcatalog.no_data");
        for (FormattedCharSequence line : this.font.split(desc, right - dx)) {
            if (descY > sb - 22) break;
            this.font.draw(ps, line, dx, descY, e.stage() >= 1 ? 0xFFD8DADC : DIM);
            descY += 10;
        }
    }

    // ------------------------------------------------------------------ entrada

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256) {                       // ESC
            if (view == View.CATALOG || view == View.CLASSES) {
                play(ModSounds.TABLET_CLICK.get());
                setView(View.HOME);
            } else {
                this.onClose();
            }
            return true;
        }
        if (view == View.HOME || view == View.WELCOME) {
            if (keyCode == 49 || keyCode == 321) {  // 1
                play(ModSounds.TABLET_CLICK.get());
                setView(View.CATALOG);
                return true;
            }
            if (keyCode == 50 || keyCode == 322) {  // 2
                play(ModSounds.TABLET_CLICK.get());
                setView(View.CLASSES);
                return true;
            }
            if (keyCode == 51 || keyCode == 323) {  // 3
                this.onClose();
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (view == View.WELCOME) {
            play(ModSounds.TABLET_CLICK.get());
            setView(View.HOME);
            return true;
        }
        if (view == View.HOME) {
            for (int i = 0; i < 3; i++) {
                int x0 = sl + 24, x1 = sr - 24, y0 = st + 36 + i * 26, y1 = y0 + 20;
                if (mx >= x0 && mx < x1 && my >= y0 && my < y1) {
                    if (i == 0) { play(ModSounds.TABLET_CLICK.get()); setView(View.CATALOG); }
                    else if (i == 1) { play(ModSounds.TABLET_CLICK.get()); setView(View.CLASSES); }
                    else this.onClose();
                    return true;
                }
            }
        }
        if ((view == View.CLASSES || view == View.CATALOG)
                && mx >= sl + 8 && mx < sl + 68 && my >= sb - 16 && my < sb - 4) {
            play(ModSounds.TABLET_CLICK.get());
            setView(View.HOME);
            return true;
        }
        if (view == View.CLASSES) {
            for (int i = 0; i < CLS.length; i++) {
                int ix = sl + 10 + i * 24, iy = st + 26;
                if (mx >= ix && mx < ix + 20 && my >= iy && my < iy + 20) {
                    classSel = i;
                    play(ModSounds.TABLET_CLICK.get());
                    return true;
                }
            }
        }
        if (view == View.CATALOG) {
            int x = listX();
            if (mx >= x && mx < x + listW() && my >= listTop() && my < listTop() + visibleRows() * ROW_H) {
                int idx = scroll + (int) ((my - listTop()) / ROW_H);
                if (idx >= 0 && idx < entries.size()) {
                    selected = idx;
                    play(ModSounds.TABLET_CLICK.get());
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        if (view == View.CATALOG) {
            int max = Math.max(0, entries.size() - visibleRows());
            scroll = Mth.clamp(scroll - (int) Math.signum(delta), 0, max);
            return true;
        }
        return super.mouseScrolled(mx, my, delta);
    }
}
