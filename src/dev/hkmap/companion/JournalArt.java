package dev.hkmap.companion;

import android.content.Context;
import android.graphics.Canvas;
import android.view.View;

/** Scales the same vector illustration for a compact row and its expanded notes. */
final class JournalArt extends View {
    private final String page;
    private final String name;

    JournalArt(Context context, String page, String name) {
        super(context);
        this.page = page;
        this.name = name;
    }

    @Override protected void onDraw(Canvas canvas) {
        canvas.save();
        canvas.scale(getWidth() / 64f, getHeight() / 64f);
        switch (page) {
            case "Wildlife" -> CreatureInk.draw(canvas, name);
            case "Charms" -> CharmInk.draw(canvas, name);
            case "NPCs" -> new ResidentInk().draw(canvas, name);
            case "Bosses" -> BossInk.draw(canvas, name);
            case "Abilities", "Inventory" -> new ItemInk(canvas).draw(name);
        }
        canvas.restore();
    }
}
