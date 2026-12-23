package com.ruletas.client;

import com.ruletas.RuletaColors;
import com.ruletas.net.ModNet;
import com.ruletas.net.RequestPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Panel de /ruleta: elegir ruleta (1-6), escribir el mensaje, elegir su color y los comandos que se ejecutan al terminar. */
public class RoulettePanelScreen extends Screen {
    private static final int PW = 340, PH = 280;
    private static int selected = 1;
    private static int colorIdx = 14;                       // amarillo
    private static String lastMsg = "";
    private static final String[] lastCmds = {"", "", ""};

    private final List<Button> wheelButtons = new ArrayList<>();
    private EditBox msgBox;
    private Button quickSac, quickMet;
    private final EditBox[] cmdBoxes = new EditBox[3];
    private int left, top;

    public RoulettePanelScreen() {
        super(Component.literal("Ruletas"));
    }

    @Override
    protected void init() {
        left = (width - PW) / 2;
        top = (height - PH) / 2;
        wheelButtons.clear();

        for (int i = 0; i < 6; i++) {
            final int n = i + 1;
            Button b = Button.builder(Component.literal(String.valueOf(n)), btn -> selected = n)
                    .bounds(left + 20 + i * 50, top + 28, 44, 20).build();
            wheelButtons.add(b);
            addRenderableWidget(b);
        }

        msgBox = new EditBox(font, left + 20, top + 72, PW - 40, 18, Component.literal("Mensaje"));
        msgBox.setMaxLength(100);
        msgBox.setValue(lastMsg);
        addRenderableWidget(msgBox);

        for (int i = 0; i < 3; i++) {
            EditBox e = new EditBox(font, left + 20, top + 150 + i * 22, PW - 40, 18, Component.literal("Comando " + (i + 1)));
            e.setMaxLength(200);
            e.setHint(Component.literal(i == 0 ? "ej: cronometro 60" : i == 1 ? "ej: give @a diamond 1" : "(opcional)"));
            e.setValue(lastCmds[i]);
            cmdBoxes[i] = e;
            addRenderableWidget(e);
        }

        quickSac = Button.builder(Component.literal("+ Evento: Sacrificio"), b -> fillCmd("evento sacrificio {jugador}"))
                .bounds(left + 20, top + 218, 150, 16).build();
        quickMet = Button.builder(Component.literal("+ Evento: Meteoritos"), b -> fillCmd("evento meteoritos"))
                .bounds(left + PW - 170, top + 218, 150, 16).build();
        addRenderableWidget(quickSac);
        addRenderableWidget(quickMet);
        addRenderableWidget(Button.builder(Component.literal("¡GIRAR!"), b -> spin())
                .bounds(left + 20, top + PH - 28, 150, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Cerrar"), b -> onClose())
                .bounds(left + PW - 170, top + PH - 28, 150, 20).build());
        setInitialFocus(msgBox);
    }

    /** Pone el comando en la primera casilla vacía. {jugador} = quien lanza la ruleta; cámbialo por un nombre para elegir a otro. */
    private void fillCmd(String cmd) {
        for (EditBox e : cmdBoxes) {
            if (e.getValue().isBlank()) { e.setValue(cmd); return; }
        }
        cmdBoxes[2].setValue(cmd);
    }

    private void remember() {
        lastMsg = msgBox.getValue();
        for (int i = 0; i < 3; i++) lastCmds[i] = cmdBoxes[i].getValue();
    }

    private void spin() {
        remember();
        List<String> cmds = new ArrayList<>();
        for (EditBox e : cmdBoxes) if (!e.getValue().isBlank()) cmds.add(e.getValue().trim());
        ModNet.sendToServer(new RequestPacket(selected, RuletaColors.RGB[colorIdx], msgBox.getValue(), cmds));
        onClose();
    }

    @Override
    public void onClose() {
        remember();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        for (int i = 0; i < 16; i++) {
            int x = left + 20 + (i % 8) * 38, y = top + 100 + (i / 8) * 20;
            if (mx >= x && mx < x + 34 && my >= y && my < y + 16) { colorIdx = i; return true; }
        }
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if ((key == 257 || key == 335) && msgBox.isFocused()) { spin(); return true; }   // Enter en el mensaje = girar
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void render(GuiGraphics gg, int mx, int my, float pt) {
        renderBackground(gg, mx, my, pt);
        gg.fill(left - 2, top - 2, left + PW + 2, top + PH + 2, 0xFF000000);
        gg.fill(left, top, left + PW, top + PH, 0xEE2B2B2B);
        gg.drawCenteredString(font, "RULETAS", left + PW / 2, top + 10, 0xFFFFAA00);

        gg.drawString(font, "Mensaje (sale en el chat) y color", left + 20, top + 60, 0xFFAAAAAA, false);
        gg.drawString(font, "Comandos al terminar (uno por casilla, sin /). {mensaje} y {jugador} se reemplazan.",
                left + 20, top + 138, 0xFFAAAAAA, false);

        for (int i = 0; i < 16; i++) {                      // casillas de color
            int x = left + 20 + (i % 8) * 38, y = top + 100 + (i / 8) * 20;
            gg.fill(x - 1, y - 1, x + 35, y + 17, i == colorIdx ? 0xFFFFFFFF : 0xFF000000);
            gg.fill(x, y, x + 34, y + 16, 0xFF000000 | RuletaColors.RGB[i]);
        }

        quickSac.visible = selected == 6;                   // los eventos solo existen en la ruleta 6
        quickMet.visible = selected == 6;
        super.render(gg, mx, my, pt);

        Button sel = wheelButtons.get(selected - 1);        // marca la ruleta elegida
        gg.renderOutline(sel.getX() - 1, sel.getY() - 1, sel.getWidth() + 2, sel.getHeight() + 2, 0xFFFFAA00);

        String prev = msgBox.getValue().isEmpty() ? "(vista previa del mensaje)" : msgBox.getValue();
        gg.drawString(font, prev, left + 110, top + 60, 0xFF000000 | RuletaColors.RGB[colorIdx], true);
    }
}
