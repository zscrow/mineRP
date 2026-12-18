package br.minerp.menus.client;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;

/** Opção do jogador: mostrar ou não as peças ciborgue na skin (desligado por padrão, salvo em config/minerpmenus-skin.txt). */
public final class SkinOption {

    private static Boolean on;

    private SkinOption() {
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("minerpmenus-skin.txt");
    }

    public static boolean enabled() {
        if (on == null) {
            try {
                on = Files.exists(file()) && Files.readString(file()).trim().equals("on");
            } catch (Exception e) {
                on = false;
            }
        }
        return on;
    }

    public static boolean toggle() {
        on = !enabled();
        try {
            Files.writeString(file(), on ? "on" : "off");
        } catch (Exception ignored) {
        }
        return on;
    }
}
