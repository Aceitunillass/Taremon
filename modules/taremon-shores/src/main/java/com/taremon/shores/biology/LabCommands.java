package com.taremon.shores.biology;

import com.mojang.brigadier.arguments.*;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.*;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import java.util.*;

public final class LabCommands {
  private LabCommands() {}

  public static void register(RegisterCommandsEvent event) {
    var root =
        Commands.literal("shorelab")
            .requires(
                s ->
                    s.getEntity() instanceof net.minecraft.server.level.ServerPlayer p
                        && p.isCreative());
    for (String kind :
        List.of(
            "macroalgae",
            "coral",
            "boring_sponge",
            "phytoplankton",
            "zooplankton",
            "detritus",
            "abiotic"))
      root.then(
          Commands.literal("spawn")
              .then(
                  Commands.literal(kind)
                      .executes(
                          c -> {
                            var p = c.getSource().getPlayerOrException();
                            boolean ok =
                                BiologySpawnItem.introduce(
                                    p.serverLevel(), p.blockPosition(), kind);
                            c.getSource()
                                .sendSuccess(
                                    () ->
                                        Component.literal(
                                            ok
                                                ? "Introduced " + kind
                                                : "Needs an aquatic Anchor cell / free substrate support; retry after survey"),
                                    false);
                            return ok ? 1 : 0;
                          })));
    for (var resource : CellResources.Resource.values())
      for (String operation : List.of("set", "add", "remove"))
        root.then(
            Commands.literal(resource.name().toLowerCase(Locale.ROOT))
                .then(
                    Commands.literal(operation)
                        .then(
                            Commands.argument("amount", DoubleArgumentType.doubleArg(0, 1000000))
                                .executes(c -> change(c, resource, operation)))));
    root.then(
        Commands.literal("kill_sessile")
            .then(
                Commands.argument("id", StringArgumentType.word())
                    .executes(
                        c -> {
                          var p = c.getSource().getPlayerOrException();
                          var a = BiologySpawnItem.anchor(p.serverLevel(), p.blockPosition());
                          if (a == null) return 0;
                          boolean ok;
                          try {
                            ok =
                                a.biology.die(
                                    UUID.fromString(StringArgumentType.getString(c, "id")));
                          } catch (IllegalArgumentException ex) {
                            ok = false;
                          }
                          if (ok)
                            com.taremon.shores.ecology.EcosystemData.get(p.serverLevel())
                                .setDirty();
                          final boolean success = ok;
                          c.getSource()
                              .sendSuccess(
                                  () ->
                                      Component.literal(
                                          success
                                              ? "Individual died; mass transferred once"
                                              : "Individual not found in this Anchor"),
                                  false);
                          return ok ? 1 : 0;
                        })));
    event.getDispatcher().register(root);
  }

  private static int change(
      CommandContext<CommandSourceStack> c, CellResources.Resource r, String operation)
      throws CommandSyntaxException {
    var p = c.getSource().getPlayerOrException();
    var a = BiologySpawnItem.anchor(p.serverLevel(), p.blockPosition());
    if (a == null) {
      c.getSource().sendFailure(Component.literal("Stand inside an Anchor cell"));
      return 0;
    }
    long key =
        a.grid(p.level().dimension().location().toString()).cellAt(p.getX(), p.getY(), p.getZ());
    var in = a.spatial(p.serverLevel()).request(key);
    if (in == null || in.dirty || !in.loaded || !in.aquatic) {
      c.getSource()
          .sendFailure(Component.literal("Cell must be loaded and aquatic; retry after survey"));
      return 0;
    }
    double amount = DoubleArgumentType.getDouble(c, "amount");
    var cell = a.biology.cell(key);
    if (operation.equals("set")) cell.set(r, amount);
    else cell.add(r, operation.equals("remove") ? -amount : amount);
    com.taremon.shores.ecology.EcosystemData.get(p.serverLevel()).setDirty();
    c.getSource()
        .sendSuccess(
            () -> Component.literal(r + " = " + cell.amount(r) + " in cell " + key), false);
    return 1;
  }
}
