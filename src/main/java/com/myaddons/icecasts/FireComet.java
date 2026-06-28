package com.myaddons.icecasts;

import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.ProjectKorra;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.CoreAbility;
import com.projectkorra.projectkorra.ability.FireAbility;
import com.projectkorra.projectkorra.configuration.ConfigManager;
import com.projectkorra.projectkorra.util.DamageHandler;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

public class FireComet extends FireAbility implements AddonAbility, Listener {

    private long cooldown;
    private double damage;
    private double explodeRadius;
    private double range;
    private double speed;
    private long regenDelay;

    private List<Location> points;
    private Location centerLoc;
    private int clickCount;
    private boolean isAssembling;
    private boolean isReady;
    private boolean isLaunched;
    private long assemblyStartTime;

    private Location flightLoc;
    private Vector flightDir;
    private Location originLoc;

    public FireComet() {
        super(null);
    }

    public FireComet(Player player) {
        super(player);
        BendingPlayer bPlayer = BendingPlayer.getBendingPlayer(player);
        if (bPlayer == null || bPlayer.isOnCooldown(this)) {
            return;
        }

        loadConfig();
        this.points = new ArrayList<>();
        this.clickCount = 0;
        this.isAssembling = false;
        this.isReady = false;
        this.isLaunched = false;

        start();
    }

    private void loadConfig() {
        FileConfiguration config = ConfigManager.defaultConfig.get();
        this.cooldown = config.getLong("ExtraAbilities.FireComet.Cooldown", 12000);
        this.damage = config.getDouble("ExtraAbilities.FireComet.Damage", 9.0);
        this.explodeRadius = config.getDouble("ExtraAbilities.FireComet.ExplodeRadius", 5.0);
        this.range = config.getDouble("ExtraAbilities.FireComet.Range", 35.0);
        this.speed = config.getDouble("ExtraAbilities.FireComet.Speed", 1.4);
        this.regenDelay = config.getLong("ExtraAbilities.FireComet.RegenDelay", 160);
    }

    @Override
    public void progress() {
        if (player == null || !player.isOnline() || player.isDead()) {
            remove();
            return;
        }

        if (!isAssembling && !isReady && !isLaunched) {
            for (Location loc : points) {
                if (loc.getWorld() != null) {
                    loc.getWorld().spawnParticle(Particle.FLAME, loc, 1, 0, 0, 0, 0);
                    loc.getWorld().spawnParticle(Particle.SMOKE_LARGE, loc, 1, 0.1, 0.1, 0.1, 0.01);
                }
            }
        }

        if (isAssembling && !isReady) {
            if (System.currentTimeMillis() > assemblyStartTime + 2000) {
                isAssembling = false;
                isReady = true;
                if (centerLoc.getWorld() != null) {
                    centerLoc.getWorld().playSound(centerLoc, Sound.ENTITY_EVOKER_PREPARE_WOLOLO, 1.2f, 1.2f);
                    centerLoc.getWorld().playSound(centerLoc, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.0f, 0.8f);
                }
                return;
            }

            handleAssemblyParticles();
        }

        if (isReady && !isLaunched) {
            if (centerLoc.getWorld() != null) {
                drawGiantSphere(centerLoc, 2.2, 40);
                if (Math.random() < 0.25) {
                    centerLoc.getWorld().playSound(centerLoc, Sound.BLOCK_FIRE_AMBIENT, 1.0f, 0.8f);
                }
            }
        }

        if (isLaunched) {
            handleFlightLogic();
        }
    }

    private void handleAssemblyParticles() {
        if (centerLoc.getWorld() == null) return;

        double currentRatio = Math.min((System.currentTimeMillis() - assemblyStartTime) / 2000.0, 1.0);
        double currentRadius = 0.4 + (currentRatio * 1.8);

        drawGiantSphere(centerLoc, currentRadius, 25);

        for (Location point : points) {
            Vector link = centerLoc.toVector().subtract(point.toVector());
            double dist = link.length();
            if (dist > 0.1) {
                link.normalize();
                for (double d = 0; d < dist; d += 0.4) {
                    Location particleLoc = point.clone().add(link.clone().multiply(d));
                    centerLoc.getWorld().spawnParticle(Particle.FLAME, particleLoc, 1, 0, 0, 0, 0);
                    if (Math.random() < 0.15) {
                        centerLoc.getWorld().spawnParticle(Particle.SMOKE_LARGE, particleLoc, 1, 0, 0, 0, 0);
                    }
                }
            }
        }

        if (Math.random() < 0.15) {
            centerLoc.getWorld().playSound(centerLoc, Sound.BLOCK_FIRE_AMBIENT, 0.6f, 1.0f);
        }
    }

    private void handleFlightLogic() {
        if (flightLoc.getWorld() == null || flightLoc.distanceSquared(originLoc) > range * range) {
            remove();
            return;
        }

        flightLoc.add(flightDir.clone().multiply(speed));

        destroyBlocksInRadius(flightLoc, 1.8);

        if (flightLoc.getBlock().getType().isSolid()) {
            explode();
            return;
        }

        drawGiantSphere(flightLoc, 2.4, 35);

        if (Math.random() < 0.3) {
            flightLoc.getWorld().spawnParticle(Particle.LAVA, flightLoc, 3, 0.8, 0.8, 0.8, 0);
            flightLoc.getWorld().playSound(flightLoc, Sound.ENTITY_GHAST_SHOOT, 0.8f, 0.4f);
        }

        for (Entity entity : flightLoc.getWorld().getNearbyEntities(flightLoc, 2.5, 2.5, 2.5)) {
            // Игнорируем самого игрока и стойки для брони (ArmorStand)
            if (entity instanceof LivingEntity && !entity.equals(player) && !(entity instanceof ArmorStand)) {
                explode();
                return;
            }
        }
    }

    private void drawGiantSphere(Location loc, double radius, int particleCount) {
        if (loc.getWorld() == null) return;

        double phi = Math.PI * (3.0 - Math.sqrt(5.0));

        for (int i = 0; i < particleCount; i++) {
            double y = 1.0 - ((double) i / (particleCount - 1)) * 2.0;
            double currentRadius = Math.sqrt(1.0 - y * y);

            double theta = phi * i;

            double x = Math.cos(theta) * currentRadius;
            double z = Math.sin(theta) * currentRadius;

            Location pLoc = loc.clone().add(x * radius, y * radius, z * radius);

            loc.getWorld().spawnParticle(Particle.FLAME, pLoc, 1, 0, 0, 0, 0.02);
            if (Math.random() < 0.6) {
                loc.getWorld().spawnParticle(Particle.SMOKE_LARGE, pLoc, 1, 0.1, 0.1, 0.1, 0.01);
            }
        }
    }

    private void destroyBlocksInRadius(Location loc, double radius) {
        if (loc.getWorld() == null) return;
        int r = (int) Math.ceil(radius) + 1;
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    Location targetBlockLoc = loc.clone().add(x, y, z);
                    double distSq = targetBlockLoc.distanceSquared(loc);

                    if (distSq <= radius * radius) {
                        final Block block = targetBlockLoc.getBlock();
                        if (isBreakable(block)) {
                            if (Math.random() < 0.15 && block.getType() != Material.AIR) {
                                loc.getWorld().spawnParticle(Particle.BLOCK_CRACK, targetBlockLoc.add(0.5, 0.5, 0.5), 10, 0.1, 0.1, 0.1, 0.1, block.getBlockData());
                            }

                            final Material originalType = block.getType();
                            final BlockData originalData = block.getBlockData().clone();

                            block.setType(Material.AIR);

                            ProjectKorra.plugin.getServer().getScheduler().runTaskLater(ProjectKorra.plugin, new Runnable() {
                                @Override
                                public void run() {
                                    if (block.getType() == Material.AIR) {
                                        block.setType(originalType);
                                        block.setBlockData(originalData);
                                    }
                                }
                            }, regenDelay);
                        }
                    }
                    // НОВОЕ: Огненный шлейф во время полета
                    else if (distSq <= (radius + 1.0) * (radius + 1.0)) {
                        Block block = targetBlockLoc.getBlock();
                        if (block.getType().isSolid() && Math.random() < 0.25) {
                            final Block top = block.getRelative(org.bukkit.block.BlockFace.UP);
                            if (top.getType() == Material.AIR) {
                                final Material originalType = top.getType();
                                top.setType(Material.FIRE);
                                ProjectKorra.plugin.getServer().getScheduler().runTaskLater(ProjectKorra.plugin, new Runnable() {
                                    @Override
                                    public void run() {
                                        if (top.getType() == Material.FIRE) {
                                            top.setType(originalType);
                                        }
                                    }
                                }, regenDelay);
                            }
                        }
                    }
                }
            }
        }
    }

    private boolean isBreakable(Block block) {
        Material mat = block.getType();
        return mat != Material.AIR
                && mat != Material.BEDROCK
                && mat != Material.OBSIDIAN
                && mat != Material.NETHER_PORTAL
                && mat != Material.END_PORTAL
                && mat != Material.END_PORTAL_FRAME;
    }

    public void processClick() {
        if (isLaunched) return;

        if (isReady) {
            isReady = false;
            isLaunched = true;
            this.originLoc = player.getEyeLocation().clone();
            this.flightLoc = centerLoc.clone();
            this.flightDir = player.getLocation().getDirection().normalize();

            BendingPlayer bPlayer = BendingPlayer.getBendingPlayer(player);
            if (bPlayer != null) {
                bPlayer.addCooldown(this);
            }

            if (flightLoc.getWorld() != null) {
                flightLoc.getWorld().playSound(flightLoc, Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 1.6f, 0.5f);
                flightLoc.getWorld().playSound(flightLoc, Sound.ENTITY_ENDER_DRAGON_GROWL, 1.2f, 0.6f);
            }
            return;
        }

        if (isAssembling) return;

        if (clickCount < 4) {
            Location eye = player.getEyeLocation();
            Location point = eye.add(eye.getDirection().normalize().multiply(5.0));
            points.add(point);
            clickCount++;

            if (point.getWorld() != null) {
                point.getWorld().playSound(point, Sound.BLOCK_NOTE_BLOCK_CHIME, 0.8f, 0.5f + (clickCount * 0.2f));
                point.getWorld().playSound(point, Sound.BLOCK_FIRE_EXTINGUISH, 0.5f, 1.5f);
            }

            if (clickCount == 4) {
                double sumX = 0, sumY = 0, sumZ = 0;
                for (Location loc : points) {
                    sumX += loc.getX();
                    sumY += loc.getY();
                    sumZ += loc.getZ();
                }
                this.centerLoc = new Location(player.getWorld(), sumX / 4.0, sumY / 4.0, sumZ / 4.0);
            }
            return;
        }

        if (clickCount == 4 && !isAssembling) {
            this.isAssembling = true;
            this.assemblyStartTime = System.currentTimeMillis();
            if (centerLoc.getWorld() != null) {
                centerLoc.getWorld().playSound(centerLoc, Sound.ITEM_ELYTRA_FLYING, 1.2f, 0.5f);
                centerLoc.getWorld().playSound(centerLoc, Sound.ENTITY_WITHER_SHOOT, 1.0f, 0.5f);
            }
        }
    }

    private void explode() {
        if (flightLoc.getWorld() == null) return;

        flightLoc.getWorld().spawnParticle(Particle.EXPLOSION_HUGE, flightLoc, 2, 0.5, 0.5, 0.5, 0);
        flightLoc.getWorld().spawnParticle(Particle.FLAME, flightLoc, 100, explodeRadius / 2, 1.5, explodeRadius / 2, 0.25);
        flightLoc.getWorld().spawnParticle(Particle.SMOKE_LARGE, flightLoc, 60, explodeRadius / 2, 1.5, explodeRadius / 2, 0.05);
        flightLoc.getWorld().playSound(flightLoc, Sound.ENTITY_GENERIC_EXPLODE, 1.8f, 0.6f);
        flightLoc.getWorld().playSound(flightLoc, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.3f, 0.7f);

        int r = (int) explodeRadius + 2;
        for (int x = -r; x <= r; x++) {
            for (int y = -r; y <= r; y++) {
                for (int z = -r; z <= r; z++) {
                    Location targetBlockLoc = flightLoc.clone().add(x, y, z);
                    double distSq = targetBlockLoc.distanceSquared(flightLoc);

                    if (distSq <= explodeRadius * explodeRadius) {
                        final Block block = targetBlockLoc.getBlock();
                        if (isBreakable(block)) {
                            if (Math.random() < 0.20) {
                                org.bukkit.entity.FallingBlock falling = flightLoc.getWorld().spawnFallingBlock(targetBlockLoc.add(0.5, 0.5, 0.5), block.getBlockData());
                                falling.setVelocity(new Vector((Math.random() - 0.5) * 0.5, Math.random() * 0.6 + 0.2, (Math.random() - 0.5) * 0.5));
                                falling.setDropItem(false);
                            }

                            final Material originalType = block.getType();
                            final BlockData originalData = block.getBlockData().clone();
                            block.setType(Material.AIR);

                            ProjectKorra.plugin.getServer().getScheduler().runTaskLater(ProjectKorra.plugin, new Runnable() {
                                @Override
                                public void run() {
                                    if (block.getType() == Material.AIR) {
                                        block.setType(originalType);
                                        block.setBlockData(originalData);
                                    }
                                }
                            }, regenDelay);
                        }
                    }
                    // НОВОЕ: Кольцо огня вокруг кратера
                    else if (distSq <= (explodeRadius + 1.5) * (explodeRadius + 1.5)) {
                        Block block = targetBlockLoc.getBlock();
                        if (block.getType().isSolid() && Math.random() < 0.35) {
                            final Block top = block.getRelative(org.bukkit.block.BlockFace.UP);
                            if (top.getType() == Material.AIR) {
                                final Material originalType = top.getType();
                                top.setType(Material.FIRE);
                                ProjectKorra.plugin.getServer().getScheduler().runTaskLater(ProjectKorra.plugin, new Runnable() {
                                    @Override
                                    public void run() {
                                        if (top.getType() == Material.FIRE) {
                                            top.setType(originalType);
                                        }
                                    }
                                }, regenDelay);
                            }
                        }
                    }
                }
            }
        }

        for (Entity entity : flightLoc.getWorld().getNearbyEntities(flightLoc, explodeRadius, explodeRadius, explodeRadius)) {
            if (entity instanceof LivingEntity && !entity.equals(player)) {


                if (entity instanceof ArmorStand) {
                    continue;
                }

                LivingEntity living = (LivingEntity) entity;


                if (living instanceof Player) {
                    DamageHandler.damageEntity(living, damage, this);
                }

                else {
                    living.damage(damage, player);
                }

                // НОВОЕ: Увеличено время поджога сущностей с 5 до 8 секунд
                living.setFireTicks(160);

                Vector push = living.getLocation().toVector().subtract(flightLoc.toVector());
                if (push.lengthSquared() == 0) push = new Vector(1, 0, 0);
                push.normalize().multiply(1.6).setY(0.5);
                living.setVelocity(living.getVelocity().add(push));
            }
        }
        remove();
    }

    @EventHandler
    public void onClick(PlayerInteractEvent event) {
        if (event.getAction() == Action.LEFT_CLICK_AIR || event.getAction() == Action.LEFT_CLICK_BLOCK) {
            Player p = event.getPlayer();
            BendingPlayer bp = BendingPlayer.getBendingPlayer(p);
            if (bp != null && bp.getBoundAbilityName().equalsIgnoreCase("FireComet")) {
                FireComet activeComet = CoreAbility.getAbility(p, FireComet.class);
                if (activeComet != null) {
                    activeComet.processClick();
                } else {
                    CoreAbility abil = CoreAbility.getAbility("FireComet");
                    if (abil != null && bp.canBend(abil)) {
                        new FireComet(p).processClick();
                    }
                }
            }
        }
    }

    @Override
    public void load() {
        ProjectKorra.plugin.getServer().getPluginManager().registerEvents(this, ProjectKorra.plugin);
        FileConfiguration config = ConfigManager.defaultConfig.get();
        config.addDefault("ExtraAbilities.FireComet.Cooldown", 12000);
        config.addDefault("ExtraAbilities.FireComet.Damage", 9.0);
        config.addDefault("ExtraAbilities.FireComet.ExplodeRadius", 5.0);
        config.addDefault("ExtraAbilities.FireComet.Range", 35.0);
        config.addDefault("ExtraAbilities.FireComet.Speed", 1.4);
        config.addDefault("ExtraAbilities.FireComet.RegenDelay", 160);
        ConfigManager.defaultConfig.save();
    }

    @Override
    public void stop() {
        PlayerInteractEvent.getHandlerList().unregister(this);
    }

    @Override
    public boolean isSneakAbility() {
        return false;
    }

    @Override
    public boolean isHarmlessAbility() {
        return false;
    }

    @Override
    public long getCooldown() {
        return cooldown;
    }

    @Override
    public String getName() {
        return "FireComet";
    }

    @Override
    public Location getLocation() {
        return flightLoc != null ? flightLoc : (centerLoc != null ? centerLoc : (player != null ? player.getLocation() : null));
    }

    @Override
    public String getAuthor() {
        return "Lucifer200134520";
    }

    @Override
    public String getVersion() {
        return "1.0";
    }

    @Override
    public String getDescription() {
        return "Огненная Комета. Сделайте 4 ЛКМ для выставления точек. 5-й ЛКМ запустит сборку. 6-й ЛКМ отправит колоссальный огненный шар во врага, временно уничтожающий ландшафт, оставляющий огонь и поджигающий врагов.";
    }
}