package com.frieren.magic.command;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.event.ManaServerEvents;
import com.frieren.magic.mana.ManaData;
import com.frieren.magic.mana.MagicPractice;
import com.frieren.magic.mana.SpellCasting;
import com.frieren.magic.mana.WizardProfileData.MageRank;
import com.frieren.magic.mana.WizardProfileData.Race;
import com.frieren.magic.network.ModNetworking;
import com.frieren.magic.network.OpenRaceSelectionPacket;
import com.frieren.magic.registry.ModAttachments;
import com.frieren.magic.registry.ModSpells;
import com.frieren.magic.registry.ModEntities;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Arrays;

/**
 * Testing and administration commands under {@code /frieren}.
 */
@EventBusSubscriber(modid = FrierenMagic.MOD_ID)
public class FrierenCommands {

    private static final SuggestionProvider<CommandSourceStack> RACE_SUGGESTIONS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(
                    Arrays.stream(Race.values()).map(r -> r.name().toLowerCase()), builder);

    private static final SuggestionProvider<CommandSourceStack> RANK_SUGGESTIONS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(
                    Arrays.stream(MageRank.values()).map(r -> r.name().toLowerCase()), builder);

    private static final SuggestionProvider<CommandSourceStack> SPELL_SUGGESTIONS =
            (ctx, builder) -> SharedSuggestionProvider.suggest(
                    ModSpells.getAllSpells().keySet(), builder);

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("frieren")

                .then(Commands.literal("practice")
                        .then(Commands.literal("start").executes(ctx ->
                                MagicPractice.setActive(ctx.getSource().getPlayerOrException(), true)))
                        .then(Commands.literal("stop").executes(ctx ->
                                MagicPractice.setActive(ctx.getSource().getPlayerOrException(), false)))
                        .then(Commands.literal("stats").executes(ctx ->
                                MagicPractice.show(ctx.getSource().getPlayerOrException())))
                        .then(Commands.literal("target").requires(src -> src.hasPermission(2))
                                .executes(ctx -> spawnPracticeTarget(ctx.getSource().getPlayerOrException()))))

                // /frieren race <human|elf|dwarf|demon>
                .then(Commands.literal("race").requires(src -> src.hasPermission(2))
                        .then(Commands.argument("race", StringArgumentType.word())
                                .suggests(RACE_SUGGESTIONS)
                                .executes(ctx -> setRace(ctx.getSource(), StringArgumentType.getString(ctx, "race")))))

                // /frieren rank <apprentice|third_class|second_class|first_class|great_mage>
                .then(Commands.literal("rank").requires(src -> src.hasPermission(2))
                        .then(Commands.argument("rank", StringArgumentType.word())
                                .suggests(RANK_SUGGESTIONS)
                                .executes(ctx -> setRank(ctx.getSource(), StringArgumentType.getString(ctx, "rank")))))

                // /frieren spell <unlockall|reset|unlock <id>>
                .then(Commands.literal("spell").requires(src -> src.hasPermission(2))
                        .then(Commands.literal("unlockall")
                                .executes(ctx -> unlockAllSpells(ctx.getSource())))
                        .then(Commands.literal("reset")
                                .executes(ctx -> resetSpells(ctx.getSource())))
                        .then(Commands.literal("unlock")
                                .then(Commands.argument("spell_id", StringArgumentType.word())
                                        .suggests(SPELL_SUGGESTIONS)
                                        .executes(ctx -> unlockSpell(ctx.getSource(), StringArgumentType.getString(ctx, "spell_id"))))))

                // /frieren zoltraak <single|rapid|large|auto>
                .then(Commands.literal("zoltraak").requires(src -> src.hasPermission(2))
                        .then(Commands.argument("variant", StringArgumentType.word())
                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                        java.util.List.of("single", "rapid", "large", "auto"), builder))
                                .executes(ctx -> setZoltraakVariant(ctx.getSource(), StringArgumentType.getString(ctx, "variant")))))

                // /frieren mana <full|set <amount>>
                .then(Commands.literal("mana").requires(src -> src.hasPermission(2))
                        .then(Commands.literal("full")
                                .executes(ctx -> fillMana(ctx.getSource())))
                        .then(Commands.literal("set")
                                .then(Commands.argument("amount", FloatArgumentType.floatArg(0.0f))
                                        .executes(ctx -> setMana(ctx.getSource(), FloatArgumentType.getFloat(ctx, "amount"))))))

                // /frieren xp add <amount>
                .then(Commands.literal("xp").requires(src -> src.hasPermission(2))
                        .then(Commands.literal("add")
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                                        .executes(ctx -> addXp(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "amount"))))))

                // /frieren race_menu
                .then(Commands.literal("race_menu").requires(src -> src.hasPermission(2))
                        .executes(ctx -> openRaceMenu(ctx.getSource())))
        );
    }

    private static int spawnPracticeTarget(ServerPlayer player) {
        var world = player.serverLevel();
        var dummy = ModEntities.ZOLTRAAK_SINGLE_CASTER.get().create(world);
        if (dummy == null) return 0;
        var pos = player.position().add(player.getLookAngle().multiply(1, 0, 1).normalize().scale(3));
        dummy.moveTo(pos.x, pos.y, pos.z, player.getYRot() + 180, 0);
        if (!world.noCollision(dummy)) {
            player.displayClientMessage(Component.literal("Deja tres bloques libres delante de ti."), false);
            return 0;
        }
        dummy.addTag(MagicPractice.TARGET_TAG);
        dummy.setCustomName(Component.literal("Muñeco de prácticas"));
        dummy.setCustomNameVisible(true);
        return world.addFreshEntity(dummy) ? 1 : 0;
    }

    private static int setZoltraakVariant(CommandSourceStack source, String variant) {
        if (!(source.getEntity() instanceof ServerPlayer player)) return 0;
        String v = variant.toLowerCase();
        if (!v.equals("single") && !v.equals("rapid") && !v.equals("large") && !v.equals("auto")) {
            source.sendFailure(Component.literal("§cVariante inválida. Usa: single, rapid, large o auto"));
            return 0;
        }
        if ("auto".equals(v)) player.getData(ModAttachments.PROFILE).setSpellVariant("zoltraak", 0);
        com.frieren.magic.spell.ZoltraakSpell.setVariantOverride(player.getUUID(), v);
        com.frieren.magic.network.ModNetworking.syncSustainedCast(player, "zoltraak", false);
        source.sendSuccess(() -> Component.literal("§bVariante de Zoltraak cambiada a: §f" + v.toUpperCase()), false);
        return 1;
    }

    private static int setRace(CommandSourceStack source, String raceInput) {
        ServerPlayer player = source.getPlayer();
        if (player == null) return 0;

        Race race;
        try {
            race = Race.valueOf(raceInput.toUpperCase());
        } catch (IllegalArgumentException e) {
            source.sendFailure(Component.literal("§cRaza inválida. Usa: human, elf, dwarf o demon."));
            return 0;
        }

        var profile = player.getData(ModAttachments.PROFILE);
        profile.setRace(race);
        profile.setHasChosenRace(true);

        ManaData mana = player.getData(ModAttachments.MANA);
        mana.setMaxMana(profile.calculateMaxMana());
        mana.addMana(mana.getMaxMana());

        ManaServerEvents.applyRaceAttributes(player, profile);
        ModNetworking.syncManaToPlayer(player);
        ModNetworking.syncProfileToPlayer(player);

        source.sendSuccess(() -> Component.literal("§aRaza cambiada a §e" + race.getDisplayName() + "§a."), true);
        return 1;
    }

    private static int setRank(CommandSourceStack source, String rankInput) {
        ServerPlayer player = source.getPlayer();
        if (player == null) return 0;

        MageRank rank;
        try {
            rank = MageRank.valueOf(rankInput.toUpperCase());
        } catch (IllegalArgumentException e) {
            source.sendFailure(Component.literal("§cRango inválido. Usa: apprentice, third_class, second_class, first_class o great_mage."));
            return 0;
        }

        var profile = player.getData(ModAttachments.PROFILE);
        profile.setTotalMagicXp(rank.getRequiredTotalXp());

        ManaData mana = player.getData(ModAttachments.MANA);
        mana.setMaxMana(profile.calculateMaxMana());
        mana.addMana(mana.getMaxMana());

        ModNetworking.syncManaToPlayer(player);
        ModNetworking.syncProfileToPlayer(player);

        source.sendSuccess(() -> Component.literal("§aRango cambiado a §e" + rank.getTitle() + " §7(" + rank.getMaxSlots() + " ranuras)."), true);
        return 1;
    }

    private static int unlockAllSpells(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player == null) return 0;

        var profile = player.getData(ModAttachments.PROFILE);
        int count = 0;
        for (String id : ModSpells.getAllSpells().keySet()) {
            profile.unlockSpell(id);
            count++;
        }
        ModNetworking.syncProfileToPlayer(player);

        final int total = count;
        source.sendSuccess(() -> Component.literal("§aDesbloqueados todos los hechizos (§e" + total + "§a)."), true);
        return 1;
    }

    private static int resetSpells(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player == null) return 0;

        var profile = player.getData(ModAttachments.PROFILE);
        profile.resetSpellsToDefault();
        ModNetworking.syncProfileToPlayer(player);

        source.sendSuccess(() -> Component.literal("§eHechizos restablecidos al estado inicial (Zoltraak)."), true);
        return 1;
    }

    private static int unlockSpell(CommandSourceStack source, String spellId) {
        ServerPlayer player = source.getPlayer();
        if (player == null) return 0;

        if (ModSpells.getSpell(spellId).isEmpty()) {
            source.sendFailure(Component.literal("§cHechizo desconocido: " + spellId));
            return 0;
        }

        var profile = player.getData(ModAttachments.PROFILE);
        profile.unlockSpell(spellId);
        ModNetworking.syncProfileToPlayer(player);

        source.sendSuccess(() -> Component.literal("§aHechizo desbloqueado: §e" + spellId), true);
        return 1;
    }

    private static int fillMana(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player == null) return 0;

        ManaData mana = player.getData(ModAttachments.MANA);
        mana.addMana(mana.getMaxMana());
        ModNetworking.syncManaToPlayer(player);

        source.sendSuccess(() -> Component.literal("§bManá restaurado al máximo (§f" + (int) mana.getMaxMana() + " MP§b)."), true);
        return 1;
    }

    private static int setMana(CommandSourceStack source, float amount) {
        ServerPlayer player = source.getPlayer();
        if (player == null) return 0;

        ManaData mana = player.getData(ModAttachments.MANA);
        mana.consumeMana(mana.getCurrentMana());
        mana.addMana(amount);
        ModNetworking.syncManaToPlayer(player);

        source.sendSuccess(() -> Component.literal("§bManá ajustado a §f" + (int) mana.getCurrentMana() + " / " + (int) mana.getMaxMana() + " MP§b."), true);
        return 1;
    }

    private static int addXp(CommandSourceStack source, int amount) {
        ServerPlayer player = source.getPlayer();
        if (player == null) return 0;

        var profile = player.getData(ModAttachments.PROFILE);
        profile.addSpellXp(profile.getSelectedSpell(), amount);

        ManaData mana = player.getData(ModAttachments.MANA);
        mana.setMaxMana(profile.calculateMaxMana());

        ModNetworking.syncManaToPlayer(player);
        ModNetworking.syncProfileToPlayer(player);

        source.sendSuccess(() -> Component.literal("§a+" + amount + " XP mágica añadida. Rango actual: §e" + profile.getRank().getTitle()), true);
        return 1;
    }

    private static int openRaceMenu(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player == null) return 0;

        player.getData(ModAttachments.MAGIC_SESSION).racePreviewUntil = SpellCasting.clock(player) + 20 * 60;
        PacketDistributor.sendToPlayer(player, new OpenRaceSelectionPacket());
        return 1;
    }
}
