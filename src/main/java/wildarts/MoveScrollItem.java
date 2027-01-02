package wildarts;

import wildarts.move.Matchup;
import wildarts.move.Combo;
import wildarts.move.Move;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Teaches one move when used. More scrolls of a move the player knows level it up. */
public class MoveScrollItem extends Item {
	private final Move move;

	public MoveScrollItem(Move move, Properties properties) {
		super(properties);
		this.move = move;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player user, InteractionHand hand) {
		ItemStack scroll = user.getItemInHand(hand);
		if (!(user instanceof ServerPlayer player)) {
			return InteractionResultHolder.success(scroll);
		}
		if (!move.enabled()) {
			player.displayClientMessage(Component.translatable("message.wildarts.turned_off", move.displayName()), true);
			return InteractionResultHolder.fail(scroll);
		}
		PlayerMoves moves = PlayerData.moves(player);
		int before = moves.level(move.id());
		if (before == Move.MAX_LEVEL) {
			player.displayClientMessage(Component.translatable("message.wildarts.mastered", move.displayName()), true);
			return InteractionResultHolder.fail(scroll);
		}
		PlayerMoves updated = before == 0 ? moves.learn(move.id()) : moves.addScroll(move.id());
		player.setAttached(PlayerData.MOVES, updated);
		scroll.consume(1, player);
		if (before > 0) {
			levelUp(level, player, updated, before);
			return InteractionResultHolder.consume(scroll);
		}
		// With four moves already equipped, the player has to make room for the new one.
		player.displayClientMessage(updated.slots().contains(move.id())
			? Component.translatable("message.wildarts.learned", move.displayName())
			: Component.translatable("message.wildarts.learned_no_room", move.displayName(),
				Component.keybind("key.wildarts.menu")), true);
		// Learning the second half of a combo is the best moment to explain it.
		for (Combo combo : Combo.ALL) {
			if (combo.uses(move) && combo.enabled() && updated.knows(combo.first().id()) && updated.knows(combo.second().id())) {
				player.sendSystemMessage(Component.translatable("message.wildarts.new_combo",
					combo.displayName().copy().withColor(combo.color()), combo.description()));
			}
		}
		playSound(level, player, true);
		return InteractionResultHolder.consume(scroll);
	}

	private void levelUp(Level level, ServerPlayer player, PlayerMoves updated, int before) {
		int now = updated.level(move.id());
		if (now > before) {
			player.displayClientMessage(Component.translatable("message.wildarts.leveled_up",
				move.displayName(), Move.stars(now), move.bonus(now)), true);
		} else {
			player.displayClientMessage(Component.translatable("message.wildarts.progress",
				move.displayName(), updated.progress(move.id()), ServerSettings.toLevelUp(now)), true);
		}
		playSound(level, player, now > before);
	}

	/** Paper unrolling, with a quiet cheer for a new move or star. */
	private static void playSound(Level level, ServerPlayer player, boolean celebrate) {
		MoveSound.SCROLL_OPEN.play(level, player.position());
		if (celebrate) {
			level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.35F, 1.3F);
		}
	}

	public Move move() {
		return move;
	}

	@Override
	public void appendHoverText(
		ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(move.description().copy().withStyle(ChatFormatting.GRAY));
		if (!move.enabled()) {
			lines.add(Component.translatable("screen.wildarts.turned_off").withStyle(ChatFormatting.RED));
		}
		if (move.chance() > 0) {
			lines.add(move.chanceText().copy().withColor(0xFFE066));
		}
		if (move.hurts()) {
			lines.add(Component.translatable("tooltip.wildarts.strong", move.goodAgainst()).withColor(Matchup.STRONG.color()));
			lines.add(Component.translatable("tooltip.wildarts.resisted", move.badAgainst()).withColor(Matchup.RESISTED.color()));
		}
		for (Combo combo : Combo.ALL) {
			if (combo.uses(move) && combo.enabled()) {
				lines.add(Component.translatable("tooltip.wildarts.combo", combo.first().displayName(),
					combo.second().displayName(), combo.displayName()).withColor(combo.color()));
			}
		}
		lines.add(Component.translatable("tooltip.wildarts.cooldown", Move.number(move.cooldownTicks(1) / 20F))
			.withStyle(ChatFormatting.DARK_GRAY));
	}
}
