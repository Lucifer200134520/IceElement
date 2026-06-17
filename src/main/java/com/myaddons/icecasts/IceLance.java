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
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class IceLance extends IceAbility implements AddonAbility {

    private static Listener listener;

    private long cooldown;
    private double range;
    private double damage;
    private double orbitDamage;
    private double speed;
    private int maxLances;
    private long duration; // Время жизни арсенала (теперь 5 сек)
    private long fireDelay;

    private long startTime;
    private long lastFireTime;
    private double currentAngle;
    private List<Lance> lances;

    public IceLance() { super(null); }

    public IceLance(Player player) {
        super(player);
        if (bPlayer == null || !bPlayer.canBend(this) || bPlayer.isOnCooldown(this)) return;

        IceLance oldAbility = getAbility(player, IceLance.class);
        if (oldAbility != null) {
            oldAbility.remove();
        }

        setFields();
        this.startTime = System.currentTimeMillis();
        this.lastFireTime = 0;
        this.currentAngle = 0;
        this.lances = new ArrayList<>();

        for (int i = 0; i < maxLances; i++) {
            lances.add(new Lance(i));
        }

        start();
        bPlayer.addCooldown(this, cooldown);

        if (player.getWorld() != null) {
            player.getWorld().playSound(player.getLocation(), Sound.BLOCK_GLASS_STEP, 1.5F, 0.5F);
            player.getWorld().playSound(player.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1.0F, 1.2F);
        }
    }

    private void setFields() {
        FileConfiguration config = ConfigManager.defaultConfig.get();
        String path = "ExtraAbilities.Lucifer200134520.IceLance.";
        this.cooldown = config.getLong(path + "Cooldown", 6000);
        this.range = config.getDouble(path + "Range", 25.0);
        this.damage = config.getDouble(path + "Damage", 4.0);
        this.orbitDamage = config.getDouble(path + "OrbitDamage", 2.0);
        this.speed = config.getDouble(path + "Speed", 1.5);
        this.maxLances = config.getInt(path + "MaxLances", 4);
        this.duration = config.getLong(path + "Duration", 5000); // 5 секунд по умолчанию
        this.fireDelay = config.getLong(path + "FireDelay", 200);
    }

    @Override
    public void progress() {
        if (player == null || player.isDead() || !player.isOnline()) {
            remove();
            return;
        }


        boolean isTimeUp = System.currentTimeMillis() > startTime + duration;

        currentAngle += 6.0;
        if (currentAngle >= 360) currentAngle = 0;

        Iterator<Lance> iterator = lances.iterator();
        while (iterator.hasNext()) {
            Lance lance = iterator.next();

            if (!lance.isFired) {

                if (isTimeUp) {
                    iterator.remove();
                    continue;
                }
                lance.updateOrbit();
            } else {

                boolean hit = lance.progressFlight();
                if (hit) {
                    iterator.remove();
                }
            }
        }


        if (lances.isEmpty()) {
            remove();
        }
    }

    public static void shootLance(Player player) {
        IceLance ability = getAbility(player, IceLance.class);
        if (ability != null) {
            ability.fireNext();
        }
    }

    private void fireNext() {
        if (System.currentTimeMillis() - lastFireTime < fireDelay) return;

        for (Lance lance : lances) {
            if (!lance.isFired) {
                lance.fire();
                lastFireTime = System.currentTimeMillis();
                return;
            }
        }
    }

    private class Lance {
        private int index;
        private boolean isFired = false;
        private Location currentLocation;
        private Vector direction;
        private double distanceTravelled = 0;

        public Lance(int index) {
            this.index = index;
            this.currentLocation = player.getLocation();
        }

        public void updateOrbit() {
            double angleOffset = (360.0 / maxLances) * index;
            double rads = Math.toRadians(currentAngle + angleOffset);

            double x = 1.3 * Math.cos(rads);
            double z = 1.3 * Math.sin(rads);

            this.currentLocation = player.getLocation().add(x, 1.0, z);

            if (currentLocation.getWorld() != null) {
                currentLocation.getWorld().spawnParticle(Particle.FIREWORKS_SPARK, currentLocation, 1, 0.0, 0.0, 0.0, 0.0);
                currentLocation.getWorld().spawnParticle(Particle.SNOW_SHOVEL, currentLocation, 2, 0.1, 0.1, 0.1, 0.0);
            }

            for (Entity entity : GeneralMethods.getEntitiesAroundPoint(currentLocation, 1.2)) {
                if (entity instanceof LivingEntity && entity.getEntityId() != player.getEntityId()) {
                    DamageHandler.damageEntity(entity, orbitDamage, IceLance.this);

                    Vector pushDir = entity.getLocation().toVector().subtract(player.getLocation().toVector()).normalize();
                    entity.setVelocity(pushDir.multiply(0.6).setY(0.2));

                    if (currentLocation.getWorld() != null) {
                        currentLocation.getWorld().playSound(currentLocation, Sound.BLOCK_GLASS_BREAK, 0.5F, 1.5F);
                    }
                }
            }
        }

        public void fire() {
            this.isFired = true;
            this.currentLocation = player.getEyeLocation().clone();
            this.direction = player.getEyeLocation().getDirection().normalize();

            if (currentLocation.getWorld() != null) {
                currentLocation.getWorld().playSound(currentLocation, Sound.ENTITY_ARROW_SHOOT, 1.5F, 1.0F);
                currentLocation.getWorld().playSound(currentLocation, Sound.BLOCK_GLASS_BREAK, 1.0F, 2.0F);
            }
        }

        public boolean progressFlight() {
            for (int i = 0; i < 2; i++) {
                currentLocation.add(direction.clone().multiply(speed / 2.0));
                distanceTravelled += (speed / 2.0);

                if (distanceTravelled > range) return true;

                if (GeneralMethods.isSolid(currentLocation.getBlock())) {
                    if (currentLocation.getWorld() != null) {
                        currentLocation.getWorld().spawnParticle(Particle.BLOCK_CRACK, currentLocation, 15, 0.2, 0.2, 0.2, 0.1, Bukkit.createBlockData(Material.ICE));
                        currentLocation.getWorld().playSound(currentLocation, Sound.BLOCK_GLASS_BREAK, 1.0F, 1.5F);
                    }
                    return true;
                }

                if (currentLocation.getWorld() != null) {
                    currentLocation.getWorld().spawnParticle(Particle.CRIT, currentLocation, 4, 0.05, 0.05, 0.05, 0.05);
                    currentLocation.getWorld().spawnParticle(Particle.BLOCK_CRACK, currentLocation, 2, 0.1, 0.1, 0.1, 0.0, Bukkit.createBlockData(Material.ICE));
                }

                for (Entity entity : GeneralMethods.getEntitiesAroundPoint(currentLocation, 1.5)) {
                    if (entity instanceof LivingEntity && entity.getEntityId() != player.getEntityId()) {
                        DamageHandler.damageEntity(entity, damage, IceLance.this);

                        Vector kb = direction.clone().multiply(0.8).setY(0.3);
                        entity.setVelocity(kb);

                        if (currentLocation.getWorld() != null) {
                            currentLocation.getWorld().playSound(currentLocation, Sound.BLOCK_GLASS_BREAK, 1.5F, 0.8F);
                            currentLocation.getWorld().spawnParticle(Particle.SNOW_SHOVEL, currentLocation, 20, 0.3, 0.3, 0.3, 0.1);
                        }
                        return true;
                    }
                }
            }
            return false;
        }
    }

    @Override public long getCooldown() { return cooldown; }
    @Override public Location getLocation() { return player != null ? player.getLocation() : null; }
    @Override public String getName() { return "IceLance"; }
    @Override public boolean isHarmlessAbility() { return false; }
    @Override public boolean isSneakAbility() { return true; }
    @Override public String getAuthor() { return "Lucifer200134520"; }
    @Override public String getVersion() { return "1.0"; }
    @Override public Element getElement() { return Element.ICE; }

    @Override
    public String getDescription() {
        return "Нажмите Shift, чтобы призвать ледяные копья на 5 секунд. Пока они крутятся, они ранят и отталкивают подошедших вплотную врагов. Нажимайте ЛКМ, чтобы запускать их во врагов.";
    }

    @Override
    public void load() {
        FileConfiguration config = ConfigManager.defaultConfig.get();
        String path = "ExtraAbilities.Lucifer200134520.IceLance.";
        config.addDefault(path + "Cooldown", 6000);
        config.addDefault(path + "Range", 25.0);
        config.addDefault(path + "Damage", 4.0);
        config.addDefault(path + "OrbitDamage", 2.0);
        config.addDefault(path + "Speed", 1.5);
        config.addDefault(path + "MaxLances", 4);
        config.addDefault(path + "Duration", 5000);
        config.addDefault(path + "FireDelay", 200);
        ConfigManager.defaultConfig.save();

        listener = new Listener() {
            @EventHandler
            public void onSneak(PlayerToggleSneakEvent event) {
                if (!event.isSneaking()) return;
                Player p = event.getPlayer();
                BendingPlayer bP = BendingPlayer.getBendingPlayer(p);
                if (bP != null && bP.canBend(bP.getBoundAbility()) && bP.getBoundAbilityName().equalsIgnoreCase("IceLance")) {
                    new IceLance(p);
                }
            }

            @EventHandler
            public void onClick(PlayerInteractEvent event) {
                if (event.getAction() != Action.LEFT_CLICK_AIR && event.getAction() != Action.LEFT_CLICK_BLOCK) return;
                Player p = event.getPlayer();
                BendingPlayer bP = BendingPlayer.getBendingPlayer(p);
                if (bP != null && bP.getBoundAbilityName().equalsIgnoreCase("IceLance")) {
                    IceLance.shootLance(p);
                }
            }
        };
        Bukkit.getPluginManager().registerEvents(listener, ProjectKorra.plugin);
    }

    @Override
    public void stop() {
        if (listener != null) PlayerInteractEvent.getHandlerList().unregister(listener);
        super.remove();
    }
}