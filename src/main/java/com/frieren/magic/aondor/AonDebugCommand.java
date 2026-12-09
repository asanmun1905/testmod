package com.frieren.magic.aondor;

import com.frieren.magic.FrierenMagic;
import com.frieren.magic.registry.ModAttachments;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Comandos /aondor debug, /aondor debugmode <true|false> y /aondor list.
 */
@EventBusSubscriber(modid = FrierenMagic.MOD_ID)
public class AonDebugCommand {

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(
                Commands.literal("aondor")
                        .then(Commands.literal("debugmode")
                                .then(Commands.argument("enabled", BoolArgumentType.bool())
                                        .executes(ctx -> {
                                            boolean enabled = BoolArgumentType.getBool(ctx, "enabled");
                                            AonGameRules.setDebugMode(ctx.getSource().getServer(), enabled);
                                            ctx.getSource().sendSuccess(() -> Component.literal(
                                                    "§6[AonDor] §fModo debug (botón Autocompletar): " + (enabled ? "§aACTIVADO" : "§cDESACTIVADO")), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("debug").executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            var res = AonServerManager.getLastResult(player.getUUID());
                            if (res == null) {
                                ctx.getSource().sendSuccess(() -> Component.literal("§7[AonDor Debug] Aún no has activado ningún Aon."), false);
                                return 1;
                            }
                            String id = res.template() != null ? res.template().id() : "ninguno";
                            String gloss = res.template() != null ? res.template().gloss() : "-";
                            ctx.getSource().sendSuccess(() -> Component.literal(String.format(
                                    "§6[AonDor Debug] §fAon: §e%s §7(%s) | §fEstado: §b%s | §fPuntuación: §a%.2f | §fRotación: §f%.1f° | §fTamaño: §f%.2f b | §fAbismo: %s",
                                    id, gloss, res.status().name(), res.score(), res.rotationDeg(), res.sizeBlocks(),
                                    res.hasChasmLine() ? "§aSÍ" : "§cNO"
                            )), false);
                            return 1;
                        }))
                        .then(Commands.literal("list").executes(ctx -> {
                            AonTemplateRegistry.ensureLoaded();
                            var all = AonTemplateRegistry.getAll();
                            StringBuilder sb = new StringBuilder();
                            for (var t : all) {
                                if (!sb.isEmpty()) sb.append(", ");
                                sb.append(t.id());
                            }
                            ctx.getSource().sendSuccess(() -> Component.literal(
                                    "§6[AonDor] §fPlantillas (" + all.size() + "): §7" + sb), false);
                            return 1;
                        }))
                        .then(Commands.literal("known").executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            AonKnowledgeData kd = player.getData(ModAttachments.AON_KNOWLEDGE);
                            if (kd.isAllUnlocked()) {
                                ctx.getSource().sendSuccess(() -> Component.literal(
                                        "§6[AonDor] §aTienes todos los Aones desbloqueados."), false);
                            } else {
                                ctx.getSource().sendSuccess(() -> Component.literal(
                                        "§6[AonDor] §fAones dominados (" + kd.getLearnedAons().size() + "): §e"
                                                + String.join(", ", kd.getLearnedAons())), false);
                            }
                            return 1;
                        }))
                        .then(Commands.literal("learn")
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .executes(ctx -> {
                                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                                            String id = StringArgumentType.getString(ctx, "id").toLowerCase();
                                            AonKnowledgeData kd = player.getData(ModAttachments.AON_KNOWLEDGE);
                                            if ("all".equals(id)) {
                                                kd.setAllUnlocked(true);
                                                ctx.getSource().sendSuccess(() -> Component.literal(
                                                        "§6[AonDor] §aTodos los Aones desbloqueados."), true);
                                                return 1;
                                            }
                                            AonTemplate tpl = AonTemplateRegistry.get(id);
                                            if (tpl == null) {
                                                ctx.getSource().sendFailure(Component.literal("§c[AonDor] Aon desconocido: " + id));
                                                return 0;
                                            }
                                            kd.learn(tpl.id());
                                            ctx.getSource().sendSuccess(() -> Component.literal(
                                                    "§6[AonDor] §aHas aprendido el Aon §e" + tpl.id() + " §7(" + tpl.gloss() + ")."), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("forget")
                                .then(Commands.argument("id", StringArgumentType.word())
                                        .executes(ctx -> {
                                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                                            String id = StringArgumentType.getString(ctx, "id").toLowerCase();
                                            AonKnowledgeData kd = player.getData(ModAttachments.AON_KNOWLEDGE);
                                            if ("all".equals(id)) {
                                                kd.clearAll();
                                                ctx.getSource().sendSuccess(() -> Component.literal(
                                                        "§6[AonDor] §eRepertorio de Aones reiniciado."), true);
                                                return 1;
                                            }
                                            kd.forget(id);
                                            ctx.getSource().sendSuccess(() -> Component.literal(
                                                    "§6[AonDor] §eOlvidado el Aon §f" + id + "."), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("mastery")
                                .then(Commands.literal("get")
                                        .then(Commands.argument("id", StringArgumentType.word())
                                                .executes(ctx -> {
                                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                                    String id = StringArgumentType.getString(ctx, "id").toLowerCase();
                                                    AonKnowledgeData kd = player.getData(ModAttachments.AON_KNOWLEDGE);
                                                    if ("all".equals(id)) {
                                                        var map = kd.getMasteryLevels();
                                                        ctx.getSource().sendSuccess(() -> Component.literal(
                                                                "§6[AonDor] §fMaestrías activas (" + map.size() + "): §e" + map), false);
                                                    } else {
                                                        int lvl = kd.getMasteryLevel(id);
                                                        ctx.getSource().sendSuccess(() -> Component.literal(
                                                                "§6[AonDor] §fMaestría de §e" + id + "§f: §b" + lvl + "/5 §7(" + kd.getMasteryDraws(id) + " trazos)"), false);
                                                    }
                                                    return 1;
                                                })))
                                .then(Commands.literal("set")
                                        .then(Commands.argument("id", StringArgumentType.word())
                                                .then(Commands.argument("level", IntegerArgumentType.integer(0, 5))
                                                        .executes(ctx -> {
                                                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                                                            String id = StringArgumentType.getString(ctx, "id").toLowerCase();
                                                            int level = IntegerArgumentType.getInteger(ctx, "level");
                                                            AonKnowledgeData kd = player.getData(ModAttachments.AON_KNOWLEDGE);
                                                            if ("all".equals(id)) {
                                                                kd.setAllMastery(level);
                                                                com.frieren.magic.network.ModNetworking.syncAonMastery(player);
                                                                ctx.getSource().sendSuccess(() -> Component.literal(
                                                                        "§6[AonDor] §aMaestría de todos los Aones ajustada a §b" + level + "/5."), true);
                                                                return 1;
                                                            }
                                                            AonTemplate tpl = AonTemplateRegistry.get(id);
                                                            if (tpl == null) {
                                                                ctx.getSource().sendFailure(Component.literal("§c[AonDor] Aon desconocido: " + id));
                                                                return 0;
                                                            }
                                                            kd.setMasteryLevel(tpl.id(), level);
                                                            com.frieren.magic.network.ModNetworking.syncAonMastery(player);
                                                            ctx.getSource().sendSuccess(() -> Component.literal(
                                                                    "§6[AonDor] §aMaestría de §e" + tpl.id() + " §aajustada a §b" + level + "/5."), true);
                                                            return 1;
                                                        })))))
        );
    }
}
