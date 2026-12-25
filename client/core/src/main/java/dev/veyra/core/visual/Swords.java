// SPDX-License-Identifier: GPL-3.0-only
package dev.veyra.core.visual;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.veyra.core.VeyraClient;
import dev.veyra.core.modules.Category;
import dev.veyra.core.modules.Module;
import dev.veyra.core.modules.Modules;
import dev.veyra.core.option.Choice;
import dev.veyra.core.option.Tint;
import dev.veyra.core.option.Toggle;
import dev.veyra.core.ui.Canvas;
import dev.veyra.core.ui.Icon;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** Other shapes for the swords. They reach as far and hit as hard as they did. */
public final class Swords extends Module {
    private static final List<Identifier> MODELS = List.of(
            VeyraClient.id("katana"),
            VeyraClient.id("claymore"),
            VeyraClient.id("saber"),
            VeyraClient.id("scythe"),
            VeyraClient.id("crystal"));

    private final Choice shape = has(new Choice("sword", "katana", "claymore", "saber", "scythe", "crystal"));
    private final Tint tint = has(new Tint(1));
    private final Toggle everybody = has(new Toggle("everybody", false));
    private @Nullable ItemStack sample;

    public Swords() {
        super("swords", Icon.SWORDS, Category.HANDS);
    }

    /** The model of an item: VEYRA's own one for a sword. */
    public @Nullable Identifier model(@Nullable Identifier usual, ItemStack item, @Nullable ItemOwner owner) {
        if (!on() || !item.is(ItemTags.SWORDS)) {
            return usual;
        }
        LivingEntity who = owner == null ? null : owner.asLivingEntity();
        boolean own = who == null || who == Minecraft.getInstance().player;
        return own || everybody.on() ? MODELS.get(shape.index()) : usual;
    }

    @Override
    public void preview(Canvas canvas, int x, int y, int width, int height) {
        if (sample == null) {
            sample = new ItemStack(Items.IRON_SWORD);
        }
        // The game looks for the model of what it draws in there.
        sample.set(DataComponents.ITEM_MODEL, MODELS.get(shape.index()));
        canvas.item(sample, x + width / 2, y + height / 2, Math.round(height * 0.86F));
    }

    /** The colours that the player has chosen, for the parts of the models that take them. */
    public record Own(float place) implements ItemTintSource {
        public static final MapCodec<Own> CODEC = RecordCodecBuilder.mapCodec(all ->
                all.group(Codec.FLOAT.fieldOf("place").forGetter(Own::place)).apply(all, Own::new));

        @Override
        public int calculate(ItemStack item, @Nullable ClientLevel level, @Nullable LivingEntity owner) {
            return Modules.SWORDS.tint.at(place);
        }

        @Override
        public MapCodec<Own> type() {
            return CODEC;
        }
    }
}
