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
import org.bukkit.event.HandlerList;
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

public class HakkaNoTagame extends IceAbility implements AddonAbility, ComboAbility {

    private static Listener listener;
    private static Map<UUID, Integer> comboStep = new HashMap<>();
    private static Map<UUID, Long> comboTime = new HashMap<>();

    private long cooldown, freezeDuration;
    private double maxRadius, initialDamage, shatterDamage;

    private Location center;
    private long startTime;
    private boolean isFrozen;
    private List<TempBlock> tempBlocks;
    private List<LivingEntity> caughtEnemies;

    public HakkaNoTagame() { super(null); }

    public HakkaNoTagame(Player player) {
        super(player);
        if (bPlayer == null || bPlayer.isOnCooldown("HakkaNoTagame")) return;

        setFields();
        this.center = player.getLocation().clone();

        // НОВОЕ: Проверяем, не находится ли центр каста в чужом привате
        if (GeneralMethods.isRegionProtectedFromBuild(this, center)) {
            return;
        }

        this.startTime = System.currentTimeMillis();
        this.isFrozen = false;
        this.tempBlocks = new ArrayList<>();
        this.caughtEnemies = new ArrayList<>();

        start();

        bPlayer.addCooldown("HakkaNoTagame", cooldown);

        FileConfiguration config = ConfigManager.defaultConfig.get();
        long tsukiCd = config.getLong("ExtraAbilities.Lucifer200134520.Tsukishiro.Cooldown", 9000);
        long hakuCd = config.getLong("ExtraAbilities.Lucifer200134520.Hakuren.Cooldown", 9000);
        long mirrorsCd = config.getLong("ExtraAbilities.Lucifer200134520.IceMirrors.PlaceCooldown", 2000);

        bPlayer.addCooldown("Tsukishiro", Math.max(tsukiCd, freezeDuration + 2000));
        bPlayer.addCooldown("Hakuren", Math.max(hakuCd, freezeDuration + 2000));
        bPlayer.addCooldown("IceMirrors", Math.max(mirrorsCd, freezeDuration + 2000));

        player.setVelocity(new Vector(0, 0.5, 0));
        player.addPotionEffect(new PotionEffect(PotionEffectType.LEVITATION, 20, 1, false, false));
        player.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 60, 1, false, false));
    }

    private void setFields() {
        FileConfiguration config = ConfigManager.defaultConfig.get();
        String path = "ExtraAbilities.Lucifer200134520.HakkaNoTagame.";
        this.cooldown = config.getLong(path + "Cooldown", 40000);
        this.maxRadius = config.getDouble(path + "Radius", 25.0);
        this.initialDamage = config.getDouble(path + "InitialDamage", 10.0);
        this.shatterDamage = config.getDouble(path + "ShatterDamage", 15.0);
        this.freezeDuration = config.getLong(path + "FreezeDuration", 6000);
    }

    @Override
    public void progress() {
        if (player == null || !player.isOnline()) {
            remove();
            return;
        }

        long elapsed = System.currentTimeMillis() - startTime;

        if (elapsed < 1000) {
            if (elapsed < 100) {

                center.getWorld().playSound(center, Sound.ENTITY_WITHER_DEATH, 1.5F, 0.5F);
                center.getWorld().playSound(center, Sound.ITEM_TRIDENT_THUNDER, 2.0F, 0.5F);
                center.getWorld().spawnParticle(Particle.FLASH, center.clone().add(0, 2, 0), 5, 0, 0, 0, 0);

                for (int i = 0; i < 50; i += 2) {
                    Location pillar = center.clone().add(0, i, 0);
                    center.getWorld().spawnParticle(Particle.CLOUD, pillar, 50, 2, 1, 2, 0.1);
                    center.getWorld().spawnParticle(Particle.FIREWORKS_SPARK, pillar, 20, 2, 1, 2, 0.05);
                }

                for (Entity entity : GeneralMethods.getEntitiesAroundPoint(center, maxRadius + 10)) {
                    if (entity instanceof LivingEntity && !(entity instanceof ArmorStand)) {
                        ((LivingEntity) entity).addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 60, 1));
                    }
                }
            }

            double currentWaveRadius = (elapsed / 1000.0) * maxRadius;
            for (double theta = 0; theta < 2 * Math.PI; theta += Math.PI / 16) {
                double x = currentWaveRadius * Math.cos(theta);
                double z = currentWaveRadius * Math.sin(theta);
                Location edge = center.clone().add(x, 0.5, z);
                center.getWorld().spawnParticle(Particle.SNOW_SHOVEL, edge, 5, 0.5, 0.5, 0.5, 0.1);
                center.getWorld().spawnParticle(Particle.FIREWORKS_SPARK, edge, 2, 0.2, 0.2, 0.2, 0);
            }
        }

        else if (!isFrozen && elapsed >= 1000) {
            isFrozen = true;
            center.getWorld().playSound(center, Sound.ENTITY_ZOMBIE_VILLAGER_CURE, 2.0F, 0.5F);

            for (double x = -maxRadius; x <= maxRadius; x++) {
                for (double z = -maxRadius; z <= maxRadius; z++) {
                    if (x * x + z * z <= maxRadius * maxRadius) {
                        Location loc = center.clone().add(x, 0, z);
                        Block topBlock = GeneralMethods.getTopBlock(loc, 10);

                        if (topBlock != null) {
                            if (Math.random() > 0.3) {
                                Block floor = topBlock.getLocation().add(0, 1, 0).getBlock();
                                if (floor.getType() == Material.AIR || !floor.getType().isSolid()) {
                                    // НОВОЕ: Проверка привата для льда на земле
                                    if (!GeneralMethods.isRegionProtectedFromBuild(this, floor.getLocation())) {
                                        TempBlock tb = new TempBlock(floor, Material.ICE);
                                        tb.setRevertTime(freezeDuration + 1000);
                                        tempBlocks.add(tb);
                                    }
                                }
                            }

                            if (Math.random() < 0.03 && loc.distance(center) > 3) {
                                int spikeHeight = (int) (Math.random() * 6) + 4;
                                buildIceSpike(topBlock.getLocation(), spikeHeight);
                            }
                        }
                    }
                }
            }

            for (Entity entity : GeneralMethods.getEntitiesAroundPoint(center, maxRadius)) {
                if (entity instanceof LivingEntity && entity.getEntityId() != player.getEntityId() && !(entity instanceof ArmorStand)) {
                    LivingEntity le = (LivingEntity) entity;
                    caughtEnemies.add(le);

                    // НОВОЕ: Наносим урон корректно (игрокам через PK, мобам через ядро)
                    if (le instanceof Player) {
                        DamageHandler.damageEntity(le, initialDamage, this);
                    } else {
                        le.damage(initialDamage, player);
                    }

                    le.addPotionEffect(new PotionEffect(PotionEffectType.SLOW, (int)(freezeDuration / 50), 255)); // Полный паралич
                    le.addPotionEffect(new PotionEffect(PotionEffectType.JUMP, (int)(freezeDuration / 50), 250)); // Блокировка прыжка

                    Location eloc = le.getLocation();
                    eloc.getWorld().playSound(eloc, Sound.BLOCK_GLASS_BREAK, 2.0F, 0.5F);

                    for (int y = 0; y <= 2; y++) {
                        for (int dx = -1; dx <= 1; dx++) {
                            for (int dz = -1; dz <= 1; dz++) {
                                Block b = eloc.clone().add(dx, y, dz).getBlock();
                                if (b.getType() == Material.AIR || !b.getType().isSolid()) {
                                    // НОВОЕ: Проверка привата при создании ледяного кокона
                                    if (!GeneralMethods.isRegionProtectedFromBuild(this, b.getLocation())) {
                                        TempBlock tb = new TempBlock(b, Material.PACKED_ICE);
                                        tb.setRevertTime(freezeDuration + 1000);
                                        tempBlocks.add(tb);
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        else if (isFrozen && elapsed < freezeDuration) {
            if (elapsed % 10 == 0) {
                double randX = (Math.random() * maxRadius * 2) - maxRadius;
                double randZ = (Math.random() * maxRadius * 2) - maxRadius;
                Location snowLoc = center.clone().add(randX, 1 + Math.random() * 5, randZ);
                center.getWorld().spawnParticle(Particle.CLOUD, snowLoc, 2, 0.5, 0.5, 0.5, 0.01);
                center.getWorld().spawnParticle(Particle.FIREWORKS_SPARK, snowLoc, 1, 0.5, 0.5, 0.5, 0);
            }
        }

        else if (elapsed >= freezeDuration) {
            remove();
        }
    }

    private void buildIceSpike(Location base, int height) {
        for (int y = 0; y < height; y++) {
            int radius = (int) Math.max(1, (height - y) / 2);
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x * x + z * z <= radius * radius) {
                        Block b = base.clone().add(x, y + 1, z).getBlock();
                        if (b.getType() == Material.AIR || !b.getType().isSolid()) {
                            // НОВОЕ: Проверка привата при строительстве шипов
                            if (!GeneralMethods.isRegionProtectedFromBuild(this, b.getLocation())) {
                                Material mat = (Math.random() > 0.4) ? Material.PACKED_ICE : Material.ICE;
                                TempBlock tb = new TempBlock(b, mat);
                                tb.setRevertTime(freezeDuration + 1000);
                                tempBlocks.add(tb);
                            }
                        }
                    }
                }
            }
        }
    }

    @Override
    public void remove() {
        super.remove();

        if (isFrozen && center.getWorld() != null) {

            center.getWorld().playSound(center, Sound.BLOCK_GLASS_BREAK, 2.5F, 0.1F);
            center.getWorld().playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 2.0F, 0.8F);
            center.getWorld().playSound(center, Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 1.5F, 0.5F);

            for (int i = 0; i < 8; i++) {
                double randX = (Math.random() * maxRadius * 2) - maxRadius;
                double randZ = (Math.random() * maxRadius * 2) - maxRadius;
                Location expLoc = center.clone().add(randX, 2, randZ);
                center.getWorld().spawnParticle(Particle.EXPLOSION_LARGE, expLoc, 2);
                center.getWorld().spawnParticle(Particle.BLOCK_CRACK, expLoc, 50, 2, 2, 2, 0.2, Bukkit.createBlockData(Material.ICE));
            }

            for (LivingEntity le : caughtEnemies) {
                if (le != null && !le.isDead()) {
                    // НОВОЕ: Наносим урон от взрыва корректно
                    if (le instanceof Player) {
                        DamageHandler.damageEntity(le, shatterDamage, this);
                    } else {
                        le.damage(shatterDamage, player);
                    }
                    le.getWorld().spawnParticle(Particle.EXPLOSION_LARGE, le.getLocation().add(0, 1, 0), 2);
                }
            }

            if (player != null && player.isOnline()) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW, 80, 2));
            }
        }

        if (tempBlocks != null) {
            for (TempBlock tb : tempBlocks) {
                tb.revertBlock();
            }
            tempBlocks.clear();
        }
    }

    @Override
    public Object createNewComboInstance(Player player) {
        return new HakkaNoTagame(player);
    }

    @Override
    public ArrayList<AbilityInformation> getCombination() {
        ArrayList<AbilityInformation> combo = new ArrayList<>();
        combo.add(new AbilityInformation("Tsukishiro", ClickType.SHIFT_DOWN));
        combo.add(new AbilityInformation("Hakuren", ClickType.SHIFT_DOWN));
        combo.add(new AbilityInformation("IceMirrors", ClickType.LEFT_CLICK));
        return combo;
    }

    @Override public long getCooldown() { return cooldown; }
    @Override public Location getLocation() { return center; }
    @Override public String getName() { return "HakkaNoTagame"; }
    @Override public boolean isHarmlessAbility() { return false; }
    @Override public boolean isSneakAbility() { return false; }
    @Override public String getAuthor() { return "Lucifer200134520"; }
    @Override public String getVersion() { return "1.0"; }
    @Override public Element getElement() { return Element.ICE; }

    @Override
    public String getDescription() {
        return "Возносит вас в воздух и выпускает колоссальный столп белой энергии. Всё в радиусе 25 блоков покрывается гигантскими ледяными шипами, а враги намертво вмуровываются в лед. Спустя мгновение ледяной ад взрывается, разрывая врагов на части.\nИспользование: Tsukishiro (Shift) -> Hakuren (Shift) -> IceMirrors (ЛКМ).";
    }

    @Override
    public String getInstructions() {
        return "Tsukishiro (Shift) -> Hakuren (Shift) -> IceMirrors (ЛКМ)";
    }

    @Override
    public void load() {
        FileConfiguration config = ConfigManager.defaultConfig.get();
        String path = "ExtraAbilities.Lucifer200134520.HakkaNoTagame.";
        config.addDefault(path + "Cooldown", 40000);
        config.addDefault(path + "Radius", 25.0);
        config.addDefault(path + "InitialDamage", 1.0);
        config.addDefault(path + "ShatterDamage", 5.0);
        config.addDefault(path + "FreezeDuration", 6000);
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

                if (boundAbility.equalsIgnoreCase("Tsukishiro")) {
                    comboStep.put(uuid, 1);
                    comboTime.put(uuid, now);
                }
                else if (boundAbility.equalsIgnoreCase("Hakuren")) {
                    if (comboStep.getOrDefault(uuid, 0) == 1 && (now - comboTime.getOrDefault(uuid, 0L) < 3000)) {
                        comboStep.put(uuid, 2);
                        comboTime.put(uuid, now);
                    } else {
                        comboStep.put(uuid, 0);
                    }
                } else {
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

                if (boundAbility.equalsIgnoreCase("IceMirrors")) {
                    if (comboStep.getOrDefault(uuid, 0) == 2 && (now - comboTime.getOrDefault(uuid, 0L) < 3000)) {
                        comboStep.put(uuid, 0);
                        new HakkaNoTagame(p);
                    }
                }
            }
        };
        Bukkit.getPluginManager().registerEvents(listener, ProjectKorra.plugin);
    }

    @Override
    public void stop() {
        if (listener != null) {
            HandlerList.unregisterAll(listener);
        }
        if (tempBlocks != null) {
            for (TempBlock tb : tempBlocks) tb.revertBlock();
        }
    }
}