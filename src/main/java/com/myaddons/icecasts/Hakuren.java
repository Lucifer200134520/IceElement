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
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

public class Hakuren extends IceAbility implements AddonAbility {

    private static Listener listener;

    private long cooldown, revertTime, chargeTime;
    private double range, damage, speed;

    private boolean isCharged;
    private boolean isFiring;
    private long startTime;

    private Location origin;
    private Location currentLoc;
    private Vector direction;
    private List<TempBlock> tempBlocks;
    private List<Entity> damagedEntities;

    public Hakuren() { super(null); }

    public Hakuren(Player player) {
        super(player);
        if (bPlayer == null || !bPlayer.canBend(this) || bPlayer.isOnCooldown(this)) return;

        setFields();
        this.isCharged = false;
        this.isFiring = false;
        this.startTime = System.currentTimeMillis();
        this.tempBlocks = new ArrayList<>();
        this.damagedEntities = new ArrayList<>();

        start();
    }

    private void setFields() {
        FileConfiguration config = ConfigManager.defaultConfig.get();
        String path = "ExtraAbilities.Lucifer200134520.Hakuren.";
        this.cooldown = config.getLong(path + "Cooldown", 9000);
        this.chargeTime = config.getLong(path + "ChargeTime", 1500);
        this.range = config.getDouble(path + "Range", 20.0);
        this.damage = config.getDouble(path + "Damage", 8.0);
        this.speed = config.getDouble(path + "Speed", 1.2);
        this.revertTime = config.getLong(path + "RevertTime", 6000);
    }

    @Override
    public void progress() {
        if (player == null || !player.isOnline() || player.isDead()) {
            remove();
            return;
        }

        if (!isFiring) {
            // ФАЗА 1: ЗАРЯДКА (Игрок удерживает Shift)
            if (!player.isSneaking()) {
                if (isCharged) {
                    // Игрок отпустил Shift после зарядки -> ЗАПУСК ЛАВИНЫ
                    isFiring = true;
                    bPlayer.addCooldown(this);

                    this.origin = player.getEyeLocation().clone();
                    this.direction = player.getLocation().getDirection().normalize();
                    this.currentLoc = origin.clone().add(direction.clone().multiply(1.5));

                    if (origin.getWorld() != null) {
                        origin.getWorld().playSound(origin, Sound.ENTITY_ENDER_DRAGON_FLAP, 1.5F, 0.5F);
                        origin.getWorld().playSound(origin, Sound.BLOCK_GLASS_BREAK, 2.0F, 0.5F);
                    }
                } else {
                    // Отпустил слишком рано -> отмена
                    remove();
                    return;
                }
            } else {
                // Визуал зарядки
                long elapsed = System.currentTimeMillis() - startTime;
                Location feet = player.getLocation();

                if (feet.getWorld() != null) {
                    feet.getWorld().spawnParticle(Particle.SNOW_SHOVEL, feet.clone().add(0, 0.1, 0), 4, 1.0, 0.1, 1.0, 0.05);

                    if (elapsed >= chargeTime && !isCharged) {
                        isCharged = true;
                        feet.getWorld().playSound(feet, Sound.ENTITY_PLAYER_LEVELUP, 1.0F, 1.5F);
                        feet.getWorld().spawnParticle(Particle.FIREWORKS_SPARK, feet.clone().add(0, 1, 0), 15, 0.5, 1.0, 0.5, 0.1);
                    }
                }
            }
        } else {
            // ФАЗА 2: ВЫСТРЕЛ (Полет лавины)
            if (origin.distanceSquared(currentLoc) > range * range) {
                remove();
                return;
            }

            currentLoc.add(direction.clone().multiply(speed));
            Block currentBlock = currentLoc.getBlock();

            // Проверка столкновения со стеной
            if (currentBlock.getType().isSolid() && !GeneralMethods.isTransparent(currentBlock)) {
                if (currentLoc.getWorld() != null) {
                    currentLoc.getWorld().playSound(currentLoc, Sound.BLOCK_GLASS_BREAK, 1.5F, 1.0F);
                    currentLoc.getWorld().spawnParticle(Particle.EXPLOSION_LARGE, currentLoc, 1, 0, 0, 0, 0);
                }
                remove();
                return;
            }

            double distanceTravelled = origin.distance(currentLoc);
            // Радиус увеличивается по мере полета
            double currentRadius = 1.0 + (distanceTravelled * 0.2);

            if (currentLoc.getWorld() != null) {
                currentLoc.getWorld().spawnParticle(Particle.CLOUD, currentLoc, 15, currentRadius*0.7, currentRadius*0.7, currentRadius*0.7, 0.05);
                currentLoc.getWorld().spawnParticle(Particle.SNOW_SHOVEL, currentLoc, 30, currentRadius, currentRadius, currentRadius, 0.1);
                currentLoc.getWorld().spawnParticle(Particle.BLOCK_CRACK, currentLoc, 15, currentRadius*0.6, currentRadius*0.6, currentRadius*0.6, 0.1, Bukkit.createBlockData(Material.ICE));

                if (System.currentTimeMillis() % 200 < 50) {
                    currentLoc.getWorld().playSound(currentLoc, Sound.BLOCK_SNOW_FALL, 2.0F, 0.5F);
                }
            }

            // Заморозка земли
            Location ground = currentLoc.clone().subtract(0, 1, 0);
            Vector side = new Vector(-direction.getZ(), 0, direction.getX()).normalize();
            int freezeWidth = (int)(currentRadius * 0.8);

            for (int i = -freezeWidth; i <= freezeWidth; i++) {
                Location iceLoc = ground.clone().add(side.clone().multiply(i));
                Block b = iceLoc.getBlock();

                if (b.getType() == Material.AIR || !b.getType().isSolid() || isWater(b)) {
                    TempBlock tb = new TempBlock(b, Material.PACKED_ICE);
                    tempBlocks.add(tb);
                    tb.setRevertTime(revertTime);
                }
            }

            // Урон и Knockback
            for (Entity entity : GeneralMethods.getEntitiesAroundPoint(currentLoc, currentRadius)) {
                if (entity instanceof LivingEntity && entity.getEntityId() != player.getEntityId() && !damagedEntities.contains(entity)) {
                    LivingEntity le = (LivingEntity) entity;
                    damagedEntities.add(le);

                    DamageHandler.damageEntity(le, damage, this);

                    le.setVelocity(direction.clone().multiply(1.8).setY(0.5));
                    le.addPotionEffect(new PotionEffect(PotionEffectType.SLOW, 60, 4));

                    if (le.getLocation().getWorld() != null) {
                        le.getLocation().getWorld().playSound(le.getLocation(), Sound.BLOCK_GLASS_BREAK, 2.0F, 0.7F);
                        le.getLocation().getWorld().spawnParticle(Particle.BLOCK_CRACK, le.getLocation().add(0, 1, 0), 40, 0.5, 0.5, 0.5, 0.2, Bukkit.createBlockData(Material.ICE));
                    }
                }
            }
        }
    }

    @Override
    public void remove() {
        super.remove();
    }

    @Override public long getCooldown() { return cooldown; }
    @Override public Location getLocation() { return currentLoc != null ? currentLoc : player.getLocation(); }
    @Override public String getName() { return "Hakuren"; }
    @Override public boolean isHarmlessAbility() { return false; }
    @Override public boolean isSneakAbility() { return true; }
    @Override public String getAuthor() { return "Lucifer200134520"; }
    @Override public String getVersion() { return "1.0"; }
    @Override public Element getElement() { return Element.ICE; }

    @Override
    public String getDescription() {
        return "Зажмите Shift, чтобы собрать ледяную энергию. Когда раздастся звон, отпустите Shift, чтобы выпустить колоссальную лавину льда.";
    }

    @Override
    public void load() {
        FileConfiguration config = ConfigManager.defaultConfig.get();
        String path = "ExtraAbilities.Lucifer200134520.Hakuren.";
        config.addDefault(path + "Cooldown", 9000);
        config.addDefault(path + "ChargeTime", 1500);
        config.addDefault(path + "Range", 20.0);
        config.addDefault(path + "Damage", 8.0);
        config.addDefault(path + "Speed", 1.2);
        config.addDefault(path + "RevertTime", 6000);
        ConfigManager.defaultConfig.save();

        listener = new Listener() {
            @EventHandler
            public void onSneak(PlayerToggleSneakEvent event) {
                if (!event.isSneaking()) return;
                Player p = event.getPlayer();
                BendingPlayer bP = BendingPlayer.getBendingPlayer(p);
                if (bP != null && bP.canBend(bP.getBoundAbility()) && bP.getBoundAbilityName().equalsIgnoreCase("Hakuren")) {
                    new Hakuren(p);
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