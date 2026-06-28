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

public class HyoryuSendan extends IceAbility implements AddonAbility, ComboAbility {

    private static Listener listener;
    private static Map<UUID, Integer> comboStep = new HashMap<>();
    private static Map<UUID, Long> comboTime = new HashMap<>();

    private long cooldown, duration;
    private double damage, speed, maxRadius;
    private int height;

    private Location origin;
    private Location currentLoc;
    private Vector direction;
    private long startTime;
    private int ticks;
    private List<TempBlock> tempBlocks;

    public HyoryuSendan() { super(null); }

    public HyoryuSendan(Player player) {
        super(player);
        if (bPlayer == null || bPlayer.isOnCooldown("HyoryuSendan")) return;

        setFields();
        this.origin = player.getLocation().clone();

        // НОВОЕ: Проверка, можно ли кастовать способность в данной точке (нет ли тут привата)
        if (GeneralMethods.isRegionProtectedFromBuild(this, origin)) {
            return;
        }

        this.direction = player.getLocation().getDirection().setY(0).normalize();
        this.currentLoc = origin.clone().add(direction.clone().multiply(2));
        this.startTime = System.currentTimeMillis();
        this.ticks = 0;
        this.tempBlocks = new ArrayList<>();

        start();

        bPlayer.addCooldown("HyoryuSendan", cooldown);
        bPlayer.addCooldown("Hakuren", duration + 2000);
        bPlayer.addCooldown("IceLance", duration + 2000);
        bPlayer.addCooldown("Tsukishiro", duration + 2000);

        if (origin.getWorld() != null) {
            origin.getWorld().playSound(origin, Sound.ENTITY_ENDER_DRAGON_FLAP, 2.0F, 0.5F);
            origin.getWorld().playSound(origin, Sound.ITEM_ELYTRA_FLYING, 2.0F, 0.5F);
        }
    }

    private void setFields() {
        FileConfiguration config = ConfigManager.defaultConfig.get();
        String path = "ExtraAbilities.Lucifer200134520.HyoryuSendan.";
        this.cooldown = config.getLong(path + "Cooldown", 15000);
        this.duration = config.getLong(path + "Duration", 8000); // 8 секунд полета торнадо
        this.damage = config.getDouble(path + "DamagePerTick", 1.5);
        this.speed = config.getDouble(path + "Speed", 0.4); // Скорость движения по прямой
        this.maxRadius = config.getDouble(path + "MaxRadius", 4.5); // Ширина воронки наверху
        this.height = config.getInt(path + "Height", 12);
    }

    @Override
    public void progress() {
        if (player == null || !player.isOnline() || currentLoc.getWorld() == null) {
            remove();
            return;
        }

        long elapsed = System.currentTimeMillis() - startTime;
        if (elapsed > duration) {
            remove();
            return;
        }

        currentLoc.add(direction.clone().multiply(speed));

        // НОВОЕ: Если смерч залетает в защищенный регион, он исчезает
        if (GeneralMethods.isRegionProtectedFromBuild(this, currentLoc)) {
            remove();
            return;
        }

        ticks++;

        Block centerBlock = currentLoc.clone().add(0, 2, 0).getBlock();
        if (centerBlock.getType().isSolid() && !GeneralMethods.isTransparent(centerBlock)) {
            remove();
            return;
        }

        for (int y = 0; y < height; y++) {

            double radius = 1.0 + ((double) y / height) * (maxRadius - 1.0);

            for (int i = 0; i < 3; i++) {
                double angle = (ticks * 0.5) + (y * 0.4) + (i * (2 * Math.PI / 3));
                double x = radius * Math.cos(angle);
                double z = radius * Math.sin(angle);

                Location particleLoc = currentLoc.clone().add(x, y, z);

                currentLoc.getWorld().spawnParticle(Particle.SNOW_SHOVEL, particleLoc, 2, 0.1, 0.1, 0.1, 0);
                if (Math.random() < 0.3) {
                    currentLoc.getWorld().spawnParticle(Particle.CLOUD, particleLoc, 1, 0, 0, 0, 0);
                }
                if (Math.random() < 0.1) {
                    currentLoc.getWorld().spawnParticle(Particle.BLOCK_CRACK, particleLoc, 1, 0, 0, 0, 0, Bukkit.createBlockData(Material.ICE));
                }
            }
        }

        if (ticks % 10 == 0) {
            currentLoc.getWorld().playSound(currentLoc, Sound.WEATHER_RAIN, 0.5F, 0.5F);
            currentLoc.getWorld().playSound(currentLoc, Sound.ITEM_ELYTRA_FLYING, 0.8F, 1.2F);
        }

        Block groundBlock = currentLoc.getBlock();
        if (groundBlock.getType() == Material.AIR || !groundBlock.getType().isSolid()) {
            Block under = groundBlock.getLocation().subtract(0, 1, 0).getBlock();
            if (under.getType().isSolid() && under.getType() != Material.ICE) {
                // НОВОЕ: Проверяем приват для каждого блока следа
                if (!GeneralMethods.isRegionProtectedFromBuild(this, under.getLocation())) {
                    TempBlock tb = new TempBlock(under, Material.ICE);
                    tb.setRevertTime(4000);
                    tempBlocks.add(tb);
                }
            }
        }

        for (Entity entity : GeneralMethods.getEntitiesAroundPoint(currentLoc.clone().add(0, height / 2.0, 0), maxRadius + 2)) {
            // НОВОЕ: Добавлена проверка на ArmorStand
            if (entity instanceof LivingEntity && entity.getEntityId() != player.getEntityId() && !(entity instanceof ArmorStand)) {
                LivingEntity le = (LivingEntity) entity;

                if (ticks % 5 == 0) {
                    // НОВОЕ: Разделяем урон (игроки/мобы)
                    if (le instanceof Player) {
                        DamageHandler.damageEntity(le, damage, this);
                    } else {
                        le.damage(damage, player);
                    }

                    le.addPotionEffect(new PotionEffect(PotionEffectType.SLOW, 20, 2));
                }

                Vector toCenter = currentLoc.toVector().subtract(le.getLocation().toVector());
                toCenter.setY(0);

                double dist = toCenter.length();
                if (dist > 0.5) {
                    toCenter.normalize().multiply(0.15);
                }

                if (le.getLocation().getY() < currentLoc.getY() + height - 2) {
                    toCenter.setY(0.4);
                } else {
                    toCenter.setY(0);
                }

                Vector spin = new Vector(-toCenter.getZ(), 0, toCenter.getX()).normalize().multiply(0.4);

                le.setVelocity(toCenter.add(spin));
            }
        }
    }

    @Override
    public void remove() {
        super.remove();
        if (currentLoc != null && currentLoc.getWorld() != null) {

            currentLoc.getWorld().playSound(currentLoc, Sound.ENTITY_GENERIC_EXPLODE, 1.5F, 1.2F);
            currentLoc.getWorld().spawnParticle(Particle.EXPLOSION_LARGE, currentLoc.clone().add(0, height / 2.0, 0), 3, maxRadius, height/2.0, maxRadius, 0);
            currentLoc.getWorld().spawnParticle(Particle.CLOUD, currentLoc.clone().add(0, height / 2.0, 0), 50, maxRadius, height/2.0, maxRadius, 0.1);
        }

        if (tempBlocks != null) {
            for (TempBlock tb : tempBlocks) tb.revertBlock();
            tempBlocks.clear();
        }
    }

    @Override
    public Object createNewComboInstance(Player player) {
        return new HyoryuSendan(player);
    }

    @Override
    public ArrayList<AbilityInformation> getCombination() {
        ArrayList<AbilityInformation> combo = new ArrayList<>();

        combo.add(new AbilityInformation("Hakuren", ClickType.SHIFT_DOWN));
        combo.add(new AbilityInformation("IceLance", ClickType.SHIFT_DOWN));
        combo.add(new AbilityInformation("Tsukishiro", ClickType.LEFT_CLICK));
        return combo;
    }

    @Override public long getCooldown() { return cooldown; }
    @Override public Location getLocation() { return currentLoc; }
    @Override public String getName() { return "HyoryuSendan"; }
    @Override public boolean isHarmlessAbility() { return false; }
    @Override public boolean isSneakAbility() { return false; }
    @Override public String getAuthor() { return "Lucifer200134520"; }
    @Override public String getVersion() { return "1.0"; }
    @Override public Element getElement() { return Element.ICE; }

    @Override
    public String getDescription() {
        return "Смерч Ледяного Дракона. Выпускает вперед мощное ледяное торнадо. Оно медленно движется, засасывая в себя всех врагов поблизости, подбрасывая их в воздух, раскручивая и нанося постоянный урон.\nИспользование: Hakuren (Shift) -> IceLance (Shift) -> Tsukishiro (ЛКМ).";
    }

    @Override
    public String getInstructions() {
        return "Hakuren (Shift) -> IceLance (Shift) -> Tsukishiro (ЛКМ)";
    }

    @Override
    public void load() {
        FileConfiguration config = ConfigManager.defaultConfig.get();
        String path = "ExtraAbilities.Lucifer200134520.HyoryuSendan.";
        config.addDefault(path + "Cooldown", 15000);
        config.addDefault(path + "Duration", 8000);
        config.addDefault(path + "DamagePerTick", 1.5);
        config.addDefault(path + "Speed", 1.5);
        config.addDefault(path + "MaxRadius", 4.5);
        config.addDefault(path + "Height", 12);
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

                if (boundAbility.equalsIgnoreCase("Hakuren")) {
                    comboStep.put(uuid, 1);
                    comboTime.put(uuid, now);
                }
                else if (boundAbility.equalsIgnoreCase("IceLance")) {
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

                if (boundAbility.equalsIgnoreCase("Tsukishiro")) {
                    if (comboStep.getOrDefault(uuid, 0) == 2 && (now - comboTime.getOrDefault(uuid, 0L) < 3000)) {
                        comboStep.put(uuid, 0);
                        new HyoryuSendan(p);
                    }
                }
            }
        };
        Bukkit.getPluginManager().registerEvents(listener, ProjectKorra.plugin);
    }

    @Override
    public void stop() {
        if (listener != null) HandlerList.unregisterAll(listener);
        if (tempBlocks != null) {
            for (TempBlock tb : tempBlocks) tb.revertBlock();
        }
    }
}