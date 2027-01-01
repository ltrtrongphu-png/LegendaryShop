package com.example.legendaryshop.scheduler;

import com.example.legendaryshop.LegendaryShop;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.function.Consumer;

public final class FoliaSchedulerBridge {
    private final LegendaryShop plugin;
    private final boolean regionSchedulersAvailable;

    public FoliaSchedulerBridge(LegendaryShop plugin) {
        this.plugin = plugin;
        boolean available;
        try {
            plugin.getServer().getClass().getMethod("getGlobalRegionScheduler");
            available = true;
        } catch (NoSuchMethodException ignored) {
            available = false;
        }
        this.regionSchedulersAvailable = available;
        plugin.getLogger().info("Region scheduler API available: " + available);
    }

    public boolean hasRegionSchedulers() {
        return regionSchedulersAvailable;
    }

    public void runGlobal(Runnable action) {
        if (!regionSchedulersAvailable) {
            if (Bukkit.isPrimaryThread()) action.run();
            else Bukkit.getScheduler().runTask(plugin, action);
            return;
        }
        try {
            Object scheduler = plugin.getServer().getClass().getMethod("getGlobalRegionScheduler")
                    .invoke(plugin.getServer());
            Method run = findRunMethod(scheduler.getClass(), 2);
            Consumer<Object> task = ignored -> action.run();
            run.invoke(scheduler, (Plugin) plugin, task);
        } catch (ReflectiveOperationException exception) {
            plugin.getLogger().severe("Could not submit a global-region task: " + exception.getMessage());
            throw new IllegalStateException("Folia global scheduler invocation failed.", exception);
        }
    }

    public void runForPlayer(Player player, Runnable action, Runnable retired) {
        if (!regionSchedulersAvailable) {
            if (Bukkit.isPrimaryThread()) action.run();
            else Bukkit.getScheduler().runTask(plugin, action);
            return;
        }
        try {
            Object scheduler = player.getClass().getMethod("getScheduler").invoke(player);
            Method run = findRunMethod(scheduler.getClass(), 3);
            Consumer<Object> task = ignored -> action.run();
            run.invoke(scheduler, (Plugin) plugin, task, retired == null ? (Runnable) () -> { } : retired);
        } catch (ReflectiveOperationException exception) {
            plugin.getLogger().severe("Could not submit a player-entity task: " + exception.getMessage());
            if (retired != null) retired.run();
        }
    }

    public void dispatchConsole(Player player, String command, Consumer<Boolean> callback, Runnable retired) {
        Runnable dispatch = () -> {
            boolean accepted;
            try {
                accepted = Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
            } catch (RuntimeException exception) {
                plugin.getLogger().warning("Console integration command failed: " + exception.getMessage());
                accepted = false;
            }
            boolean result = accepted;
            runForPlayer(player, () -> callback.accept(result), retired);
        };
        try {
            runGlobal(dispatch);
        } catch (RuntimeException exception) {
            plugin.getLogger().severe("Could not dispatch an integration command: " + exception.getMessage());
            try {
                runForPlayer(player, () -> callback.accept(false), retired);
            } catch (RuntimeException schedulingException) {
                plugin.getLogger().severe("Could not report integration failure to the player: "
                        + schedulingException.getMessage());
                if (retired != null) retired.run();
            }
        }
    }

    private Method findRunMethod(Class<?> schedulerType, int parameterCount) throws NoSuchMethodException {
        for (Method method : schedulerType.getMethods()) {
            if (!"run".equals(method.getName()) || method.getParameterCount() != parameterCount) continue;
            Class<?>[] parameters = method.getParameterTypes();
            if (!parameters[0].isAssignableFrom(plugin.getClass())) continue;
            if (!Consumer.class.isAssignableFrom(parameters[1])) continue;
            if (parameterCount == 3 && !Runnable.class.isAssignableFrom(parameters[2])) continue;
            return method;
        }
        throw new NoSuchMethodException("No compatible scheduler run method on " + schedulerType.getName());
    }
}
