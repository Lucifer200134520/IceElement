package com.myaddons.icecasts;

import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ProjectKorra;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.IceAbility;
import com.projectkorra.projectkorra.configuration.ConfigManager;
import com.projectkorra.projectkorra.util.DamageHandler;
import com.projectkorra.projectkorra.util.TempBlock;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerToggleSneakEvent;

import java.util.ArrayList;
import java.util.List;

public class Tsukishiro extends IceAbility implements AddonAbility {

    private static Listener listener;
    private long cooldown, revertTime;
    private double range, damage, radius;
    private int height;

    private Location center;
    private List<TempBlock> tempBlocks;
    private long startTime;
    private boolean erupted;

    public Tsukishiro() { super(null); }

    public Tsukishiro(Player player) {
        super(player);
        if (bPlayer == null || !bPlayer.canBend(this) || bPlayer.isOnCooldown(this)) return;

        setFields();
        Block targetBlock = player.getTargetBlockExact((int) range);
        if (targetBlock == null) return;

        this.center = targetBlock.getLocation().add(0.5, 1, 0.5);
        this.tempBlocks = new ArrayList<>();
        this.startTime = System.currentTimeMillis();
        this.erupted = false;

        start();
        bPlayer.addCooldown(this);
    }

    private void setFields() {
        FileConfiguration config = ConfigManager.defaultConfig.get();
        String path = "ExtraAbilities.Lucifer200134520.Tsukishiro.";
        this.cooldown = config.getLong(path + "Cooldown", 7000);
        this.range = config.getDouble(path + "Range", 20.0);
        this.damage = config.getDouble(path + "Damage", 6.0);
        this.radius = config.getDouble(path + "Radius", 3.0);
        this.height = config.getInt(path + "Height", 10);
        this.revertTime = config.getLong(path + "RevertTime", 8000);
    }

    @Override
    public void progress() {
        if (player == null || center.getWorld() == null) { remove(); return; }

        long elapsed = System.currentTimeMillis() - startTime;

        if (!erupted) {
            if (elapsed % 500 < 50) {
                center.getWorld().playSound(center, Sound.ITEM_FLINTANDSTEEL_USE, 0.6F, 1.5F);
            }

            for (double theta = 0; theta < 2 * Math.PI; theta += Math.PI / 8) {
                double x = radius * Math.cos(theta);
                double z = radius * Math.sin(theta);

                center.getWorld().spawnParticle(Particle.SNOW_SHOVEL, center.clone().add(x, 0, z), 1, 0, 0, 0, 0);
                center.getWorld().spawnParticle(Particle.SPELL_INSTANT, center.clone().add(x, 0.2, z), 1, 0, 0, 0, 0);
            }

            if (elapsed >= 1500) {
                erupt();
            }
        } else if (elapsed >= 1500 + revertTime) {
            remove();
        }
    }

    private void erupt() {
        this.erupted = true;

        if (center.getWorld() != null) {
            center.getWorld().playSound(center, Sound.BLOCK_GLASS_BREAK, 2.5F, 0.5F);
            center.getWorld().playSound(center, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.8F, 1.8F);
        }

        for (int y = 0; y < height; y++) {
            for (double x = -radius; x <= radius; x++) {
                for (double z = -radius; z <= radius; z++) {
                    if (x * x + z * z <= radius * radius) {
                        Block block = center.clone().add(x, y, z).getBlock();
                        if (block.getType() == Material.AIR || isWater(block)) {
                            tempBlocks.add(new TempBlock(block, Material.ICE));
                        }
                    }
                }
            }
        }

        for (TempBlock tb : tempBlocks) tb.setRevertTime(revertTime);

        for (Entity entity : GeneralMethods.getEntitiesAroundPoint(center, radius + 1)) {
            if (entity instanceof LivingEntity && entity.getEntityId() != player.getEntityId()) {
                LivingEntity le = (LivingEntity) entity;
                DamageHandler.damageEntity(le, damage, this);
                le.setVelocity(le.getVelocity().add(new org.bukkit.util.Vector(0, 1.2, 0)));
            }
        }
        if (center.getWorld() != null) {
            center.getWorld().spawnParticle(Particle.EXPLOSION_LARGE, center.clone().add(0, height / 2.0, 0), 10, 1, height / 2.0, 1, 0.1);
        }
    }

    @Override public long getCooldown() { return cooldown; }
    @Override public Location getLocation() { return center; }
    @Override public String getName() { return "Tsukishiro"; }
    @Override public boolean isHarmlessAbility() { return false; }
    @Override public boolean isSneakAbility() { return true; }
    @Override public String getAuthor() { return "Lucifer200134520"; }
    @Override public String getVersion() { return "1.3.1"; }
    @Override public Element getElement() { return Element.ICE; }

    @Override
    public String getDescription() {
        return "Создает на земле ледяной круг под ногами жертвы, который взрывается массивным столбом льда вверх.";
    }

    @Override
    public void load() {
        FileConfiguration config = ConfigManager.defaultConfig.get();
        String path = "ExtraAbilities.Lucifer200134520.Tsukishiro.";
        config.addDefault(path + "Cooldown", 7000);
        config.addDefault(path + "Range", 20.0);
        config.addDefault(path + "Damage", 6.0);
        config.addDefault(path + "Radius", 3.0);
        config.addDefault(path + "Height", 10);
        config.addDefault(path + "RevertTime", 8000);
        ConfigManager.defaultConfig.save();

        listener = new Listener() {
            @EventHandler
            public void onSneak(PlayerToggleSneakEvent event) {
                if (!event.isSneaking()) return;
                Player p = event.getPlayer();
                BendingPlayer bP = BendingPlayer.getBendingPlayer(p);
                if (bP != null && bP.canBend(bP.getBoundAbility()) && bP.getBoundAbilityName().equalsIgnoreCase("Tsukishiro")) {
                    new Tsukishiro(p);
                }
            }
        };
        Bukkit.getPluginManager().registerEvents(listener, ProjectKorra.plugin);
    }

    @Override
    public void stop() {
        if (listener != null) PlayerToggleSneakEvent.getHandlerList().unregister(listener);
        if (tempBlocks != null) {
            for (TempBlock tb : tempBlocks) tb.revertBlock();
        }
    }
}
