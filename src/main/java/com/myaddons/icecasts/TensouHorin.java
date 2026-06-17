package com.myaddons.icecasts;

import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ProjectKorra;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.IceAbility;
import com.projectkorra.projectkorra.configuration.ConfigManager;
import com.projectkorra.projectkorra.util.DamageHandler;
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
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

public class TensouHorin extends IceAbility implements AddonAbility {

    private static Listener listener;
    private long cooldown;
    private double range, radius, damage;
    private int duration;

    private Location skyCenter;
    private Location groundCenter;
    private long startTime;
    private boolean raining;

    public TensouHorin() { super(null); }

    public TensouHorin(Player player) {
        super(player);
        if (bPlayer == null || !bPlayer.canBend(this) || bPlayer.isOnCooldown(this)) return;

        setFields();
        Block target = player.getTargetBlockExact((int) range);
        if (target == null) return;


        this.groundCenter = target.getLocation().add(0.5, 1, 0.5);
        this.skyCenter = groundCenter.clone().add(0, 12, 0);

        this.startTime = System.currentTimeMillis();
        this.raining = false;

        start();
        bPlayer.addCooldown(this);
    }

    private void setFields() {
        FileConfiguration config = ConfigManager.defaultConfig.get();
        String path = "ExtraAbilities.Lucifer200134520.TensouHorin.";
        this.cooldown = config.getLong(path + "Cooldown", 10000);
        this.range = config.getDouble(path + "Range", 25.0);
        this.radius = config.getDouble(path + "Radius", 5.0);
        this.damage = config.getDouble(path + "Damage", 3.0);
        this.duration = config.getInt(path + "Duration", 4000);
    }

    @Override
    public void progress() {
        if (player == null || !player.isOnline() || player.isDead()) {
            remove();
            return;
        }

        long elapsed = System.currentTimeMillis() - startTime;

        if (!raining) {



            for (double theta = 0; theta < 2 * Math.PI; theta += Math.PI / 8) {
                double x = radius * Math.cos(theta);
                double z = radius * Math.sin(theta);
                Location edge = skyCenter.clone().add(x, 0, z);


                skyCenter.getWorld().spawnParticle(Particle.CLOUD, edge, 2, 0.5, 0.2, 0.5, 0.01);
                skyCenter.getWorld().spawnParticle(Particle.FIREWORKS_SPARK, edge, 1, 0.1, 0.1, 0.1, 0.0);
            }

            skyCenter.getWorld().spawnParticle(Particle.SNOW_SHOVEL, skyCenter, 15, radius/2, 0.5, radius/2, 0.02);


            for (double theta = 0; theta < 2 * Math.PI; theta += Math.PI / 4) {
                double rotate = elapsed / 200.0;
                double x = radius * Math.cos(theta + rotate);
                double z = radius * Math.sin(theta + rotate);
                groundCenter.getWorld().spawnParticle(Particle.SPELL_INSTANT, groundCenter.clone().add(x, 0.2, z), 1, 0, 0, 0, 0);
            }


            if (elapsed % 300 < 50) {
                skyCenter.getWorld().playSound(skyCenter, Sound.ENTITY_ILLUSIONER_PREPARE_MIRROR, 1.2F, 0.5F + (elapsed / 3000.0F));
            }


            if (elapsed >= 1500) {
                this.raining = true;
                if (skyCenter.getWorld() != null) {
                    skyCenter.getWorld().playSound(skyCenter, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 2.0F, 1.2F);
                    skyCenter.getWorld().spawnParticle(Particle.EXPLOSION_LARGE, skyCenter, 3, 2, 1, 2, 0);
                }
            }

        } else {

            if (elapsed >= 1500 + duration) {
                remove();
                return;
            }


            skyCenter.getWorld().spawnParticle(Particle.CLOUD, skyCenter, 20, radius, 0.5, radius, 0.01);
            skyCenter.getWorld().spawnParticle(Particle.SNOW_SHOVEL, groundCenter.clone().add(0, 6, 0), 40, radius, 6, radius, 0.1); // Вьюга сверху вниз


            for (int i = 0; i < 3; i++) {

                double r = Math.random() * radius;
                double angle = Math.random() * 2 * Math.PI;
                double xOffset = r * Math.cos(angle);
                double zOffset = r * Math.sin(angle);

                Location dropStart = skyCenter.clone().add(xOffset, 0, zOffset);


                Block targetBlock = GeneralMethods.getTopBlock(dropStart, 15);
                if (targetBlock != null) {
                    Location impactLoc = targetBlock.getLocation().add(0.5, 1.2, 0.5);


                    double distance = dropStart.distance(impactLoc);
                    Vector direction = impactLoc.toVector().subtract(dropStart.toVector()).normalize();


                    for (double d = 0; d < distance; d += 1.5) {
                        Location trail = dropStart.clone().add(direction.clone().multiply(d));
                        trail.getWorld().spawnParticle(Particle.FIREWORKS_SPARK, trail, 1, 0.05, 0.05, 0.05, 0);
                        trail.getWorld().spawnParticle(Particle.BLOCK_CRACK, trail, 1, 0.1, 0.1, 0.1, 0, Bukkit.createBlockData(Material.ICE));
                    }


                    impactLoc.getWorld().spawnParticle(Particle.CRIT_MAGIC, impactLoc, 15, 0.4, 0.4, 0.4, 0.1);
                    impactLoc.getWorld().spawnParticle(Particle.BLOCK_CRACK, impactLoc, 20, 0.5, 0.5, 0.5, 0.15, Bukkit.createBlockData(Material.ICE));
                    impactLoc.getWorld().spawnParticle(Particle.SNOW_SHOVEL, impactLoc, 10, 0.3, 0.3, 0.3, 0.1);


                    if (Math.random() < 0.25) {
                        impactLoc.getWorld().playSound(impactLoc, Sound.BLOCK_GLASS_BREAK, 1.2F, 1.5F + (float)(Math.random() * 0.5));
                    }


                    for (Entity entity : GeneralMethods.getEntitiesAroundPoint(impactLoc, 1.8)) {
                        if (entity instanceof LivingEntity && entity.getEntityId() != player.getEntityId()) {
                            LivingEntity le = (LivingEntity) entity;
                            DamageHandler.damageEntity(le, damage, this);
                            le.addPotionEffect(new PotionEffect(PotionEffectType.SLOW, 40, 2)); // Легкая заморозка
                        }
                    }
                }
            }
        }
    }

    @Override public long getCooldown() { return cooldown; }
    @Override public Location getLocation() { return skyCenter; }
    @Override public String getName() { return "TensouHorin"; }
    @Override public boolean isHarmlessAbility() { return false; }
    @Override public boolean isSneakAbility() { return true; }
    @Override public String getAuthor() { return "Lucifer200134520"; }
    @Override public String getVersion() { return "1.0"; }
    @Override public Element getElement() { return Element.ICE; }

    @Override
    public String getDescription() {
        return "Концентрирует морозную энергию в тучах над врагом. Спустя 1.5 секунды подготовки на отмеченную область обрушивается шквал смертоносных сосулек.";
    }

    @Override
    public void load() {
        FileConfiguration config = ConfigManager.defaultConfig.get();
        String path = "ExtraAbilities.Lucifer200134520.TensouHorin.";
        config.addDefault(path + "Cooldown", 10000);
        config.addDefault(path + "Range", 25.0);
        config.addDefault(path + "Radius", 5.0);
        config.addDefault(path + "Damage", 3.0);
        config.addDefault(path + "Duration", 4000);
        ConfigManager.defaultConfig.save();

        listener = new Listener() {
            @EventHandler
            public void onSneak(PlayerToggleSneakEvent event) {
                if (!event.isSneaking()) return;
                Player p = event.getPlayer();
                BendingPlayer bP = BendingPlayer.getBendingPlayer(p);
                if (bP != null && bP.canBend(bP.getBoundAbility()) && bP.getBoundAbilityName().equalsIgnoreCase("TensouHorin")) {
                    new TensouHorin(p);
                }
            }
        };
        Bukkit.getPluginManager().registerEvents(listener, ProjectKorra.plugin);
    }

    @Override
    public void stop() {
        if (listener != null) PlayerToggleSneakEvent.getHandlerList().unregister(listener);
    }
}