package dev.leivur.chesttoshulker.gui;

import dev.leivur.chesttoshulker.data.ClientConfig;
import dev.leivur.chesttoshulker.data.Lang;
import dev.leivur.chesttoshulker.net.ProgressPayload;
import dev.leivur.ui.feedback.Toasts;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Builds and shows the pop-up that reports how a run ended (a LeivurUI toast). */
public final class ResultToast {
    private ResultToast() {
    }

    public static void show(Minecraft mc, ProgressPayload p) {
        if (!ClientConfig.get().showToast) return;
        Component title = Lang.t("toast.title");
        Component text = Component.literal(message(p));
        if (p.itemsMoved() == 0 || p.leftover() > 0) Toasts.warn(title, text);
        else Toasts.success(title, text);
    }

    /** Plain text of the toast: what moved, whether it ran out of room, and whether items were mixed. */
    public static String message(ProgressPayload p) {
        StringBuilder sb = new StringBuilder();
        if (p.itemsMoved() == 0) {
            sb.append(Lang.s(p.state() == ProgressPayload.CANCELLED ? "toast.cancelled_none"
                    : p.shulkers() == 0 && p.leftover() == 0 && p.state() == ProgressPayload.NO_SPACE
                    ? "toast.no_shulkers" : "toast.nothing"));
            if (p.leftover() > 0) sb.append('\n').append(Lang.s("toast.no_space", p.leftover()));
            return sb.toString();
        }
        sb.append(Lang.s(p.state() == ProgressPayload.CANCELLED ? "toast.cancelled" : "toast.moved",
                p.itemsMoved(), p.chests(), p.shulkers()));
        if (p.leftover() > 0) sb.append('\n').append(Lang.s("toast.no_space", p.leftover()));
        sb.append('\n').append(Lang.s(p.mixed() ? "toast.mixed" : "toast.not_mixed"));
        return sb.toString();
    }
}
