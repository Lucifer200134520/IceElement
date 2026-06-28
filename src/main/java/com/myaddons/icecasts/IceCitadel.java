package com.myaddons.icecasts;

import com.projectkorra.projectkorra.BendingPlayer;
import com.projectkorra.projectkorra.Element;
import com.projectkorra.projectkorra.GeneralMethods;
import com.projectkorra.projectkorra.ProjectKorra;
import com.projectkorra.projectkorra.ability.AddonAbility;
import com.projectkorra.projectkorra.ability.ComboAbility;
import com.projectkorra.projectkorra.ability.IceAbility;
import com.projectkorra.projectkorra.ability.util.ComboManager.AbilityInformation;
import com.projectkorra.projectkorra.configuration.ConfigManager;
import com.projectkorra.projectkorra.util.ClickType;
import com.projectkorra.projectkorra.util.DamageHandler;
import com.projectkorra.projectkorra.util.TempBlock;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class IceCitadel extends IceAbility implements AddonAbility, ComboAbility {

    private static Listener listener;
    private static Map<UUID, Integer> comboStep = new HashMap<>();
    private static Map<UUID, Long> comboTime = new HashMap<>();

    private long cooldown;
    private long duration;
    private double damage;
    private int radius;
    private int height;

    private Location centerLoc;
    private long startTime;
    private List<TempBlock> tempBlocks;

    public IceCitadel() { super(null); }

    public IceCitadel(Player player) {
        super(player);

        if (bPlayer == null || bPlayer.isOnCooldown("IceCitadel")) return;

        setFields();

        Location target = GeneralMethods.getTargetedLocation(player, 15);
        if (target == null) target = player.getLocation();

        Block ground = GeneralMethods.getTopBlock(target, 5);
        if (ground != null) {
            this.centerLoc = ground.getLocation().add(0.5, 1, 0.5);
        } else {
            this.centerLoc = target;
        }

        // НОВОЕ: Проверка центральной точки на приват
        if (GeneralMethods.isRegionProtectedFromBuild(this, centerLoc)) {
            return; // Отменяем каст, если центр в привате
        }

        this.startTime = System.currentTimeMillis();
        this.tempBlocks = new ArrayList<>();

        buildTower();

        if (!tempBlocks.isEmpty()) {
            start();

            bPlayer.addCooldown("IceCitadel", cooldown);

            FileConfiguration config = ConfigManager.defaultConfig.get();
            long lanceCd = config.getLong("ExtraAbilities.Lucifer200134520.IceLance.Cooldown", 6000);
            long mirrorsCd = config.getLong("ExtraAbilities.Lucifer200134520.IceMirrors.PlaceCooldown", 2000);
            long tensouCd = config.getLong("ExtraAbilities.Lucifer200134520.TensouHorin.Cooldown", 10000);

            bPlayer.addCooldown("IceLance", Math.max(lanceCd, duration));
            bPlayer.addCooldown("IceMirrors", Math.max(mirrorsCd, duration));
            bPlayer.addCooldown("TensouHorin", Math.max(tensouCd, duration));

            if (centerLoc.getWorld() != null) {
                centerLoc.getWorld().playSound(centerLoc, Sound.ENTITY_WITHER_SPAWN, 0.8F, 1.5F);
                centerLoc.getWorld().playSound(centerLoc, Sound.BLOCK_GLASS_PLACE, 2.0F, 0.5F);
            }
        }
    }

    private void setFields() {
        FileConfiguration config = ConfigManager.defaultConfig.get();
        String path = "ExtraAbilities.Lucifer200134520.IceCitadel.";
        this.cooldown = config.getLong(path + "Cooldown", 20000);
        this.duration = config.getLong(path + "Duration", 8000);
        this.damage = config.getDouble(path + "Damage", 4.0);
        this.radius = config.getInt(path + "Radius", 5);
        this.height = config.getInt(path + "Height", 10);
    }

    private void buildTower() {
        for (int y = -1; y <= height; y++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    boolean isWall = (x == -radius || x == radius || z == -radius || z == radius);
                    boolean isRoof = (y == height);
                    boolean isFloor = (y == -1);

                    if (isWall || isRoof || isFloor) {
                        Block b = centerLoc.clone().add(x, y, z).getBlock();

                        // НОВОЕ: Проверка каждого блока, чтобы башня не "залезла" в чужой регион
                        if (GeneralMethods.isRegionProtectedFromBuild(this, b.getLocation())) {
                            continue;
                        }

                        if (isFloor) {
                            if (b.getType() != Material.BEDROCK && b.getType() != Material.BARRIER) {
                                TempBlock tb = new TempBlock(b, Material.PACKED_ICE);
                                tb.setRevertTime(duration);
                                tempBlocks.add(tb);
                            }
                        } else {
                            if (b.getType() == Material.AIR || !b.getType().isSolid()) {
                                Material iceMat = isRoof ? Material.PACKED_ICE : Material.ICE;
                                TempBlock tb = new TempBlock(b, iceMat);
                                tb.setRevertTime(duration);
                                tempBlocks.add(tb);
                            }
                        }
                    }
                }
            }
        }
    }

    @Override
    public void progress() {
        if (player == null || System.currentTimeMillis() > startTime + duration) {
            remove();
            return;
        }

        if (centerLoc.getWorld() == null) return;

        if (Math.random() < 0.2) {
            centerLoc.getWorld().playSound(centerLoc, Sound.ITEM_ELYTRA_FLYING, 1.0F, 0.5F);
        }

        for (int i = 0; i < 4; i++) {
            double randX = (Math.random() * (radius * 2 - 2)) - (radius - 1);
            double randZ = (Math.random() * (radius * 2 - 2)) - (radius - 1);

            Location dropLoc = centerLoc.clone().add(randX, height - 0.5, randZ);
            dropLoc.getWorld().spawnParticle(Particle.CLOUD, dropLoc, 2, 0.5, 0.1, 0.5, 0);

            Block floor = GeneralMethods.getTopBlock(dropLoc, height);
            if (floor != null) {
                Location impactLoc = floor.getLocation().add(0.5, 1, 0.5);

                double distance = dropLoc.distance(impactLoc);
                Vector dir = new Vector(0, -1, 0);
                for (double d = 0; d < distance; d += 1.5) {
                    Location trail = dropLoc.clone().add(dir.clone().multiply(d));
                    trail.getWorld().spawnParticle(Particle.FIREWORKS_SPARK, trail, 1, 0.05, 0.05, 0.05, 0);
                    trail.getWorld().spawnParticle(Particle.BLOCK_CRACK, trail, 1, 0.1, 0.1, 0.1, 0, Bukkit.createBlockData(Material.ICE));
                }

                impactLoc.getWorld().spawnParticle(Particle.SNOW_SHOVEL, impactLoc, 15, 0.5, 0.5, 0.5, 0.1);
                impactLoc.getWorld().spawnParticle(Particle.BLOCK_CRACK, impactLoc, 10, 0.5, 0.5, 0.5, 0.1, Bukkit.createBlockData(Material.ICE));

                if (Math.random() < 0.3) {
                    impactLoc.getWorld().playSound(impactLoc, Sound.BLOCK_GLASS_BREAK, 1.0F, 1.5F);
                }

                for (Entity entity : GeneralMethods.getEntitiesAroundPoint(impactLoc, 2.0)) {
                    if (entity instanceof LivingEntity && entity.getEntityId() != player.getEntityId() && !(entity instanceof ArmorStand)) {
                        LivingEntity le = (LivingEntity) entity;

                        if (le instanceof Player) {
                            DamageHandler.damageEntity(le, damage, this);
                        } else {
                            le.damage(damage, player); // Обход бага для мобов, как в комете
                        }

                        le.addPotionEffect(new PotionEffect(PotionEffectType.SLOW, 60, 2));
                    }
                }
            }
        }
    }

    @Override
    public void remove() {
        super.remove();
        if (centerLoc != null && centerLoc.getWorld() != null) {
            centerLoc.getWorld().playSound(centerLoc, Sound.BLOCK_GLASS_BREAK, 2.0F, 0.1F);
            centerLoc.getWorld().spawnParticle(Particle.EXPLOSION_LARGE, centerLoc.clone().add(0, height/2.0, 0), 5, radius, height/2.0, radius, 0);
        }
        if (tempBlocks != null) {
            for (TempBlock tb : tempBlocks) tb.revertBlock();
            tempBlocks.clear();
        }
    }

    @Override
    public Object createNewComboInstance(Player player) {
        return new IceCitadel(player);
    }

    @Override
    public ArrayList<AbilityInformation> getCombination() {
        ArrayList<AbilityInformation> combo = new ArrayList<>();
        combo.add(new AbilityInformation("IceLance", ClickType.SHIFT_DOWN));
        combo.add(new AbilityInformation("IceMirrors", ClickType.SHIFT_DOWN));
        combo.add(new AbilityInformation("TensouHorin", ClickType.LEFT_CLICK));
        return combo;
    }

    @Override public long getCooldown() { return cooldown; }
    @Override public Location getLocation() { return centerLoc; }
    @Override public String getName() { return "IceCitadel"; }
    @Override public boolean isHarmlessAbility() { return false; }
    @Override public boolean isSneakAbility() { return false; }
    @Override public String getAuthor() { return "Lucifer200134520"; }
    @Override public String getVersion() { return "1.0"; }
    @Override public Element getElement() { return Element.ICE; }

    @Override
    public String getDescription() {
        return "Ледяная Цитадель. Возводит башню изо льда, внутри которой бушует буря.\n" +
                "Использование: IceLance (Shift) -> IceMirrors (Shift) -> TensouHorin (ЛКМ).";
    }

    @Override
    public String getInstructions() {
        return "IceLance (Shift) -> IceMirrors (Shift) -> TensouHorin (ЛКМ)";
    }

    @Override
    public void load() {
        FileConfiguration config = ConfigManager.defaultConfig.get();
        String path = "ExtraAbilities.Lucifer200134520.IceCitadel.";
        config.addDefault(path + "Cooldown", 60000);
        config.addDefault(path + "Duration", 8000);
        config.addDefault(path + "Damage", 1.0);
        config.addDefault(path + "Radius", 5);
        config.addDefault(path + "Height", 10);
        ConfigManager.defaultConfig.save();

        listener = new Listener() {
            @EventHandler
            public void onSneak(PlayerToggleSneakEvent event) {
                if (!event.isSneaking()) return;

                Player p = event.getPlayer();
                BendingPlayer bP = BendingPlayer.getBendingPlayer(p);
                if (bP == null) return;

                String boundAbility = bP.getBoundAbilityName();
                UUID uuid = p.getUniqueId();
                long now = System.currentTimeMillis();

                if (boundAbility.equalsIgnoreCase("IceLance")) {
                    comboStep.put(uuid, 1);
                    comboTime.put(uuid, now);
                }
                else if (boundAbility.equalsIgnoreCase("IceMirrors")) {
                    if (comboStep.getOrDefault(uuid, 0) == 1 && (now - comboTime.getOrDefault(uuid, 0L) < 3000)) {
                        comboStep.put(uuid, 2);
                        comboTime.put(uuid, now);
                    } else {
                        comboStep.put(uuid, 0);
                    }
                }
                else {
                    comboStep.put(uuid, 0);
                }
            }

            @EventHandler
            public void onClick(PlayerInteractEvent event) {
                if (event.getAction() != Action.LEFT_CLICK_AIR && event.getAction() != Action.LEFT_CLICK_BLOCK) return;

                Player p = event.getPlayer();
                BendingPlayer bP = BendingPlayer.getBendingPlayer(p);
                if (bP == null) return;

                String boundAbility = bP.getBoundAbilityName();
                UUID uuid = p.getUniqueId();
                long now = System.currentTimeMillis();

                if (boundAbility.equalsIgnoreCase("TensouHorin")) {
                    if (comboStep.getOrDefault(uuid, 0) == 2 && (now - comboTime.getOrDefault(uuid, 0L) < 3000)) {
                        comboStep.put(uuid, 0);
                        new IceCitadel(p);
                    }
                }
            }
        };
        Bukkit.getPluginManager().registerEvents(listener, ProjectKorra.plugin);
    }

    @Override
    public void stop() {
        if (listener != null) {
            PlayerToggleSneakEvent.getHandlerList().unregister(listener);
            PlayerInteractEvent.getHandlerList().unregister(listener);
        }
        if (tempBlocks != null) {
            for (TempBlock tb : tempBlocks) tb.revertBlock();
        }
    }
}